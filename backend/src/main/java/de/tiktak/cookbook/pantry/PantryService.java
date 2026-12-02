package de.tiktak.cookbook.pantry;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.tiktak.cookbook.common.InvalidInputException;
import de.tiktak.cookbook.common.NotFoundException;
import de.tiktak.cookbook.mealplan.MealPlanEntry;
import de.tiktak.cookbook.mealplan.MealPlanService;
import de.tiktak.cookbook.pantry.IngredientMappingView.State;
import de.tiktak.cookbook.recipe.Ingredient;
import de.tiktak.cookbook.recipe.Recipe;
import de.tiktak.cookbook.recipe.RecipeScale;
import de.tiktak.cookbook.recipe.RecipeService;

/**
 * Connects recipes with the stock kept in Grocy: shows what is in stock, books
 * cooked recipes and fills the shopping list for a meal plan.
 *
 * <p>An ingredient is linked to a Grocy product by an explicit mapping or, without
 * one, by a product with the same name. Ingredients marked as untracked (salt,
 * spices) are left out. Amounts are converted with Grocy's unit conversions into
 * each product's stock unit.
 */
@Service
@Transactional
public class PantryService {

    /** Booking the same recipe again within this time needs confirmation. */
    static final Duration REPEAT_WINDOW = Duration.ofHours(2);

    private final GrocyProperties properties;
    private final GrocyClient grocy;
    private final PantryMappingRepository mappings;
    private final CookingLogRepository cookingLog;
    private final RecipeService recipes;
    private final MealPlanService mealPlans;
    private final Clock clock;

    public PantryService(GrocyProperties properties, GrocyClient grocy, PantryMappingRepository mappings,
                         CookingLogRepository cookingLog, RecipeService recipes, MealPlanService mealPlans,
                         Clock clock) {
        this.properties = properties;
        this.grocy = grocy;
        this.mappings = mappings;
        this.cookingLog = cookingLog;
        this.recipes = recipes;
        this.mealPlans = mealPlans;
        this.clock = clock;
    }

    public boolean enabled() {
        return properties.enabled();
    }

    @Transactional(readOnly = true)
    public List<IngredientStock> availability(long recipeId, Integer servings) {
        requireEnabled();
        Recipe recipe = recipes.get(recipeId);
        PantryStock stock = PantryStock.load(grocy);
        List<Requirement> requirements = requirements(recipe.getIngredients(),
                RecipeScale.of(recipe.getServings(), servings), stock);
        Map<Long, BigDecimal> totals = totalsByProduct(requirements);
        return requirements.stream().map(requirement -> requirement.toStock(totals, stock)).toList();
    }

    /**
     * Consumes the ingredients of a recipe for the given servings, as far as they are in stock.
     *
     * @param force book even if the recipe was booked a short while ago
     */
    public CookingResult cook(long recipeId, Integer servings, boolean force) {
        requireEnabled();
        Recipe recipe = recipes.get(recipeId);
        if (!force) {
            rejectIfRecentlyCooked(recipeId);
        }
        RecipeScale scale = RecipeScale.of(recipe.getServings(), servings);
        PantryStock stock = PantryStock.load(grocy);
        List<Requirement> requirements = requirements(recipe.getIngredients(), scale, stock);

        List<String> transactions = new ArrayList<>();
        List<Booking> consumed = new ArrayList<>();
        List<Booking> shortages = new ArrayList<>();
        Map<Long, Grocy.Product> products = productsOf(requirements);
        try {
            totalsByProduct(requirements).forEach((productId, needed) -> {
                Grocy.Product product = products.get(productId);
                BigDecimal available = stock.amount(productId).max(BigDecimal.ZERO);
                BigDecimal taken = needed.min(available);
                if (taken.signum() > 0) {
                    transactions.addAll(grocy.consume(productId, taken));
                    consumed.add(booking(stock, product, taken));
                }
                if (needed.compareTo(taken) > 0) {
                    shortages.add(booking(stock, product, needed.subtract(taken)));
                }
            });
        } catch (PantryUnavailableException failure) {
            undoQuietly(transactions);
            throw failure;
        }
        Long logId = transactions.isEmpty() ? null
                : cookingLog.save(new CookingLog(recipeId, scale.servings(), clock.instant(), transactions)).getId();
        return new CookingResult(logId, consumed, shortages, namesWith(requirements, StockStatus.UNMAPPED),
                namesWith(requirements, StockStatus.UNCONVERTIBLE));
    }

    /** Gives the consumed amounts of a cooking booking back to the stock. Undoing twice changes nothing. */
    public void undo(long logId) {
        requireEnabled();
        CookingLog entry = cookingLog.findById(logId)
                .orElseThrow(() -> new NotFoundException("error.pantry.cookingNotFound", logId));
        if (!entry.isUndone()) {
            entry.transactionIds().forEach(grocy::undo);
            entry.markUndone();
        }
    }

    /**
     * Puts on the Grocy shopping list what the cooked meals of a plan need beyond the
     * stock and the open shopping list. Leftover meals are not counted twice, and
     * calling it again adds nothing new.
     */
    @Transactional(readOnly = true)
    public ShoppingListResult fillShoppingList(LocalDate weekStart) {
        requireEnabled();
        List<Ingredient> ingredients = mealPlans.get(weekStart).getEntries().stream()
                .filter(entry -> !entry.isLeftover())
                .map(MealPlanEntry::getRecipe)
                .distinct()
                .flatMap(recipe -> recipe.getIngredients().stream())
                .toList();
        PantryStock stock = PantryStock.load(grocy);
        List<Requirement> requirements = requirements(ingredients, RecipeScale.ORIGINAL, stock);
        Map<Long, BigDecimal> onList = openShoppingList();
        Map<Long, Grocy.Product> products = productsOf(requirements);

        List<Booking> added = new ArrayList<>();
        totalsByProduct(requirements).forEach((productId, needed) -> {
            BigDecimal missing = PantryStock.round(needed
                    .subtract(stock.amount(productId).max(BigDecimal.ZERO))
                    .subtract(onList.getOrDefault(productId, BigDecimal.ZERO)));
            if (missing.signum() > 0) {
                grocy.addToShoppingList(productId, missing);
                added.add(booking(stock, products.get(productId), missing));
            }
        });
        added.sort(Comparator.comparing(Booking::productName, String.CASE_INSENSITIVE_ORDER));
        return new ShoppingListResult(added, namesWith(requirements, StockStatus.UNMAPPED),
                namesWith(requirements, StockStatus.UNCONVERTIBLE));
    }

    /** Every ingredient name used in a recipe with its link; names that need a decision come first. */
    @Transactional(readOnly = true)
    public List<IngredientMappingView> mappings() {
        requireEnabled();
        PantryStock stock = PantryStock.load(grocy);
        Map<String, PantryMapping> byName = mappingsByName();
        Map<String, List<String>> spellings = recipes.allIngredientNames().stream()
                .collect(Collectors.groupingBy(IngredientNames::normalize, TreeMap::new, Collectors.toList()));
        return spellings.entrySet().stream()
                .map(names -> view(names.getValue().getFirst(), names.getValue().size(),
                        byName.get(names.getKey()), stock))
                .sorted(Comparator.comparing(IngredientMappingView::state)
                        .thenComparing(IngredientMappingView::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    /**
     * Links an ingredient name to a product, marks it as untracked, or (tracked without
     * product) removes the link so that a product with the same name applies again.
     */
    public void link(String ingredientName, Long productId, boolean tracked) {
        requireEnabled();
        String name = IngredientNames.normalize(ingredientName);
        if (name.isEmpty()) {
            throw new InvalidInputException("error.pantry.ingredientNameMissing");
        }
        if (tracked && productId == null) {
            mappings.findByIngredientName(name).ifPresent(mappings::delete);
            return;
        }
        if (tracked && grocy.products().stream().noneMatch(product -> product.id() == productId)) {
            throw new NotFoundException("error.pantry.productNotFound", productId);
        }
        PantryMapping mapping = mappings.findByIngredientName(name).orElseGet(() -> new PantryMapping(name));
        mapping.linkTo(productId, tracked);
        mappings.save(mapping);
    }

    /** Grocy's products, sorted by name. */
    @Transactional(readOnly = true)
    public List<Grocy.Product> products() {
        requireEnabled();
        return grocy.products().stream()
                .sorted(Comparator.comparing(Grocy.Product::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    private void requireEnabled() {
        if (!enabled()) {
            throw new PantryDisabledException();
        }
    }

    private void rejectIfRecentlyCooked(long recipeId) {
        Instant now = clock.instant();
        cookingLog.findFirstByRecipeIdAndUndoneFalseOrderByCookedAtDesc(recipeId)
                .filter(last -> last.getCookedAt().isAfter(now.minus(REPEAT_WINDOW)))
                .ifPresent(last -> {
                    throw new RecentlyCookedException(Duration.between(last.getCookedAt(), now).toMinutes());
                });
    }

    private List<Requirement> requirements(List<Ingredient> ingredients, RecipeScale scale, PantryStock stock) {
        Map<String, PantryMapping> byName = mappingsByName();
        return ingredients.stream()
                .map(ingredient -> Requirement.of(ingredient, scale.quantity(ingredient.getQuantity(),
                        ingredient.getUnit()), byName.get(IngredientNames.normalize(ingredient.getName())), stock))
                .toList();
    }

    private Map<String, PantryMapping> mappingsByName() {
        return mappings.findAll().stream()
                .collect(Collectors.toMap(PantryMapping::getIngredientName, Function.identity()));
    }

    private Map<Long, BigDecimal> openShoppingList() {
        return grocy.shoppingList().stream()
                .filter(item -> item.listId() == GrocyClient.SHOPPING_LIST_ID && item.done() == 0)
                .filter(item -> item.productId() != null && item.amount() != null)
                .collect(Collectors.toMap(Grocy.ShoppingListItem::productId, Grocy.ShoppingListItem::amount,
                        BigDecimal::add));
    }

    private void undoQuietly(List<String> transactions) {
        for (String transaction : transactions) {
            try {
                grocy.undo(transaction);
            } catch (PantryUnavailableException ignored) {
                // Grocy is failing anyway; the original error is reported.
            }
        }
    }

    private static IngredientMappingView view(String name, long uses, PantryMapping mapping, PantryStock stock) {
        if (mapping != null && !mapping.isTracked()) {
            return new IngredientMappingView(name, uses, State.UNTRACKED, null, null);
        }
        if (mapping != null) {
            String productName = stock.product(mapping.getProductId()).map(Grocy.Product::name).orElse(null);
            return new IngredientMappingView(name, uses, productName == null ? State.OPEN : State.MAPPED,
                    mapping.getProductId(), productName);
        }
        return stock.productNamed(IngredientNames.normalize(name))
                .map(product -> new IngredientMappingView(name, uses, State.SAME_NAME, product.id(), product.name()))
                .orElseGet(() -> new IngredientMappingView(name, uses, State.OPEN, null, null));
    }

    private static Map<Long, BigDecimal> totalsByProduct(List<Requirement> requirements) {
        Map<Long, BigDecimal> totals = new LinkedHashMap<>();
        requirements.stream()
                .filter(requirement -> requirement.isResolved() && requirement.amount() != null)
                .forEach(requirement -> totals.merge(requirement.product().id(), requirement.amount(), BigDecimal::add));
        return totals;
    }

    private static Map<Long, Grocy.Product> productsOf(List<Requirement> requirements) {
        return requirements.stream().map(Requirement::product).filter(Objects::nonNull)
                .collect(Collectors.toMap(Grocy.Product::id, Function.identity(), (first, second) -> first));
    }

    private static List<String> namesWith(List<Requirement> requirements, StockStatus status) {
        return requirements.stream().filter(requirement -> requirement.unresolved() == status)
                .map(Requirement::name).distinct().toList();
    }

    private static Booking booking(PantryStock stock, Grocy.Product product, BigDecimal amount) {
        BigDecimal rounded = PantryStock.round(amount);
        return new Booking(product.name(), rounded, stock.unitName(product, rounded));
    }

    /**
     * What one ingredient line needs from the pantry.
     *
     * @param amount     needed amount in the product's stock unit, {@code null} if the recipe gives none
     * @param unresolved why the pantry cannot judge the ingredient, {@code null} if it can
     */
    private record Requirement(int position, String name, Grocy.Product product, BigDecimal amount,
                               StockStatus unresolved) {

        static Requirement of(Ingredient ingredient, BigDecimal quantity, PantryMapping mapping, PantryStock stock) {
            int position = ingredient.getPosition();
            String name = ingredient.getName();
            if (mapping != null && !mapping.isTracked()) {
                return new Requirement(position, name, null, null, StockStatus.UNTRACKED);
            }
            Grocy.Product product = (mapping != null
                    ? stock.product(mapping.getProductId())
                    : stock.productNamed(IngredientNames.normalize(name))).orElse(null);
            if (product == null) {
                return new Requirement(position, name, null, null, StockStatus.UNMAPPED);
            }
            if (quantity == null) {
                return new Requirement(position, name, product, null, null);
            }
            return stock.toStockUnit(product, quantity, ingredient.getUnit())
                    .map(amount -> new Requirement(position, name, product, amount, null))
                    .orElseGet(() -> new Requirement(position, name, product, null, StockStatus.UNCONVERTIBLE));
        }

        boolean isResolved() {
            return unresolved == null;
        }

        IngredientStock toStock(Map<Long, BigDecimal> totals, PantryStock stock) {
            if (product == null) {
                return new IngredientStock(position, name, unresolved, null, null, null, null);
            }
            BigDecimal inStock = PantryStock.round(stock.amount(product.id()).max(BigDecimal.ZERO));
            String unit = stock.unitName(product, inStock);
            if (!isResolved()) {
                return new IngredientStock(position, name, unresolved, product.name(), null, inStock, unit);
            }
            return new IngredientStock(position, name, status(totals.get(product.id()), inStock), product.name(),
                    amount, inStock, unit);
        }

        /** Compares the stock with what all lines of the same product need together. */
        private static StockStatus status(BigDecimal totalNeeded, BigDecimal inStock) {
            if (inStock.signum() <= 0) {
                return StockStatus.MISSING;
            }
            return totalNeeded == null || inStock.compareTo(totalNeeded) >= 0 ? StockStatus.ENOUGH : StockStatus.LOW;
        }
    }
}

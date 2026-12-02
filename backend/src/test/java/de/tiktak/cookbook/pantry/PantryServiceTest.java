package de.tiktak.cookbook.pantry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import de.tiktak.cookbook.mealplan.MealPlan;
import de.tiktak.cookbook.mealplan.MealPlanEntry;
import de.tiktak.cookbook.mealplan.MealPlanService;
import de.tiktak.cookbook.recipe.IngredientData;
import de.tiktak.cookbook.recipe.Recipe;
import de.tiktak.cookbook.recipe.RecipeContent;
import de.tiktak.cookbook.recipe.RecipeDetails;
import de.tiktak.cookbook.recipe.RecipeKind;
import de.tiktak.cookbook.recipe.RecipeService;
import de.tiktak.cookbook.recipe.SourceType;

class PantryServiceTest {

    private static final long RECIPE_ID = 7;
    private static final long ONIONS = 1;
    private static final long CARROTS = 2;
    private static final long EGGS = 3;
    private static final long GRAMS = 10;
    private static final long PIECES = 11;
    private static final Instant NOW = Instant.parse("2026-12-02T18:00:00Z");

    private final GrocyClient grocy = mock(GrocyClient.class);
    private final PantryMappingRepository mappings = mock(PantryMappingRepository.class);
    private final CookingLogRepository cookingLog = mock(CookingLogRepository.class);
    private final RecipeService recipes = mock(RecipeService.class);
    private final MealPlanService mealPlans = mock(MealPlanService.class);
    private final PantryService pantry = new PantryService(new GrocyProperties("http://grocy", "key", null), grocy,
            mappings, cookingLog, recipes, mealPlans, Clock.fixed(NOW, ZoneOffset.UTC));

    private final Recipe recipe = recipe(
            new IngredientData(new BigDecimal(2), "Stück", "Zwiebeln", null),
            new IngredientData(new BigDecimal(300), "g", "Möhren", null),
            new IngredientData(new BigDecimal(4), null, "Eier", null),
            new IngredientData(BigDecimal.ONE, "TL", "Salz", null),
            new IngredientData(BigDecimal.ONE, "Bund", "Petersilie", null),
            new IngredientData(BigDecimal.ONE, "EL", "zwiebeln", "fein gehackt"));

    @BeforeEach
    void grocyKnowsOnionsCarrotsAndEggs() {
        given(grocy.products()).willReturn(List.of(
                new Grocy.Product(ONIONS, "Zwiebeln", GRAMS),
                new Grocy.Product(CARROTS, "Möhren", GRAMS),
                new Grocy.Product(EGGS, "Eier", PIECES)));
        given(grocy.conversions()).willReturn(List.of(
                conversion(ONIONS, PIECES, "Stück", "Stück", GRAMS, "g", "g", 80),
                conversion(ONIONS, GRAMS, "g", "g", GRAMS, "g", "g", 1),
                conversion(CARROTS, GRAMS, "g", "g", GRAMS, "g", "g", 1),
                conversion(EGGS, PIECES, "Stück", "Stück", PIECES, "Stück", "Stück", 1)));
        given(grocy.stock()).willReturn(List.of(
                new Grocy.StockEntry(ONIONS, new BigDecimal(500)),
                new Grocy.StockEntry(EGGS, new BigDecimal(2))));
        given(grocy.shoppingList()).willReturn(List.of());
        PantryMapping salt = new PantryMapping("salz");
        salt.linkTo(null, false);
        given(mappings.findAll()).willReturn(List.of(salt));
        given(recipes.get(RECIPE_ID)).willReturn(recipe);
        given(cookingLog.save(any())).willAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void judgesEveryIngredientAgainstTheStock() {
        assertThat(pantry.availability(RECIPE_ID, null))
                .extracting(IngredientStock::name, IngredientStock::status, IngredientStock::needed)
                .containsExactly(
                        tuple("Zwiebeln", StockStatus.ENOUGH, new BigDecimal(160)),
                        tuple("Möhren", StockStatus.MISSING, new BigDecimal(300)),
                        tuple("Eier", StockStatus.LOW, new BigDecimal(4)),
                        tuple("Salz", StockStatus.UNTRACKED, null),
                        tuple("Petersilie", StockStatus.UNMAPPED, null),
                        tuple("zwiebeln", StockStatus.UNCONVERTIBLE, null));
    }

    @Test
    void scalesTheNeedToTheChosenServings() {
        assertThat(pantry.availability(RECIPE_ID, 8))
                .filteredOn(stock -> stock.name().equals("Zwiebeln")).singleElement()
                .satisfies(onions -> {
                    assertThat(onions.needed()).isEqualByComparingTo("640");
                    assertThat(onions.status()).isEqualTo(StockStatus.LOW);
                    assertThat(onions.unit()).isEqualTo("g");
                });
    }

    @Test
    void consumesWhatIsInStockAndReportsTheRest() {
        given(grocy.consume(ONIONS, new BigDecimal(160))).willReturn(List.of("t1"));
        given(grocy.consume(EGGS, new BigDecimal(2))).willReturn(List.of("t2"));

        CookingResult result = pantry.cook(RECIPE_ID, null, false);

        assertThat(result.consumed()).containsExactly(
                new Booking("Zwiebeln", new BigDecimal(160), "g"), new Booking("Eier", new BigDecimal(2), "Stück"));
        assertThat(result.shortages()).containsExactly(
                new Booking("Möhren", new BigDecimal(300), "g"), new Booking("Eier", new BigDecimal(2), "Stück"));
        assertThat(result.unmapped()).containsExactly("Petersilie");
        assertThat(result.unconvertible()).containsExactly("zwiebeln");
        ArgumentCaptor<CookingLog> logged = ArgumentCaptor.forClass(CookingLog.class);
        verify(cookingLog).save(logged.capture());
        assertThat(logged.getValue().transactionIds()).containsExactly("t1", "t2");
        assertThat(logged.getValue().getServings()).isEqualTo(2);
        verify(grocy, never()).consume(eq(CARROTS), any());
    }

    @Test
    void asksBeforeBookingTheSameRecipeTwiceWithinTwoHours() {
        given(cookingLog.findFirstByRecipeIdAndUndoneFalseOrderByCookedAtDesc(RECIPE_ID)).willReturn(Optional.of(
                new CookingLog(RECIPE_ID, 2, NOW.minus(30, ChronoUnit.MINUTES), List.of("t0"))));

        assertThatThrownBy(() -> pantry.cook(RECIPE_ID, null, false)).isInstanceOf(RecentlyCookedException.class);
        verify(grocy, never()).consume(anyLong(), any());

        pantry.cook(RECIPE_ID, null, true);
        verify(grocy).consume(ONIONS, new BigDecimal(160));
    }

    @Test
    void undoesTheBookingsMadeSoFarWhenGrocyFails() {
        given(grocy.consume(ONIONS, new BigDecimal(160))).willReturn(List.of("t1"));
        given(grocy.consume(EGGS, new BigDecimal(2))).willThrow(new PantryUnavailableException(new RuntimeException()));

        assertThatThrownBy(() -> pantry.cook(RECIPE_ID, null, false)).isInstanceOf(PantryUnavailableException.class);

        verify(grocy).undo("t1");
        verify(cookingLog, never()).save(any());
    }

    @Test
    void undoGivesTheAmountsBackOnlyOnce() {
        CookingLog entry = new CookingLog(RECIPE_ID, 2, NOW, List.of("t1", "t2"));
        given(cookingLog.findById(5L)).willReturn(Optional.of(entry));

        pantry.undo(5);
        pantry.undo(5);

        verify(grocy).undo("t1");
        verify(grocy).undo("t2");
        assertThat(entry.isUndone()).isTrue();
    }

    @Test
    void shoppingListAddsWhatTheCookedMealsNeedBeyondStockAndOpenList() {
        LocalDate weekStart = LocalDate.of(2026, 11, 28);
        MealPlan plan = mock(MealPlan.class);
        List<MealPlanEntry> entries = List.of(entry(recipe, false), entry(recipe, true));
        given(plan.getEntries()).willReturn(entries);
        given(mealPlans.get(weekStart)).willReturn(plan);
        given(grocy.shoppingList()).willReturn(List.of(
                new Grocy.ShoppingListItem(CARROTS, new BigDecimal(100), GrocyClient.SHOPPING_LIST_ID, 0),
                new Grocy.ShoppingListItem(CARROTS, new BigDecimal(900), GrocyClient.SHOPPING_LIST_ID, 1)));

        ShoppingListResult result = pantry.fillShoppingList(weekStart);

        verify(grocy).addToShoppingList(CARROTS, new BigDecimal(200));
        verify(grocy).addToShoppingList(EGGS, new BigDecimal(2));
        verify(grocy, never()).addToShoppingList(eq(ONIONS), any());
        assertThat(result.added()).extracting(Booking::productName).containsExactly("Eier", "Möhren");
        assertThat(result.unmapped()).containsExactly("Petersilie");
    }

    @Test
    void listsIngredientNamesWithTheirLinkOpenOnesFirst() {
        given(recipes.allIngredientNames()).willReturn(List.of("Petersilie", "Zwiebeln", "zwiebeln", "Salz"));

        assertThat(pantry.mappings())
                .extracting(IngredientMappingView::name, IngredientMappingView::uses, IngredientMappingView::state)
                .containsExactly(
                        tuple("Petersilie", 1L, IngredientMappingView.State.OPEN),
                        tuple("Zwiebeln", 2L, IngredientMappingView.State.SAME_NAME),
                        tuple("Salz", 1L, IngredientMappingView.State.UNTRACKED));
    }

    @Test
    void linkingToAnUnknownProductIsRejected() {
        assertThatThrownBy(() -> pantry.link("Petersilie", 99L, true))
                .hasMessage("error.pantry.productNotFound");
        verify(mappings, never()).save(any());
    }

    @Test
    void everythingButTheStatusNeedsAConfiguredGrocy() {
        PantryService disabled = new PantryService(new GrocyProperties(null, null, null), grocy, mappings, cookingLog,
                recipes, mealPlans, Clock.systemUTC());

        assertThat(disabled.enabled()).isFalse();
        assertThatThrownBy(() -> disabled.availability(RECIPE_ID, null)).isInstanceOf(PantryDisabledException.class);
    }

    private static Recipe recipe(IngredientData... ingredients) {
        Recipe recipe = new Recipe(RecipeKind.STANDARD,
                new RecipeDetails("Test", null, 2, null, SourceType.MANUAL, null, null), NOW);
        recipe.replaceContent(new RecipeContent(List.of(ingredients), List.of()), NOW);
        return recipe;
    }

    private static MealPlanEntry entry(Recipe recipe, boolean leftover) {
        MealPlanEntry entry = mock(MealPlanEntry.class);
        given(entry.getRecipe()).willReturn(recipe);
        given(entry.isLeftover()).willReturn(leftover);
        return entry;
    }

    private static Grocy.Conversion conversion(long product, long from, String fromName, String fromPlural, long to,
                                               String toName, String toPlural, int factor) {
        return new Grocy.Conversion(product, from, fromName, fromPlural, to, toName, toPlural, new BigDecimal(factor));
    }
}

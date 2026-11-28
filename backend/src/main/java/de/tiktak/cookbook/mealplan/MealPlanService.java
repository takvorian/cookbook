package de.tiktak.cookbook.mealplan;

import java.time.Clock;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.tiktak.cookbook.common.InvalidInputException;
import de.tiktak.cookbook.common.NotFoundException;
import de.tiktak.cookbook.recipe.Recipe;
import de.tiktak.cookbook.recipe.RecipeCommand;
import de.tiktak.cookbook.recipe.RecipeDetails;
import de.tiktak.cookbook.recipe.RecipeKind;
import de.tiktak.cookbook.recipe.RecipeService;
import de.tiktak.cookbook.recipe.SourceType;

/**
 * Stores weekly plans. Saving a plan for a week that already exists updates it in
 * place: recipes of meals that keep their date and slot are updated (keeping their
 * notes), recipes of meals that disappeared are deleted.
 */
@Service
@Transactional
public class MealPlanService {

    private final MealPlanRepository plans;
    private final RecipeService recipes;
    private final Clock clock;

    public MealPlanService(MealPlanRepository plans, RecipeService recipes, Clock clock) {
        this.plans = plans;
        this.recipes = recipes;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<MealPlan> findAll() {
        return plans.findAllByOrderByWeekStartDesc();
    }

    @Transactional(readOnly = true)
    public MealPlan get(LocalDate weekStart) {
        return plans.findByWeekStart(weekStart)
                .orElseThrow(() -> new NotFoundException("error.mealPlan.notFound", weekStart));
    }

    /** The plan covering today, otherwise the most recent one. */
    @Transactional(readOnly = true)
    public Optional<MealPlan> current() {
        LocalDate today = LocalDate.now(clock);
        return plans.findContaining(today).or(() -> plans.findAllByOrderByWeekStartDesc().stream().findFirst());
    }

    public MealPlan save(MealPlanCommand command) {
        requireUniqueKeys(command.entries());
        MealPlan plan = plans.findByWeekStart(command.weekStart()).orElseGet(() -> new MealPlan(command.weekStart()));
        plan.updatePeriod(command.weekEnd(), command.version(), clock.instant());
        plans.save(plan);

        Set<Recipe> previousRecipes = cookedRecipesOf(plan);
        Map<MealSlotKey, Recipe> cooked = saveCookedMeals(plan, command.entries());
        saveLeftovers(plan, command.entries(), cooked);
        plan.removeEntriesNotIn(command.entries().stream().map(MealPlanCommand.Entry::key).collect(Collectors.toSet()));

        previousRecipes.removeAll(cooked.values());
        previousRecipes.forEach(orphan -> recipes.delete(orphan.getId()));
        return plan;
    }

    public void delete(LocalDate weekStart) {
        MealPlan plan = get(weekStart);
        Set<Recipe> planRecipes = cookedRecipesOf(plan);
        plans.delete(plan);
        planRecipes.forEach(recipe -> recipes.delete(recipe.getId()));
    }

    private Map<MealSlotKey, Recipe> saveCookedMeals(MealPlan plan, List<MealPlanCommand.Entry> entries) {
        Map<MealSlotKey, Recipe> cooked = new HashMap<>();
        for (MealPlanCommand.Entry entry : entries) {
            if (entry.isLeftover()) {
                continue;
            }
            MealPlanEntry planEntry = plan.entryFor(entry.key());
            Recipe recipe = saveRecipe(planEntry, asMealPlanRecipe(entry.recipe()));
            planEntry.assign(recipe, entry.servings(), false);
            cooked.put(entry.key(), recipe);
        }
        return cooked;
    }

    private void saveLeftovers(MealPlan plan, List<MealPlanCommand.Entry> entries, Map<MealSlotKey, Recipe> cooked) {
        for (MealPlanCommand.Entry entry : entries) {
            if (!entry.isLeftover()) {
                continue;
            }
            Recipe origin = cooked.get(entry.leftoverOf());
            if (origin == null) {
                throw new InvalidInputException("error.mealPlan.unknownLeftoverOrigin",
                        entry.leftoverOf().date(), entry.leftoverOf().slot());
            }
            plan.entryFor(entry.key()).assign(origin, entry.servings(), true);
        }
    }

    private Recipe saveRecipe(MealPlanEntry planEntry, RecipeCommand command) {
        Recipe existing = planEntry.getRecipe();
        boolean reusable = existing != null && !planEntry.isLeftover() && existing.getKind() == RecipeKind.MEAL_PLAN;
        return reusable
                ? recipes.update(existing.getId(), command)
                : recipes.create(RecipeKind.MEAL_PLAN, command);
    }

    private static RecipeCommand asMealPlanRecipe(RecipeCommand command) {
        RecipeDetails details = command.details();
        RecipeDetails planDetails = new RecipeDetails(details.title(), details.description(), details.servings(),
                details.nutrition(), SourceType.MEAL_PLAN, details.sourceRef(), details.sourceUrl());
        return new RecipeCommand(planDetails, command.content(), command.categoryNames(), command.baseRecipeId());
    }

    private static Set<Recipe> cookedRecipesOf(MealPlan plan) {
        return plan.getEntries().stream()
                .filter(entry -> !entry.isLeftover())
                .map(MealPlanEntry::getRecipe)
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));
    }

    private static void requireUniqueKeys(List<MealPlanCommand.Entry> entries) {
        Set<MealSlotKey> seen = new HashSet<>();
        for (MealPlanCommand.Entry entry : entries) {
            if (!seen.add(entry.key())) {
                throw new InvalidInputException("error.mealPlan.duplicateSlot", entry.key().date(), entry.key().slot());
            }
        }
    }
}

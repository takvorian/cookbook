package de.tiktak.cookbook;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mariadb.MariaDBContainer;

import de.tiktak.cookbook.mealplan.MealPlan;
import de.tiktak.cookbook.mealplan.MealPlanCommand;
import de.tiktak.cookbook.mealplan.MealPlanService;
import de.tiktak.cookbook.mealplan.MealSlot;
import de.tiktak.cookbook.mealplan.MealSlotKey;
import de.tiktak.cookbook.note.InputMethod;
import de.tiktak.cookbook.note.NoteService;
import de.tiktak.cookbook.recipe.IngredientData;
import de.tiktak.cookbook.recipe.RecipeCommand;
import de.tiktak.cookbook.recipe.RecipeContent;
import de.tiktak.cookbook.recipe.RecipeDetails;
import de.tiktak.cookbook.recipe.RecipeKind;
import de.tiktak.cookbook.recipe.RecipeService;
import de.tiktak.cookbook.recipe.StepData;

/**
 * Runs the Flyway migration, Hibernate schema validation and the foreign key
 * behaviour against the real database. Skipped when Docker is not available
 * (local machine); always runs in CI.
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class MariaDbIntegrationTest {

    @Container
    @ServiceConnection
    static final MariaDBContainer MARIADB = new MariaDBContainer("mariadb:11.8");

    private static final LocalDate WEEK_START = LocalDate.of(2026, 11, 28);
    private static final MealSlotKey MONDAY_DINNER = new MealSlotKey(LocalDate.of(2026, 11, 30), MealSlot.DINNER);

    @Autowired
    MealPlanService plans;

    @Autowired
    RecipeService recipes;

    @Autowired
    NoteService notes;

    @Autowired
    TransactionTemplate transaction;

    /** Each service call commits on its own, like separate HTTP requests in production. */
    @Test
    void keepsNotesOfRemovedStepsAndCascadesDeletes() {
        long recipeId = transaction.execute(status ->
                savePlan(List.of("Einweichen", "Kochen")).getEntries().getFirst().getRecipe().getId());
        long secondStepId = transaction.execute(status -> recipes.get(recipeId).getSteps().get(1).getId());
        notes.add(recipeId, secondStepId, "Kuerzer kochen", InputMethod.VOICE);

        savePlan(List.of("Einweichen"));

        var recipeNotes = notes.forRecipe(recipeId);
        assertThat(recipeNotes.withoutStep()).singleElement()
                .satisfies(note -> assertThat(note.getStepTextSnapshot()).isEqualTo("Kochen"));

        plans.delete(WEEK_START);
        assertThat(recipes.search(RecipeKind.MEAL_PLAN, null, null)).isEmpty();
        assertThat(notes.forRecipe(recipeId).all()).isEmpty();
    }

    private MealPlan savePlan(List<String> steps) {
        RecipeContent content = new RecipeContent(
                List.of(new IngredientData(null, null, "Linsen", null)),
                steps.stream().map(text -> new StepData(text, null, Set.of(0))).toList());
        RecipeCommand recipe = new RecipeCommand(new RecipeDetails("Dal", null, 2, null, null, null, null),
                content, List.of(), null);
        return plans.save(new MealPlanCommand(WEEK_START, WEEK_START.plusDays(6), "v1",
                List.of(new MealPlanCommand.Entry(MONDAY_DINNER, 2, recipe, null))));
    }
}

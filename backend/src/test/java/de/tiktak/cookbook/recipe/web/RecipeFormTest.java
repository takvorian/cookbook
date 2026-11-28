package de.tiktak.cookbook.recipe.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

class RecipeFormTest {

    @Test
    void removingAnIngredientShiftsStepReferences() {
        RecipeForm form = formWithIngredients("Zwiebeln", "Knoblauch", "Öl");
        form.getSteps().add(step(0, 1, 2));

        form.removeIngredient(1);

        assertThat(form.getIngredients()).extracting(RecipeForm.IngredientRow::getName).containsExactly("Zwiebeln", "Öl");
        assertThat(form.getSteps().get(0).getIngredientPositions()).containsExactly(0, 1);
    }

    @Test
    void movingAnIngredientSwapsStepReferences() {
        RecipeForm form = formWithIngredients("Zwiebeln", "Knoblauch");
        form.getSteps().add(step(0));

        form.moveIngredient(0, 1);

        assertThat(form.getIngredients()).extracting(RecipeForm.IngredientRow::getName).containsExactly("Knoblauch", "Zwiebeln");
        assertThat(form.getSteps().get(0).getIngredientPositions()).containsExactly(1);
    }

    @Test
    void ignoresMovesBeyondTheEdges() {
        RecipeForm form = formWithIngredients("Zwiebeln", "Knoblauch");

        form.moveIngredient(0, -1);
        form.moveStep(5, 1);
        form.removeStep(3);

        assertThat(form.getIngredients()).extracting(RecipeForm.IngredientRow::getName).containsExactly("Zwiebeln", "Knoblauch");
    }

    @Test
    void removeEmptyRowsKeepsReferencesConsistent() {
        RecipeForm form = formWithIngredients("", "Knoblauch");
        form.getSteps().add(step(1));
        form.getSteps().add(new RecipeForm.StepRow(" ", null, List.of()));

        form.removeEmptyRows();

        assertThat(form.getIngredients()).hasSize(1);
        assertThat(form.getSteps()).singleElement()
                .satisfies(step -> assertThat(step.getIngredientPositions()).containsExactly(0));
    }

    @Test
    void editorCommandsChangeTheForm() {
        RecipeForm form = RecipeForm.empty();

        assertThat(EditorCommand.apply("addIngredient", form)).isTrue();
        assertThat(EditorCommand.apply("addStep", form)).isTrue();
        assertThat(EditorCommand.apply("removeStep:0", form)).isTrue();

        assertThat(form.getIngredients()).hasSize(2);
        assertThat(form.getSteps()).hasSize(1);
    }

    @Test
    void unknownOrMissingCommandsAreIgnored() {
        RecipeForm form = RecipeForm.empty();

        assertThat(EditorCommand.apply(null, form)).isFalse();
        assertThat(EditorCommand.apply("dropTable", form)).isFalse();
        assertThat(EditorCommand.apply("removeStep:x", form)).isTrue();
        assertThat(form.getSteps()).hasSize(1);
    }

    private static RecipeForm formWithIngredients(String... names) {
        RecipeForm form = new RecipeForm();
        for (String name : names) {
            form.getIngredients().add(new RecipeForm.IngredientRow(null, null, name, null));
        }
        return form;
    }

    private static RecipeForm.StepRow step(Integer... positions) {
        return new RecipeForm.StepRow("Schritt", null, new ArrayList<>(List.of(positions)));
    }
}

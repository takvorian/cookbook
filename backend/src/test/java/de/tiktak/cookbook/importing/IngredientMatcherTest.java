package de.tiktak.cookbook.importing;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import de.tiktak.cookbook.recipe.IngredientData;
import de.tiktak.cookbook.recipe.StepData;

class IngredientMatcherTest {

    private static final List<IngredientData> INGREDIENTS = List.of(
            new IngredientData(null, null, "Zwiebeln", null),
            new IngredientData(null, null, "Knoblauchzehe", null),
            new IngredientData(null, "EL", "Öl", null),
            new IngredientData(null, null, "rote Linsen", null));

    @Test
    void findsIngredientsMentionedInStep() {
        List<StepData> steps = IngredientMatcher.assign(INGREDIENTS,
                List.of("Die Zwiebel fein hacken.", "Linsen waschen und mit den Zwiebeln kochen."));

        assertThat(steps.get(0).ingredientPositions()).containsExactly(0);
        assertThat(steps.get(1).ingredientPositions()).containsExactly(0, 3);
    }

    @Test
    void ignoresShortWordsToAvoidFalseMatches() {
        assertThat(IngredientMatcher.matching(INGREDIENTS, "Im Ölbad frittieren")).isEmpty();
    }
}

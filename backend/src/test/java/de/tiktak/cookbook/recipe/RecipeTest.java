package de.tiktak.cookbook.recipe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import de.tiktak.cookbook.common.InvalidInputException;

class RecipeTest {

    private static final Instant CREATED = Instant.parse("2026-11-28T08:00:00Z");
    private static final Instant UPDATED = Instant.parse("2026-11-29T08:00:00Z");

    @Test
    void updatingContentKeepsRowsAtTheSamePosition() {
        Recipe recipe = recipeWith(content(List.of("Zwiebeln", "Knoblauch"), List.of("Hacken", "Pressen")));
        Step firstStep = recipe.getSteps().get(0);
        Ingredient firstIngredient = recipe.getIngredients().get(0);

        recipe.replaceContent(content(List.of("Schalotten"), List.of("Fein hacken")), UPDATED);

        assertThat(recipe.getSteps()).containsExactly(firstStep);
        assertThat(firstStep.getText()).isEqualTo("Fein hacken");
        assertThat(recipe.getIngredients()).containsExactly(firstIngredient);
        assertThat(firstIngredient.getName()).isEqualTo("Schalotten");
        assertThat(recipe.getUpdatedAt()).isEqualTo(UPDATED);
    }

    @Test
    void addsRowsWhenContentGrows() {
        Recipe recipe = recipeWith(content(List.of("Reis"), List.of("Waschen")));

        recipe.replaceContent(content(List.of("Reis", "Wasser"), List.of("Waschen", "Kochen", "Ruhen")), UPDATED);

        assertThat(recipe.getSteps()).extracting(Step::getPosition).containsExactly(0, 1, 2);
        assertThat(recipe.getIngredients()).extracting(Ingredient::getName).containsExactly("Reis", "Wasser");
    }

    @Test
    void returnsIngredientsOfAStep() {
        RecipeContent content = new RecipeContent(
                List.of(ingredient("Zwiebeln"), ingredient("Öl"), ingredient("Salz")),
                List.of(new StepData("Zwiebeln in Öl braten", 5, Set.of(1, 0))));
        Recipe recipe = recipeWith(content);

        assertThat(recipe.ingredientsOf(recipe.getSteps().get(0))).extracting(Ingredient::getName)
                .containsExactly("Zwiebeln", "Öl");
    }

    @Test
    void copyIsIndependentAndKeepsContent() {
        Recipe original = recipeWith(content(List.of("Linsen"), List.of("Kochen")));

        Recipe copy = original.copy(RecipeKind.STANDARD, UPDATED);

        assertThat(copy).isNotSameAs(original);
        assertThat(copy.content()).isEqualTo(original.content());
        assertThat(copy.getCreatedAt()).isEqualTo(UPDATED);
    }

    @Test
    void rejectsDerivationCycles() {
        Recipe base = recipeWith(RecipeContent.EMPTY);
        Recipe variant = recipeWith(RecipeContent.EMPTY);
        variant.deriveFrom(base);

        assertThatThrownBy(() -> base.deriveFrom(variant)).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> base.deriveFrom(base)).isInstanceOf(InvalidInputException.class);
    }

    @Test
    void contentRejectsReferencesToMissingIngredients() {
        assertThatThrownBy(() -> new RecipeContent(List.of(ingredient("Reis")),
                List.of(new StepData("Kochen", null, Set.of(3)))))
                .isInstanceOf(InvalidInputException.class)
                .hasMessage("error.recipe.unknownIngredientReference");
    }

    @Test
    void contentRejectsEmptyStepsAndNames() {
        assertThatThrownBy(() -> new RecipeContent(List.of(), List.of(StepData.of(" "))))
                .hasMessage("error.recipe.stepTextMissing");
        assertThatThrownBy(() -> new RecipeContent(List.of(ingredient(" ")), List.of()))
                .hasMessage("error.recipe.ingredientNameMissing");
    }

    @Test
    void detailsNormaliseBlankValues() {
        RecipeDetails details = new RecipeDetails("  Dal  ", " ", null, null, null, "", null);

        assertThat(details.title()).isEqualTo("Dal");
        assertThat(details.description()).isNull();
        assertThat(details.sourceType()).isEqualTo(SourceType.MANUAL);
        assertThat(details.nutrition()).isEqualTo(Nutrition.UNKNOWN);
        assertThat(details.sourceRef()).isNull();
    }

    @Test
    void detailsRejectInvalidValues() {
        assertThatThrownBy(() -> new RecipeDetails(" ", null, null, null, null, null, null))
                .hasMessage("error.recipe.invalidTitle");
        assertThatThrownBy(() -> new RecipeDetails("Dal", null, 0, null, null, null, null))
                .hasMessage("error.recipe.invalidServings");
    }

    @Test
    void detailsAcceptOnlyWebAddressesAsSourceUrl() {
        RecipeDetails details = new RecipeDetails("Dal", null, null, null, SourceType.PDF, "dal.pdf",
                " https://shibaskitchen.de/mung-dal/ ");

        assertThat(details.sourceUrl()).isEqualTo("https://shibaskitchen.de/mung-dal/");
        assertThat(new RecipeDetails("Dal", null, null, null, null, null, " ").sourceUrl()).isNull();
        for (String invalid : List.of("javascript:alert(1)", "shibaskitchen.de", "https://a b.de",
                "https://x.de/" + "a".repeat(RecipeDetails.MAX_SOURCE_URL_LENGTH))) {
            assertThatThrownBy(() -> new RecipeDetails("Dal", null, null, null, null, null, invalid))
                    .hasMessage("error.recipe.invalidSourceUrl");
        }
    }

    static Recipe recipeWith(RecipeContent content) {
        Recipe recipe = new Recipe(RecipeKind.STANDARD,
                new RecipeDetails("Dal", null, 2, null, SourceType.MANUAL, null, null), CREATED);
        recipe.replaceContent(content, CREATED);
        return recipe;
    }

    static RecipeContent content(List<String> ingredientNames, List<String> stepTexts) {
        return new RecipeContent(ingredientNames.stream().map(RecipeTest::ingredient).toList(),
                stepTexts.stream().map(StepData::of).toList());
    }

    static IngredientData ingredient(String name) {
        return new IngredientData(BigDecimal.ONE, "g", name, null);
    }
}

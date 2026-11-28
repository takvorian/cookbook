package de.tiktak.cookbook.recipe;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import de.tiktak.cookbook.recipe.IngredientDifference.Change;

class IngredientComparisonTest {

    @Test
    void classifiesEveryIngredient() {
        List<IngredientData> base = List.of(
                ingredient("200", "g", "Mung Dal"),
                ingredient("2", null, "Kartoffeln"),
                ingredient("1", "TL", "Ghee"));
        List<IngredientData> variant = List.of(
                ingredient("200.0", "G", "mung dal"),
                ingredient("300", "g", "Kartoffeln"),
                ingredient("2", null, "Eier"));

        List<IngredientDifference> differences = IngredientComparison.compare(base, variant);

        assertThat(differences).extracting(IngredientDifference::name, IngredientDifference::change)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("mung dal", Change.UNCHANGED),
                        org.assertj.core.groups.Tuple.tuple("Kartoffeln", Change.CHANGED),
                        org.assertj.core.groups.Tuple.tuple("Eier", Change.ADDED),
                        org.assertj.core.groups.Tuple.tuple("Ghee", Change.REMOVED));
    }

    @Test
    void treatsMissingQuantitiesAsEqualOnlyIfBothAreMissing() {
        var differences = IngredientComparison.compare(
                List.of(new IngredientData(null, null, "Salz", null)),
                List.of(new IngredientData(BigDecimal.ONE, "Prise", "Salz", null)));

        assertThat(differences).singleElement().extracting(IngredientDifference::change).isEqualTo(Change.CHANGED);
    }

    private static IngredientData ingredient(String quantity, String unit, String name) {
        return new IngredientData(new BigDecimal(quantity), unit, name, null);
    }
}

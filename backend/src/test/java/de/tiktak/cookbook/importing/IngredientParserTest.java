package de.tiktak.cookbook.importing;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

import de.tiktak.cookbook.recipe.IngredientData;

class IngredientParserTest {

    @Test
    void parsesQuantityAndName() {
        assertIngredient(IngredientParser.parse("3 Zwiebeln"), "3", null, "Zwiebeln", null);
    }

    @Test
    void parsesUnitAndFraction() {
        assertIngredient(IngredientParser.parse("½ TL Kurkuma"), "0.5", "TL", "Kurkuma", null);
    }

    @Test
    void parsesUnitWithoutSpace() {
        assertIngredient(IngredientParser.parse("200g Mehl"), "200", "g", "Mehl", null);
    }

    @Test
    void takesTrailingParenthesesAsNote() {
        assertIngredient(IngredientParser.parse("200 g Mung Dal Chilka (Vorrat, seit Sonntag eingeweicht)"),
                "200", "g", "Mung Dal Chilka", "Vorrat, seit Sonntag eingeweicht");
    }

    @Test
    void keepsPluralSuffixInParenthesesWithoutSpace() {
        assertIngredient(IngredientParser.parse("1 große Zwiebel(n)"), "1", null, "große Zwiebel(n)", null);
    }

    @Test
    void keepsRangesAsNote() {
        assertIngredient(IngredientParser.parse("1-2 EL Olivenöl"), null, "EL", "Olivenöl", "1–2");
    }

    @Test
    void acceptsUnitWithTrailingDot() {
        assertIngredient(IngredientParser.parse("1 Pck. Backpulver"), "1", "Pck.", "Backpulver", null);
    }

    @Test
    void readsLinesWithoutQuantity() {
        assertIngredient(IngredientParser.parse("Salz und Pfeffer"), null, null, "Salz und Pfeffer", null);
    }

    @Test
    void doesNotTreatLastWordAsUnit() {
        assertIngredient(IngredientParser.parse("2 Eier"), "2", null, "Eier", null);
    }

    @Test
    void parseLinesSkipsBulletsAndEmptyLines() {
        var ingredients = IngredientParser.parseLines("- 2 Eier\n\n• 1 Prise Salz\n");

        assertThat(ingredients).extracting(IngredientData::name).containsExactly("Eier", "Salz");
        assertThat(ingredients.get(1).unit()).isEqualTo("Prise");
    }

    private static void assertIngredient(IngredientData actual, String quantity, String unit, String name,
                                         String note) {
        if (quantity == null) {
            assertThat(actual.quantity()).isNull();
        } else {
            assertThat(actual.quantity()).isEqualByComparingTo(new BigDecimal(quantity));
        }
        assertThat(actual.unit()).isEqualTo(unit);
        assertThat(actual.name()).isEqualTo(name);
        assertThat(actual.note()).isEqualTo(note);
    }
}

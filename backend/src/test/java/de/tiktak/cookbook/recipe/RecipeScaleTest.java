package de.tiktak.cookbook.recipe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RecipeScaleTest {

    private static final Function<BigDecimal, String> PLAIN = BigDecimal::toPlainString;

    @Test
    void keepsTheOriginalAmountsWithoutRequestedServings() {
        RecipeScale scale = RecipeScale.of(2, null);

        assertThat(scale.servings()).isEqualTo(2);
        assertThat(scale.isScaled()).isFalse();
        assertThat(scale.quantity(new BigDecimal("0.333"), "TL")).isEqualByComparingTo("0.333");
        assertThat(scale.text("{{200 g}} Mung Dal waschen", PLAIN)).isEqualTo("200 g Mung Dal waschen");
    }

    @Test
    void cannotScaleRecipesWithoutServings() {
        RecipeScale scale = RecipeScale.of(null, 4);

        assertThat(scale.servings()).isNull();
        assertThat(scale.quantity(BigDecimal.TEN, "g")).isEqualByComparingTo("10");
    }

    @Test
    void rejectsServingsOutsideTheAllowedRange() {
        assertThatThrownBy(() -> RecipeScale.of(2, 0)).hasMessage("error.recipe.invalidServings");
        assertThatThrownBy(() -> RecipeScale.of(2, RecipeScale.MAX_SERVINGS + 1))
                .hasMessage("error.recipe.invalidServings");
    }

    @Test
    void scalesEveryMarkerOnItsOwnSoPartialAmountsWork() {
        RecipeScale scale = RecipeScale.of(2, 4);

        String text = scale.text("{{½ TL}} Salz zum Dal, den Rest ({{½ TL}}) später. 9 Minuten kochen.", PLAIN);

        assertThat(text).isEqualTo("1 TL Salz zum Dal, den Rest (1 TL) später. 9 Minuten kochen.");
    }

    @Test
    void scalesRangesAmountsWithoutUnitAndKeepsUnknownMarkersReadable() {
        RecipeScale scale = RecipeScale.of(4, 2);

        assertThat(scale.text("{{3}} Zwiebeln und {{1–2}} Chilis", PLAIN)).isEqualTo("1.5 Zwiebeln und 0.5–1 Chilis");
        assertThat(scale.text("{{200g}} Mehl", PLAIN)).isEqualTo("100 g Mehl");
        assertThat(scale.text("{{etwas}} Öl und {{1,5 kg}} Kartoffeln", PLAIN))
                .isEqualTo("etwas Öl und 0.75 kg Kartoffeln");
        assertThat(scale.text("ohne Markierung {{", PLAIN)).isEqualTo("ohne Markierung {{");
    }

    @ParameterizedTest
    @CsvSource({
            "333.33, g,   335",
            "46.6,   g,   47",
            "7.2,    ml,  7",
            "0.1,    g,   0.5",
            "1.733,  kg,  1.75",
            "0.83,   TL,  0.75",
            "0.4,    EL,  0.333",
            "0.05,   Prise, 0.25",
            "1.6,    '',  1.667",
            "4.2,    Stück, 4",
            "4.3,    Stück, 4.5",
            "13.4,   Dosen, 13"
    })
    void roundsToAmountsThatCanBeMeasured(String value, String unit, String expected) {
        assertThat(RecipeScale.round(new BigDecimal(value), unit)).isEqualByComparingTo(expected);
    }
}

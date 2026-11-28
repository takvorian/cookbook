package de.tiktak.cookbook.importing;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class QuantityParserTest {

    @ParameterizedTest
    @CsvSource({
        "2, 2",
        "'2,5', 2.5",
        "1.5, 1.5",
        "½, 0.5",
        "1 ½, 1.5",
        "1½, 1.5",
        "1/2, 0.5",
        "1 1/2, 1.5",
        "¾, 0.75",
        "250, 250"
    })
    void parsesKitchenNotations(String text, String expected) {
        assertThat(QuantityParser.parse(text)).hasValueSatisfying(
                value -> assertThat(value).isEqualByComparingTo(new BigDecimal(expected)));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"etwas", "1/0", "2 Stück", " "})
    void rejectsTextThatIsNoQuantity(String text) {
        assertThat(QuantityParser.parse(text)).isEmpty();
    }
}

package de.tiktak.cookbook.importing;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class StepSplitterTest {

    @Test
    void splitsSentencesIntoSingleSteps() {
        assertThat(StepSplitter.split("Die Zwiebeln hacken. Den Knoblauch pressen. Alles in Öl anbraten."))
                .containsExactly("Die Zwiebeln hacken.", "Den Knoblauch pressen.", "Alles in Öl anbraten.");
    }

    @Test
    void doesNotSplitAtAbbreviations() {
        assertThat(StepSplitter.split("Gewürze, z. B. Kreuzkümmel, zugeben. Ca. 5 Min. köcheln lassen."))
                .containsExactly("Gewürze, z. B. Kreuzkümmel, zugeben.", "Ca. 5 Min. köcheln lassen.");
    }

    @Test
    void splitsNumberedItems() {
        assertThat(StepSplitter.split("1. Wasser kochen\n2. Nudeln zugeben\n3) Abgießen"))
                .containsExactly("Wasser kochen", "Nudeln zugeben", "Abgießen");
    }

    @Test
    void splitsLinesAndRemovesBullets() {
        assertThat(StepSplitter.split("- Ofen vorheizen\r\n\r\n- Blech fetten"))
                .containsExactly("Ofen vorheizen", "Blech fetten");
    }

    @Test
    void returnsNothingForBlankText() {
        assertThat(StepSplitter.split("  ")).isEmpty();
        assertThat(StepSplitter.split(null)).isEmpty();
    }
}

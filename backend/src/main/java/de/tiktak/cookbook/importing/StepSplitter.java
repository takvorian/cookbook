package de.tiktak.cookbook.importing;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Splits instruction text into single steps: by numbered items, by lines,
 * and finally by sentences, so that each step is one action.
 */
public final class StepSplitter {

    private static final Pattern NUMBERED_ITEM = Pattern.compile("(?m)^\\s*(?:\\d+[.)]|Schritt\\s+\\d+:?|Step\\s+\\d+:?)\\s+");
    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?])\\s+(?=[\\p{Lu}\"„])");
    private static final Pattern BULLET = Pattern.compile("^[-•*·▪]+\\s*");

    /** Abbreviations whose period must not end a sentence. */
    private static final List<String> ABBREVIATIONS = List.of(
            "z. B.", "z.B.", "ca.", "evtl.", "bzw.", "ggf.", "u. a.", "usw.", "etc.", "Min.", "Std.", "Sek.",
            "Pck.", "Msp.", "EL.", "TL.", "Stk.", "max.", "min.", "inkl.", "d. h.", "Nr.", "vgl.", "o. Ä.");
    private static final char PROTECTED_PERIOD = '․';

    private StepSplitter() {
    }

    public static List<String> split(String instructions) {
        if (instructions == null || instructions.isBlank()) {
            return List.of();
        }
        List<String> steps = new ArrayList<>();
        for (String block : blocks(instructions)) {
            steps.addAll(sentences(block));
        }
        return steps;
    }

    private static List<String> blocks(String text) {
        String normalized = text.replace("\r\n", "\n").replace(' ', ' ');
        String[] parts = NUMBERED_ITEM.matcher(normalized).find()
                ? NUMBERED_ITEM.split(normalized)
                : normalized.split("\n");
        return Arrays.stream(parts)
                .map(part -> BULLET.matcher(part.strip()).replaceFirst(""))
                .map(part -> part.replaceAll("\\s+", " ").strip())
                .filter(part -> !part.isEmpty())
                .toList();
    }

    private static List<String> sentences(String block) {
        String protectedText = protectAbbreviations(block);
        return Arrays.stream(SENTENCE_END.split(protectedText))
                .map(sentence -> sentence.replace(PROTECTED_PERIOD, '.').strip())
                .filter(sentence -> !sentence.isEmpty())
                .toList();
    }

    private static String protectAbbreviations(String text) {
        String result = text;
        for (String abbreviation : ABBREVIATIONS) {
            result = result.replace(abbreviation, abbreviation.replace('.', PROTECTED_PERIOD));
        }
        return result;
    }
}

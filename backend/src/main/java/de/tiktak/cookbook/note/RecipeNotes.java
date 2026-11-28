package de.tiktak.cookbook.note;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The notes of one recipe in creation order, grouped by step id; notes of
 * removed steps are kept separately.
 */
public record RecipeNotes(List<StepNote> all, Map<Long, List<StepNote>> byStepId, List<StepNote> withoutStep) {

    public static RecipeNotes of(List<StepNote> notesInCreationOrder) {
        Map<Long, List<StepNote>> byStep = notesInCreationOrder.stream()
                .filter(note -> note.getStep().isPresent())
                .collect(Collectors.groupingBy(note -> note.getStep().orElseThrow().getId()));
        List<StepNote> orphaned = notesInCreationOrder.stream().filter(note -> note.getStep().isEmpty()).toList();
        return new RecipeNotes(List.copyOf(notesInCreationOrder), byStep, orphaned);
    }

    public List<StepNote> forStep(long stepId) {
        return byStepId.getOrDefault(stepId, List.of());
    }
}

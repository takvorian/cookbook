package de.tiktak.cookbook.note.api;

import java.time.Instant;

import de.tiktak.cookbook.note.InputMethod;
import de.tiktak.cookbook.note.StepNote;

/**
 * @param stepId   {@code null} if the step was removed from the recipe
 * @param stepText text of the step when the note was taken
 */
public record NoteResponse(long id, Long stepId, String stepText, String text, InputMethod inputMethod,
                           Instant createdAt) {

    public static NoteResponse of(StepNote note) {
        Long stepId = note.getStep().map(step -> step.getId()).orElse(null);
        return new NoteResponse(note.getId(), stepId, note.getStepTextSnapshot(), note.getText(),
                note.getInputMethod(), note.getCreatedAt());
    }
}

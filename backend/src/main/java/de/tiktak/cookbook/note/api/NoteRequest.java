package de.tiktak.cookbook.note.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import de.tiktak.cookbook.note.InputMethod;
import de.tiktak.cookbook.note.NoteService;

/**
 * @param inputMethod {@code VOICE} for dictated notes; defaults to {@code TYPED}
 */
public record NoteRequest(@NotBlank @Size(max = NoteService.MAX_TEXT_LENGTH) String text, InputMethod inputMethod) {
}

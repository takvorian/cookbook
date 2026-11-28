package de.tiktak.cookbook.note;

import java.time.Clock;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.tiktak.cookbook.common.InvalidInputException;
import de.tiktak.cookbook.common.NotFoundException;
import de.tiktak.cookbook.recipe.Recipe;
import de.tiktak.cookbook.recipe.RecipeDeleted;
import de.tiktak.cookbook.recipe.RecipeService;
import de.tiktak.cookbook.recipe.RecipeStepsRemoved;
import de.tiktak.cookbook.recipe.Step;

@Service
@Transactional
public class NoteService {

    public static final int MAX_TEXT_LENGTH = 4000;

    private final StepNoteRepository notes;
    private final RecipeService recipes;
    private final Clock clock;

    public NoteService(StepNoteRepository notes, RecipeService recipes, Clock clock) {
        this.notes = notes;
        this.recipes = recipes;
        this.clock = clock;
    }

    public StepNote add(long recipeId, long stepId, String text, InputMethod inputMethod) {
        String normalized = text == null ? "" : text.strip();
        if (normalized.isEmpty() || normalized.length() > MAX_TEXT_LENGTH) {
            throw new InvalidInputException("error.note.invalidText");
        }
        Recipe recipe = recipes.get(recipeId);
        Step step = recipe.findStep(stepId)
                .orElseThrow(() -> new NotFoundException("error.step.notFound", stepId, recipeId));
        InputMethod method = inputMethod == null ? InputMethod.TYPED : inputMethod;
        return notes.save(new StepNote(step, normalized, method, clock.instant()));
    }

    @Transactional(readOnly = true)
    public RecipeNotes forRecipe(long recipeId) {
        return RecipeNotes.of(notes.findByRecipe(recipeId));
    }

    /** Keeps notes of removed steps, see {@link StepNote}. */
    @EventListener
    void onStepsRemoved(RecipeStepsRemoved event) {
        notes.findByStepIds(event.stepIds()).forEach(StepNote::detachFromStep);
    }

    @EventListener
    void onRecipeDeleted(RecipeDeleted event) {
        notes.deleteAll(notes.findByRecipe(event.recipeId()));
    }

    /** Deletes a note and returns the id of the recipe it belonged to. */
    public long delete(long noteId) {
        StepNote note = notes.findById(noteId)
                .orElseThrow(() -> new NotFoundException("error.note.notFound", noteId));
        long recipeId = note.getRecipe().getId();
        notes.delete(note);
        return recipeId;
    }
}

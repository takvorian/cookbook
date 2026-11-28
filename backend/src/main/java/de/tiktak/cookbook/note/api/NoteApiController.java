package de.tiktak.cookbook.note.api;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import de.tiktak.cookbook.note.NoteService;

/** Notes are created below their recipe step, see {@code RecipeApiController}. */
@RestController
@RequestMapping("/api/v1/notes")
public class NoteApiController {

    private final NoteService notes;

    public NoteApiController(NoteService notes) {
        this.notes = notes;
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        notes.delete(id);
    }
}

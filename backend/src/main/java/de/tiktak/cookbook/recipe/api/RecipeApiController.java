package de.tiktak.cookbook.recipe.api;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import de.tiktak.cookbook.common.web.DisplayFormatter;
import de.tiktak.cookbook.note.NoteService;
import de.tiktak.cookbook.note.api.NoteRequest;
import de.tiktak.cookbook.note.api.NoteResponse;
import de.tiktak.cookbook.recipe.Recipe;
import de.tiktak.cookbook.recipe.RecipeKind;
import de.tiktak.cookbook.recipe.RecipeScale;
import de.tiktak.cookbook.recipe.RecipeService;

@RestController
@RequestMapping("/api/v1/recipes")
@Transactional
public class RecipeApiController {

    private final RecipeService recipes;
    private final NoteService notes;
    private final DisplayFormatter format;

    public RecipeApiController(RecipeService recipes, NoteService notes, DisplayFormatter format) {
        this.recipes = recipes;
        this.notes = notes;
        this.format = format;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<RecipeSummary> search(@RequestParam(defaultValue = "STANDARD") RecipeKind kind,
                                      @RequestParam(required = false) Long category,
                                      @RequestParam(required = false) String q) {
        return recipes.search(kind, category, q).stream().map(RecipeApiMapper::toSummary).toList();
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public RecipeResponse get(@PathVariable long id, @RequestParam(required = false) Integer servings) {
        Recipe recipe = recipes.get(id);
        return response(recipe, RecipeScale.of(recipe.getServings(), servings));
    }

    @PostMapping
    public ResponseEntity<RecipeResponse> create(@Valid @RequestBody RecipeRequest request) {
        return created(recipes.create(RecipeKind.STANDARD, RecipeApiMapper.toCommand(request)));
    }

    @PutMapping("/{id}")
    public RecipeResponse update(@PathVariable long id, @Valid @RequestBody RecipeRequest request) {
        return response(recipes.update(id, RecipeApiMapper.toCommand(request)));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable long id) {
        recipes.delete(id);
    }

    @PostMapping("/{id}/variants")
    public ResponseEntity<RecipeResponse> deriveVariant(@PathVariable long id) {
        return created(recipes.deriveVariant(id));
    }

    @PostMapping("/{id}/adopt")
    public ResponseEntity<RecipeResponse> adoptIntoCollection(@PathVariable long id) {
        return created(recipes.adoptIntoCollection(id));
    }

    @GetMapping("/{id}/notes")
    @Transactional(readOnly = true)
    public List<NoteResponse> notes(@PathVariable long id) {
        recipes.get(id);
        return notes.forRecipe(id).all().stream().map(NoteResponse::of).toList();
    }

    @PostMapping("/{recipeId}/steps/{stepId}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public NoteResponse addNote(@PathVariable long recipeId, @PathVariable long stepId,
                                @Valid @RequestBody NoteRequest request) {
        return NoteResponse.of(notes.add(recipeId, stepId, request.text(), request.inputMethod()));
    }

    private RecipeResponse response(Recipe recipe) {
        return response(recipe, RecipeScale.of(recipe.getServings(), null));
    }

    private RecipeResponse response(Recipe recipe, RecipeScale scale) {
        return RecipeApiMapper.toResponse(recipe, notes.forRecipe(recipe.getId()), recipes.variantsOf(recipe), scale,
                format::quantity);
    }

    private ResponseEntity<RecipeResponse> created(Recipe recipe) {
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/recipes/{id}").buildAndExpand(recipe.getId()).toUri();
        return ResponseEntity.created(location).body(response(recipe));
    }
}

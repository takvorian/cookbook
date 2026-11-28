package de.tiktak.cookbook.importing.api;

import java.net.URI;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import de.tiktak.cookbook.importing.ImportService;
import de.tiktak.cookbook.recipe.Recipe;
import de.tiktak.cookbook.recipe.RecipeDetails;
import de.tiktak.cookbook.recipe.api.RecipeApiMapper;
import de.tiktak.cookbook.recipe.api.RecipeSummary;

/**
 * Imports from web pages and plain text. The created recipe is a draft that can
 * be refined with {@code PUT /api/v1/recipes/{id}}.
 */
@RestController
@RequestMapping("/api/v1/imports")
@Transactional
public class ImportApiController {

    private final ImportService imports;

    public ImportApiController(ImportService imports) {
        this.imports = imports;
    }

    @PostMapping("/url")
    public ResponseEntity<RecipeSummary> importUrl(@Valid @RequestBody UrlImportRequest request) {
        return created(imports.importFromUrl(request.url()));
    }

    @PostMapping("/text")
    public ResponseEntity<RecipeSummary> importText(@Valid @RequestBody TextImportRequest request) {
        return created(imports.importFromText(request.title(), request.ingredients(), request.instructions()));
    }

    private static ResponseEntity<RecipeSummary> created(Recipe recipe) {
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/recipes/{id}").buildAndExpand(recipe.getId()).toUri();
        return ResponseEntity.created(location).body(RecipeApiMapper.toSummary(recipe));
    }

    public record UrlImportRequest(@NotBlank @Size(max = 1000) String url) {
    }

    /**
     * @param ingredients one ingredient per line
     * @param instructions free text; it is split into single steps
     */
    public record TextImportRequest(@NotBlank @Size(max = RecipeDetails.MAX_TITLE_LENGTH) String title,
                                    String ingredients,
                                    String instructions) {
    }
}

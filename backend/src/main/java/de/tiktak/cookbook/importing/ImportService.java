package de.tiktak.cookbook.importing;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.tiktak.cookbook.recipe.Recipe;
import de.tiktak.cookbook.recipe.RecipeKind;
import de.tiktak.cookbook.recipe.RecipeService;
import de.tiktak.cookbook.recipe.SourceType;

/**
 * Creates recipes from web pages and pasted text. PDFs and screenshots are
 * converted locally by Claude Code and arrive through the regular REST API.
 */
@Service
@Transactional
public class ImportService {

    private final HtmlFetcher fetcher;
    private final SchemaOrgRecipeExtractor extractor;
    private final RecipeService recipes;

    public ImportService(HtmlFetcher fetcher, SchemaOrgRecipeExtractor extractor, RecipeService recipes) {
        this.fetcher = fetcher;
        this.extractor = extractor;
        this.recipes = recipes;
    }

    public Recipe importFromUrl(String url) {
        String html = fetcher.fetch(url.strip());
        ImportedRecipe imported = extractor.extract(html, url.strip())
                .orElseThrow(() -> new ImportFailedException("error.import.noRecipeFound", url));
        return recipes.create(RecipeKind.STANDARD, RecipeDraftFactory.create(imported, SourceType.URL));
    }

    public Recipe importFromText(String title, String ingredientsText, String instructionsText) {
        ImportedRecipe imported = new ImportedRecipe(title, null, null, null,
                ingredientsText == null ? List.of() : ingredientsText.lines().toList(),
                instructionsText == null ? List.of() : List.of(instructionsText),
                List.of(), null);
        return recipes.create(RecipeKind.STANDARD, RecipeDraftFactory.create(imported, SourceType.TEXT));
    }
}

package de.tiktak.cookbook.recipe.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

import de.tiktak.cookbook.category.Category;
import de.tiktak.cookbook.note.RecipeNotes;
import de.tiktak.cookbook.note.api.NoteResponse;
import de.tiktak.cookbook.recipe.Ingredient;
import de.tiktak.cookbook.recipe.IngredientData;
import de.tiktak.cookbook.recipe.Nutrition;
import de.tiktak.cookbook.recipe.Recipe;
import de.tiktak.cookbook.recipe.RecipeCommand;
import de.tiktak.cookbook.recipe.RecipeContent;
import de.tiktak.cookbook.recipe.RecipeDetails;
import de.tiktak.cookbook.recipe.RecipeScale;
import de.tiktak.cookbook.recipe.Step;
import de.tiktak.cookbook.recipe.StepData;

/** Converts between REST representations and domain objects. */
public final class RecipeApiMapper {

    private RecipeApiMapper() {
    }

    public static RecipeCommand toCommand(RecipeRequest request) {
        Nutrition nutrition = Optional.ofNullable(request.nutrition()).map(NutritionDto::toNutrition).orElse(null);
        RecipeDetails details = new RecipeDetails(request.title(), request.description(), request.servings(),
                nutrition, request.sourceType(), request.sourceRef(), request.sourceUrl());
        List<IngredientData> ingredients = Optional.ofNullable(request.ingredients()).orElse(List.of()).stream()
                .map(i -> new IngredientData(i.quantity(), i.unit(), i.name(), i.note()))
                .toList();
        List<StepData> steps = Optional.ofNullable(request.steps()).orElse(List.of()).stream()
                .map(s -> new StepData(s.text(), s.durationMinutes(), s.ingredientPositions()))
                .toList();
        return new RecipeCommand(details, new RecipeContent(ingredients, steps), request.categories(),
                request.baseRecipeId());
    }

    /**
     * @param scale  servings to show the amounts for
     * @param format formats converted amounts inside step texts
     */
    public static RecipeResponse toResponse(Recipe recipe, RecipeNotes notes, List<Recipe> variants, RecipeScale scale,
                                            Function<BigDecimal, String> format) {
        return new RecipeResponse(
                recipe.getId(),
                recipe.getTitle(),
                recipe.getDescription(),
                recipe.getServings(),
                scale.servings(),
                NutritionDto.of(recipe.getNutrition()),
                recipe.getKind(),
                recipe.getSourceType(),
                recipe.getSourceRef(),
                recipe.getSourceUrl(),
                categoryNames(recipe),
                recipe.getBaseRecipe().map(RecipeApiMapper::reference).orElse(null),
                variants.stream().map(RecipeApiMapper::reference).toList(),
                recipe.getIngredients().stream().map(ingredient -> ingredient(ingredient, scale)).toList(),
                recipe.getSteps().stream().map(step -> step(step, notes, scale, format)).toList(),
                notes.withoutStep().stream().map(NoteResponse::of).toList(),
                recipe.getCreatedAt(),
                recipe.getUpdatedAt());
    }

    public static RecipeSummary toSummary(Recipe recipe) {
        return new RecipeSummary(recipe.getId(), recipe.getTitle(), recipe.getKind(), recipe.getServings(),
                recipe.getNutrition().kcal(), categoryNames(recipe), recipe.getSteps().size());
    }

    private static RecipeResponse.RecipeReference reference(Recipe recipe) {
        return new RecipeResponse.RecipeReference(recipe.getId(), recipe.getTitle());
    }

    private static RecipeResponse.IngredientResponse ingredient(Ingredient ingredient, RecipeScale scale) {
        return new RecipeResponse.IngredientResponse(ingredient.getId(), ingredient.getPosition(),
                ingredient.getQuantity(), scale.quantity(ingredient.getQuantity(), ingredient.getUnit()),
                ingredient.getUnit(), ingredient.getName(), ingredient.getNote());
    }

    private static RecipeResponse.StepResponse step(Step step, RecipeNotes notes, RecipeScale scale,
                                                    Function<BigDecimal, String> format) {
        return new RecipeResponse.StepResponse(step.getId(), step.getPosition(), step.getText(),
                scale.text(step.getText(), format),
                step.getDurationMinutes(), step.getIngredientPositions(),
                notes.forStep(step.getId()).stream().map(NoteResponse::of).toList());
    }

    private static List<String> categoryNames(Recipe recipe) {
        return recipe.getSortedCategories().stream().map(Category::getName).toList();
    }
}

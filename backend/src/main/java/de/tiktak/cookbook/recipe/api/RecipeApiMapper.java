package de.tiktak.cookbook.recipe.api;

import java.util.List;
import java.util.Optional;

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

    public static RecipeResponse toResponse(Recipe recipe, RecipeNotes notes, List<Recipe> variants) {
        return new RecipeResponse(
                recipe.getId(),
                recipe.getTitle(),
                recipe.getDescription(),
                recipe.getServings(),
                NutritionDto.of(recipe.getNutrition()),
                recipe.getKind(),
                recipe.getSourceType(),
                recipe.getSourceRef(),
                recipe.getSourceUrl(),
                categoryNames(recipe),
                recipe.getBaseRecipe().map(RecipeApiMapper::reference).orElse(null),
                variants.stream().map(RecipeApiMapper::reference).toList(),
                recipe.getIngredients().stream().map(RecipeApiMapper::ingredient).toList(),
                recipe.getSteps().stream().map(step -> step(step, notes)).toList(),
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

    private static RecipeResponse.IngredientResponse ingredient(Ingredient ingredient) {
        return new RecipeResponse.IngredientResponse(ingredient.getId(), ingredient.getPosition(),
                ingredient.getQuantity(), ingredient.getUnit(), ingredient.getName(), ingredient.getNote());
    }

    private static RecipeResponse.StepResponse step(Step step, RecipeNotes notes) {
        return new RecipeResponse.StepResponse(step.getId(), step.getPosition(), step.getText(),
                step.getDurationMinutes(), step.getIngredientPositions(),
                notes.forStep(step.getId()).stream().map(NoteResponse::of).toList());
    }

    private static List<String> categoryNames(Recipe recipe) {
        return recipe.getSortedCategories().stream().map(Category::getName).toList();
    }
}

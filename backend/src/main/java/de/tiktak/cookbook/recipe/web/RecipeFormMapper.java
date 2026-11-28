package de.tiktak.cookbook.recipe.web;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.springframework.validation.BindingResult;

import de.tiktak.cookbook.category.Category;
import de.tiktak.cookbook.common.web.DisplayFormatter;
import de.tiktak.cookbook.importing.QuantityParser;
import de.tiktak.cookbook.recipe.Ingredient;
import de.tiktak.cookbook.recipe.IngredientData;
import de.tiktak.cookbook.recipe.Nutrition;
import de.tiktak.cookbook.recipe.Recipe;
import de.tiktak.cookbook.recipe.RecipeCommand;
import de.tiktak.cookbook.recipe.RecipeContent;
import de.tiktak.cookbook.recipe.RecipeDetails;
import de.tiktak.cookbook.recipe.Step;
import de.tiktak.cookbook.recipe.StepData;

/** Converts between the editor form and domain objects. */
final class RecipeFormMapper {

    private static final String CATEGORY_SEPARATOR = ",";

    private RecipeFormMapper() {
    }

    static RecipeForm toForm(Recipe recipe, DisplayFormatter quantities) {
        RecipeForm form = new RecipeForm();
        form.setTitle(recipe.getTitle());
        form.setDescription(recipe.getDescription());
        form.setServings(recipe.getServings());
        Nutrition nutrition = recipe.getNutrition();
        form.setKcal(nutrition.kcal());
        form.setProteinGrams(nutrition.proteinGrams());
        form.setCarbsGrams(nutrition.carbsGrams());
        form.setFatGrams(nutrition.fatGrams());
        form.setCategories(recipe.getSortedCategories().stream().map(Category::getName)
                .collect(Collectors.joining(CATEGORY_SEPARATOR + " ")));
        form.setSourceType(recipe.getSourceType());
        form.setSourceRef(recipe.getSourceRef());
        form.setSourceUrl(recipe.getSourceUrl());
        form.setBaseRecipeId(recipe.getBaseRecipe().map(Recipe::getId).orElse(null));
        form.setIngredients(new ArrayList<>(recipe.getIngredients().stream()
                .map(ingredient -> ingredientRow(ingredient, quantities)).toList()));
        form.setSteps(new ArrayList<>(recipe.getSteps().stream().map(RecipeFormMapper::stepRow).toList()));
        return form;
    }

    /**
     * Builds the command, or records field errors in {@code errors} and returns
     * an empty result.
     */
    static Optional<RecipeCommand> toCommand(RecipeForm form, BindingResult errors) {
        form.removeEmptyRows();
        List<IngredientData> ingredients = IntStream.range(0, form.getIngredients().size())
                .mapToObj(index -> ingredient(form.getIngredients().get(index), index, errors))
                .toList();
        if (form.getTitle() == null || form.getTitle().isBlank()) {
            errors.rejectValue("title", "validation.required");
        }
        if (form.getSourceUrl() != null && !form.getSourceUrl().isBlank()
                && !RecipeDetails.isWebUrl(form.getSourceUrl().strip())) {
            errors.rejectValue("sourceUrl", "error.recipe.invalidSourceUrl");
        }
        if (errors.hasErrors()) {
            return Optional.empty();
        }
        List<StepData> steps = form.getSteps().stream()
                .map(step -> new StepData(step.getText(), step.getDurationMinutes(),
                        new TreeSet<>(step.getIngredientPositions())))
                .toList();
        RecipeDetails details = new RecipeDetails(form.getTitle(), form.getDescription(), form.getServings(),
                new Nutrition(form.getKcal(), form.getProteinGrams(), form.getCarbsGrams(), form.getFatGrams()),
                form.getSourceType(), form.getSourceRef(), form.getSourceUrl());
        return Optional.of(new RecipeCommand(details, new RecipeContent(ingredients, steps),
                categoryNames(form.getCategories()), form.getBaseRecipeId()));
    }

    private static IngredientData ingredient(RecipeForm.IngredientRow row, int index, BindingResult errors) {
        String field = "ingredients[" + index + "]";
        BigDecimal quantity = null;
        if (row.getQuantity() != null && !row.getQuantity().isBlank()) {
            quantity = QuantityParser.parse(row.getQuantity()).orElse(null);
            if (quantity == null) {
                errors.rejectValue(field + ".quantity", "validation.quantity");
            }
        }
        if (row.getName() == null || row.getName().isBlank()) {
            errors.rejectValue(field + ".name", "validation.required");
        }
        return new IngredientData(quantity, row.getUnit(), row.getName(), row.getNote());
    }

    private static List<String> categoryNames(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return Arrays.stream(text.split(CATEGORY_SEPARATOR)).map(String::strip).filter(s -> !s.isEmpty()).toList();
    }

    private static RecipeForm.IngredientRow ingredientRow(Ingredient ingredient, DisplayFormatter quantities) {
        return new RecipeForm.IngredientRow(quantities.formatForInput(ingredient.getQuantity()),
                ingredient.getUnit(), ingredient.getName(), ingredient.getNote());
    }

    private static RecipeForm.StepRow stepRow(Step step) {
        return new RecipeForm.StepRow(step.getText(), step.getDurationMinutes(),
                new ArrayList<>(step.getIngredientPositions()));
    }
}

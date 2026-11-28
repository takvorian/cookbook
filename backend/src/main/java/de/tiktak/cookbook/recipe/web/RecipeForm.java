package de.tiktak.cookbook.recipe.web;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import de.tiktak.cookbook.recipe.SourceType;

/**
 * Form backing object of the recipe editor. Steps refer to ingredients by their
 * row index; structural edits keep these references consistent.
 */
public class RecipeForm {

    private String title;
    private String description;
    private Integer servings;
    private Integer kcal;
    private BigDecimal proteinGrams;
    private BigDecimal carbsGrams;
    private BigDecimal fatGrams;
    private String categories;
    private SourceType sourceType = SourceType.MANUAL;
    private String sourceRef;
    private String sourceUrl;
    private Long baseRecipeId;
    private List<IngredientRow> ingredients = new ArrayList<>();
    private List<StepRow> steps = new ArrayList<>();

    public static RecipeForm empty() {
        RecipeForm form = new RecipeForm();
        form.addIngredient();
        form.addStep();
        return form;
    }

    public void addIngredient() {
        ingredients.add(new IngredientRow());
    }

    public void addStep() {
        steps.add(new StepRow());
    }

    public void removeIngredient(int index) {
        if (!isValidIndex(index, ingredients)) {
            return;
        }
        ingredients.remove(index);
        steps.forEach(step -> step.forgetIngredient(index));
    }

    public void moveIngredient(int index, int offset) {
        int target = index + offset;
        if (isValidIndex(index, ingredients) && isValidIndex(target, ingredients)) {
            Collections.swap(ingredients, index, target);
            steps.forEach(step -> step.swapIngredients(index, target));
        }
    }

    public void removeStep(int index) {
        if (isValidIndex(index, steps)) {
            steps.remove(index);
        }
    }

    public void moveStep(int index, int offset) {
        int target = index + offset;
        if (isValidIndex(index, steps) && isValidIndex(target, steps)) {
            Collections.swap(steps, index, target);
        }
    }

    /** Drops rows the user left completely empty, keeping step references consistent. */
    public void removeEmptyRows() {
        for (int index = ingredients.size() - 1; index >= 0; index--) {
            if (ingredients.get(index).isEmpty()) {
                removeIngredient(index);
            }
        }
        steps.removeIf(StepRow::isEmpty);
    }

    private static boolean isValidIndex(int index, List<?> list) {
        return index >= 0 && index < list.size();
    }

    public static class IngredientRow {

        private String quantity;
        private String unit;
        private String name;
        private String note;

        public IngredientRow() {
        }

        public IngredientRow(String quantity, String unit, String name, String note) {
            this.quantity = quantity;
            this.unit = unit;
            this.name = name;
            this.note = note;
        }

        boolean isEmpty() {
            return isBlank(quantity) && isBlank(unit) && isBlank(name) && isBlank(note);
        }

        public String getQuantity() {
            return quantity;
        }

        public void setQuantity(String quantity) {
            this.quantity = quantity;
        }

        public String getUnit() {
            return unit;
        }

        public void setUnit(String unit) {
            this.unit = unit;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getNote() {
            return note;
        }

        public void setNote(String note) {
            this.note = note;
        }
    }

    public static class StepRow {

        private String text;
        private Integer durationMinutes;
        private List<Integer> ingredientPositions = new ArrayList<>();

        public StepRow() {
        }

        public StepRow(String text, Integer durationMinutes, List<Integer> ingredientPositions) {
            this.text = text;
            this.durationMinutes = durationMinutes;
            this.ingredientPositions = new ArrayList<>(ingredientPositions);
        }

        boolean isEmpty() {
            return isBlank(text);
        }

        void forgetIngredient(int removedIndex) {
            List<Integer> remaining = new ArrayList<>();
            for (Integer position : ingredientPositions) {
                if (position == null || position == removedIndex) {
                    continue;
                }
                remaining.add(position > removedIndex ? position - 1 : position);
            }
            ingredientPositions = remaining;
        }

        void swapIngredients(int first, int second) {
            ingredientPositions = new ArrayList<>(ingredientPositions.stream()
                    .map(position -> position == first ? second : position == second ? first : position)
                    .toList());
        }

        public String getText() {
            return text;
        }

        public void setText(String text) {
            this.text = text;
        }

        public Integer getDurationMinutes() {
            return durationMinutes;
        }

        public void setDurationMinutes(Integer durationMinutes) {
            this.durationMinutes = durationMinutes;
        }

        public List<Integer> getIngredientPositions() {
            return ingredientPositions;
        }

        public void setIngredientPositions(List<Integer> ingredientPositions) {
            this.ingredientPositions = ingredientPositions == null ? new ArrayList<>() : ingredientPositions;
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getServings() {
        return servings;
    }

    public void setServings(Integer servings) {
        this.servings = servings;
    }

    public Integer getKcal() {
        return kcal;
    }

    public void setKcal(Integer kcal) {
        this.kcal = kcal;
    }

    public BigDecimal getProteinGrams() {
        return proteinGrams;
    }

    public void setProteinGrams(BigDecimal proteinGrams) {
        this.proteinGrams = proteinGrams;
    }

    public BigDecimal getCarbsGrams() {
        return carbsGrams;
    }

    public void setCarbsGrams(BigDecimal carbsGrams) {
        this.carbsGrams = carbsGrams;
    }

    public BigDecimal getFatGrams() {
        return fatGrams;
    }

    public void setFatGrams(BigDecimal fatGrams) {
        this.fatGrams = fatGrams;
    }

    public String getCategories() {
        return categories;
    }

    public void setCategories(String categories) {
        this.categories = categories;
    }

    public SourceType getSourceType() {
        return sourceType;
    }

    public void setSourceType(SourceType sourceType) {
        this.sourceType = sourceType;
    }

    public String getSourceRef() {
        return sourceRef;
    }

    public void setSourceRef(String sourceRef) {
        this.sourceRef = sourceRef;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public void setSourceUrl(String sourceUrl) {
        this.sourceUrl = sourceUrl;
    }

    public Long getBaseRecipeId() {
        return baseRecipeId;
    }

    public void setBaseRecipeId(Long baseRecipeId) {
        this.baseRecipeId = baseRecipeId;
    }

    public List<IngredientRow> getIngredients() {
        return ingredients;
    }

    public void setIngredients(List<IngredientRow> ingredients) {
        this.ingredients = ingredients;
    }

    public List<StepRow> getSteps() {
        return steps;
    }

    public void setSteps(List<StepRow> steps) {
        this.steps = steps;
    }
}

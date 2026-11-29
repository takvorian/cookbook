package de.tiktak.cookbook.recipe;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import de.tiktak.cookbook.category.Category;
import de.tiktak.cookbook.common.InvalidInputException;

/**
 * A recipe with ordered ingredients and steps.
 *
 * <p>Ingredients and steps are synchronised position by position, so existing
 * rows keep their identity when a recipe is updated. Notes attached to a step
 * therefore survive updates as long as the step still exists.
 */
@Entity
@Table(name = "recipe")
public class Recipe {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    private String description;

    private Integer servings;

    @Embedded
    private Nutrition nutrition;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RecipeKind kind;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "base_recipe_id")
    private Recipe baseRecipe;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SourceType sourceType;

    private String sourceRef;

    private String sourceUrl;

    @ManyToMany
    @JoinTable(name = "recipe_category",
            joinColumns = @JoinColumn(name = "recipe_id"),
            inverseJoinColumns = @JoinColumn(name = "category_id"))
    @OrderBy("name")
    private Set<Category> categories = new LinkedHashSet<>();

    @OneToMany(mappedBy = "recipe", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<Ingredient> ingredients = new ArrayList<>();

    @OneToMany(mappedBy = "recipe", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position")
    private List<Step> steps = new ArrayList<>();

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected Recipe() {
    }

    public Recipe(RecipeKind kind, RecipeDetails details, Instant now) {
        this.kind = kind;
        this.createdAt = now;
        assignDetails(details, now);
    }

    /** Must not be final: Hibernate proxies cannot intercept final methods, so the changes would be lost. */
    public void updateDetails(RecipeDetails details, Instant now) {
        assignDetails(details, now);
    }

    private void assignDetails(RecipeDetails details, Instant now) {
        this.title = details.title();
        this.description = details.description();
        this.servings = details.servings();
        this.nutrition = details.nutrition();
        this.sourceType = details.sourceType();
        this.sourceRef = details.sourceRef();
        this.sourceUrl = details.sourceUrl();
        this.updatedAt = now;
    }

    public void replaceContent(RecipeContent content, Instant now) {
        syncIngredients(content.ingredients());
        syncSteps(content.steps());
        this.updatedAt = now;
    }

    public void replaceCategories(Collection<Category> newCategories) {
        categories.clear();
        categories.addAll(newCategories);
    }

    public void deriveFrom(Recipe base) {
        if (base != null && (base == this || base.isDerivedFrom(this))) {
            throw new InvalidInputException("error.recipe.baseCycle", base.getId());
        }
        this.baseRecipe = base;
    }

    /**
     * Creates an independent copy with the same details, content and categories.
     * The copy starts without notes.
     */
    public Recipe copy(RecipeKind copyKind, Instant now) {
        Recipe copy = new Recipe(copyKind, details(), now);
        copy.replaceContent(content(), now);
        copy.replaceCategories(categories);
        return copy;
    }

    public RecipeDetails details() {
        return new RecipeDetails(title, description, servings, nutrition, sourceType, sourceRef, sourceUrl);
    }

    public RecipeContent content() {
        return new RecipeContent(
                ingredients.stream().map(Ingredient::toData).toList(),
                steps.stream().map(Step::toData).toList());
    }

    /** Ids of the persisted steps that a content with {@code stepCount} steps would remove. */
    public Set<Long> stepIdsBeyond(int stepCount) {
        return steps.stream()
                .filter(step -> step.getPosition() >= stepCount && step.getId() != null)
                .map(Step::getId)
                .collect(Collectors.toSet());
    }

    public Optional<Step> findStep(long stepId) {
        return steps.stream().filter(step -> step.getId() != null && step.getId() == stepId).findFirst();
    }

    /** Ingredients that the given step uses, in recipe order. */
    public List<Ingredient> ingredientsOf(Step step) {
        return step.getIngredientPositions().stream()
                .filter(position -> position < ingredients.size())
                .map(ingredients::get)
                .toList();
    }

    private boolean isDerivedFrom(Recipe other) {
        Recipe current = baseRecipe;
        while (current != null) {
            if (current == other) {
                return true;
            }
            current = current.baseRecipe;
        }
        return false;
    }

    private void syncIngredients(List<IngredientData> data) {
        for (int position = 0; position < data.size(); position++) {
            if (position < ingredients.size()) {
                ingredients.get(position).update(position, data.get(position));
            } else {
                ingredients.add(new Ingredient(this, position, data.get(position)));
            }
        }
        removeSurplus(ingredients, data.size());
    }

    private void syncSteps(List<StepData> data) {
        for (int position = 0; position < data.size(); position++) {
            if (position < steps.size()) {
                steps.get(position).update(position, data.get(position));
            } else {
                steps.add(new Step(this, position, data.get(position)));
            }
        }
        removeSurplus(steps, data.size());
    }

    private static void removeSurplus(List<?> elements, int targetSize) {
        if (elements.size() > targetSize) {
            elements.subList(targetSize, elements.size()).clear();
        }
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Integer getServings() {
        return servings;
    }

    public Nutrition getNutrition() {
        return nutrition == null ? Nutrition.UNKNOWN : nutrition;
    }

    public RecipeKind getKind() {
        return kind;
    }

    public Optional<Recipe> getBaseRecipe() {
        return Optional.ofNullable(baseRecipe);
    }

    public SourceType getSourceType() {
        return sourceType;
    }

    public String getSourceRef() {
        return sourceRef;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public Set<Category> getCategories() {
        return Set.copyOf(categories);
    }

    public List<Category> getSortedCategories() {
        return categories.stream()
                .sorted((left, right) -> left.getName().compareToIgnoreCase(right.getName()))
                .toList();
    }

    public List<Ingredient> getIngredients() {
        return List.copyOf(ingredients);
    }

    public List<Step> getSteps() {
        return List.copyOf(steps);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

package de.tiktak.cookbook.recipe;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import de.tiktak.cookbook.category.CategoryService;
import de.tiktak.cookbook.common.InvalidInputException;
import de.tiktak.cookbook.common.NotFoundException;

@Service
@Transactional
public class RecipeService {

    private final RecipeRepository recipes;
    private final CategoryService categories;
    private final MessageSource messages;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public RecipeService(RecipeRepository recipes, CategoryService categories, MessageSource messages, Clock clock,
                         ApplicationEventPublisher events) {
        this.events = events;
        this.recipes = recipes;
        this.categories = categories;
        this.messages = messages;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Recipe> search(RecipeKind kind, Long categoryId, String text) {
        String searchText = text == null || text.isBlank() ? null : text.strip();
        return recipes.search(kind, categoryId, searchText);
    }

    /** Names of all ingredient rows of all recipes; a name repeats once per recipe line that uses it. */
    @Transactional(readOnly = true)
    public List<String> allIngredientNames() {
        return recipes.findAllIngredientNames();
    }

    @Transactional(readOnly = true)
    public Recipe get(long id) {
        return recipes.findById(id).orElseThrow(() -> new NotFoundException("error.recipe.notFound", id));
    }

    public Recipe create(RecipeKind kind, RecipeCommand command) {
        Instant now = clock.instant();
        Recipe recipe = new Recipe(kind, command.details(), now);
        apply(recipe, command, now);
        return recipes.save(recipe);
    }

    public Recipe update(long id, RecipeCommand command) {
        Recipe recipe = get(id);
        Set<Long> removedSteps = recipe.stepIdsBeyond(command.content().steps().size());
        if (!removedSteps.isEmpty()) {
            events.publishEvent(new RecipeStepsRemoved(id, removedSteps));
        }
        Instant now = clock.instant();
        recipe.updateDetails(command.details(), now);
        apply(recipe, command, now);
        return recipe;
    }

    public void delete(long id) {
        Recipe recipe = get(id);
        events.publishEvent(new RecipeDeleted(id));
        recipes.delete(recipe);
    }

    /** Creates an editable copy of a recipe that remembers where it came from. */
    public Recipe deriveVariant(long baseId) {
        Recipe base = get(baseId);
        Instant now = clock.instant();
        Recipe variant = base.copy(RecipeKind.STANDARD, now);
        variant.updateDetails(withTitle(variant.details(), variantTitle(base)), now);
        variant.deriveFrom(base);
        return recipes.save(variant);
    }

    /** Copies a meal plan recipe into the regular collection. */
    public Recipe adoptIntoCollection(long mealPlanRecipeId) {
        Recipe source = get(mealPlanRecipeId);
        if (source.getKind() != RecipeKind.MEAL_PLAN) {
            throw new InvalidInputException("error.recipe.notAMealPlanRecipe", mealPlanRecipeId);
        }
        Recipe adopted = source.copy(RecipeKind.STANDARD, clock.instant());
        adopted.deriveFrom(source.getBaseRecipe().orElse(null));
        return recipes.save(adopted);
    }

    @Transactional(readOnly = true)
    public List<Recipe> variantsOf(Recipe base) {
        return recipes.findVariantsOf(base);
    }

    @Transactional(readOnly = true)
    public List<IngredientDifference> compareWithBase(Recipe variant) {
        return variant.getBaseRecipe()
                .map(base -> IngredientComparison.compare(base.content().ingredients(), variant.content().ingredients()))
                .orElse(List.of());
    }

    private void apply(Recipe recipe, RecipeCommand command, Instant now) {
        recipe.replaceContent(command.content(), now);
        recipe.replaceCategories(categories.resolve(command.categoryNames()));
        recipe.deriveFrom(resolveBase(command.baseRecipeId()));
    }

    private Recipe resolveBase(Long baseRecipeId) {
        if (baseRecipeId == null) {
            return null;
        }
        Recipe base = get(baseRecipeId);
        if (base.getKind() != RecipeKind.STANDARD) {
            throw new InvalidInputException("error.recipe.baseMustBeStandard", baseRecipeId);
        }
        return base;
    }

    private String variantTitle(Recipe base) {
        String title = messages.getMessage("recipe.variant.title", new Object[] {base.getTitle()},
                LocaleContextHolder.getLocale());
        return title.length() > RecipeDetails.MAX_TITLE_LENGTH ? base.getTitle() : title;
    }

    private static RecipeDetails withTitle(RecipeDetails details, String title) {
        return new RecipeDetails(title, details.description(), details.servings(), details.nutrition(),
                details.sourceType(), details.sourceRef(), details.sourceUrl());
    }
}

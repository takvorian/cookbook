package de.tiktak.cookbook.recipe.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.validation.BeanPropertyBindingResult;

import de.tiktak.cookbook.common.web.DisplayFormatter;
import de.tiktak.cookbook.recipe.IngredientData;
import de.tiktak.cookbook.recipe.Recipe;
import de.tiktak.cookbook.recipe.RecipeCommand;
import de.tiktak.cookbook.recipe.RecipeContent;
import de.tiktak.cookbook.recipe.RecipeDetails;
import de.tiktak.cookbook.recipe.RecipeKind;
import de.tiktak.cookbook.recipe.StepData;

class RecipeFormMapperTest {

    @BeforeEach
    void useGerman() {
        LocaleContextHolder.setLocale(Locale.GERMAN);
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    void roundTripsARecipe() {
        Recipe recipe = new Recipe(RecipeKind.STANDARD,
                new RecipeDetails("Dal", "Lecker", 2, null, null, null, null), Instant.EPOCH);
        recipe.replaceContent(new RecipeContent(
                List.of(new IngredientData(new BigDecimal("1.5"), "TL", "Kurkuma", null)),
                List.of(new StepData("Anrösten", 2, Set.of(0)))), Instant.EPOCH);

        RecipeForm form = RecipeFormMapper.toForm(recipe, new DisplayFormatter());
        RecipeCommand command = RecipeFormMapper.toCommand(form, errors(form)).orElseThrow();

        assertThat(form.getIngredients().get(0).getQuantity()).isEqualTo("1,5");
        assertThat(command.content()).isEqualTo(recipe.content());
        assertThat(command.details().title()).isEqualTo("Dal");
    }

    @Test
    void reportsInvalidQuantitiesAndMissingNames() {
        RecipeForm form = new RecipeForm();
        form.setTitle("Dal");
        form.getIngredients().add(new RecipeForm.IngredientRow("viel", null, "Salz", null));
        form.getIngredients().add(new RecipeForm.IngredientRow("2", "EL", "", null));
        BeanPropertyBindingResult errors = errors(form);

        assertThat(RecipeFormMapper.toCommand(form, errors)).isEmpty();
        assertThat(errors.getFieldError("ingredients[0].quantity")).isNotNull();
        assertThat(errors.getFieldError("ingredients[1].name")).isNotNull();
    }

    @Test
    void requiresATitleAndSplitsCategories() {
        RecipeForm form = RecipeForm.empty();
        BeanPropertyBindingResult errors = errors(form);
        assertThat(RecipeFormMapper.toCommand(form, errors)).isEmpty();
        assertThat(errors.getFieldError("title")).isNotNull();

        form.setTitle("Dal");
        form.setCategories(" Indisch, ,Schnellkochtopf ");
        RecipeCommand command = RecipeFormMapper.toCommand(form, errors(form)).orElseThrow();
        assertThat(command.categoryNames()).containsExactly("Indisch", "Schnellkochtopf");
    }

    private static BeanPropertyBindingResult errors(RecipeForm form) {
        return new BeanPropertyBindingResult(form, "form");
    }
}

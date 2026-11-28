package de.tiktak.cookbook.recipe.web;

import java.util.Optional;
import java.util.function.Function;

import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import de.tiktak.cookbook.category.CategoryService;
import de.tiktak.cookbook.common.CookbookException;
import de.tiktak.cookbook.common.web.DisplayFormatter;
import de.tiktak.cookbook.note.NoteService;
import de.tiktak.cookbook.recipe.Recipe;
import de.tiktak.cookbook.recipe.RecipeCommand;
import de.tiktak.cookbook.recipe.RecipeKind;
import de.tiktak.cookbook.recipe.RecipeScale;
import de.tiktak.cookbook.recipe.RecipeService;
import de.tiktak.cookbook.recipe.SourceType;

/**
 * Recipe pages. The editor sends structural edits (add, remove, move rows) as a
 * {@code command} parameter to the same endpoint as saving; htmx then swaps only
 * the editor part of the returned page.
 *
 * <p>Writing handlers are deliberately not transactional themselves: a rejected
 * save must not leave a rollback-only transaction behind while the editor is
 * shown again with the error.
 */
@Controller
@RequestMapping("/recipes")
public class RecipeWebController {

    private static final String FORM = "form";
    private static final String EDITOR_VIEW = "recipes/editor";

    private final RecipeService recipes;
    private final CategoryService categories;
    private final NoteService notes;
    private final DisplayFormatter format;

    public RecipeWebController(RecipeService recipes, CategoryService categories, NoteService notes,
                               DisplayFormatter format) {
        this.recipes = recipes;
        this.categories = categories;
        this.notes = notes;
        this.format = format;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public String list(@RequestParam(required = false) String q, @RequestParam(required = false) Long category,
                       Model model) {
        model.addAttribute("recipes", recipes.search(RecipeKind.STANDARD, category, q));
        model.addAttribute("categories", categories.findAll());
        model.addAttribute("q", q);
        model.addAttribute("selectedCategory", category);
        return "recipes/list";
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public String detail(@PathVariable long id, @RequestParam(required = false) Integer servings, Model model) {
        Recipe recipe = recipes.get(id);
        model.addAttribute("recipe", recipe);
        model.addAttribute("scale", RecipeScale.of(recipe.getServings(), clampServings(servings)));
        model.addAttribute("notes", notes.forRecipe(id));
        model.addAttribute("variants", recipes.variantsOf(recipe));
        model.addAttribute("differences", recipes.compareWithBase(recipe));
        return "recipes/detail";
    }

    @GetMapping("/new")
    public String newRecipe(Model model) {
        return editor(model, RecipeForm.empty(), null);
    }

    @GetMapping("/{id}/edit")
    @Transactional(readOnly = true)
    public String edit(@PathVariable long id, Model model) {
        Recipe recipe = recipes.get(id);
        return editor(model, RecipeFormMapper.toForm(recipe, format), recipe);
    }

    @PostMapping
    public String create(@ModelAttribute(FORM) RecipeForm form, BindingResult errors,
                         @RequestParam(required = false) String command, Model model) {
        if (EditorCommand.apply(command, form)) {
            return editor(model, form, null);
        }
        return save(model, form, errors, null, recipeCommand -> recipes.create(RecipeKind.STANDARD, recipeCommand));
    }

    @PostMapping("/{id}")
    public String update(@PathVariable long id, @ModelAttribute(FORM) RecipeForm form, BindingResult errors,
                         @RequestParam(required = false) String command, Model model) {
        Recipe recipe = recipes.get(id);
        if (EditorCommand.apply(command, form)) {
            return editor(model, form, recipe);
        }
        return save(model, form, errors, recipe, recipeCommand -> recipes.update(id, recipeCommand));
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable long id) {
        recipes.delete(id);
        return "redirect:/recipes";
    }

    @PostMapping("/{id}/variants")
    public String deriveVariant(@PathVariable long id) {
        return "redirect:/recipes/" + recipes.deriveVariant(id).getId() + "/edit";
    }

    @PostMapping("/{id}/adopt")
    public String adoptIntoCollection(@PathVariable long id) {
        return "redirect:/recipes/" + recipes.adoptIntoCollection(id).getId();
    }

    @PostMapping("/{recipeId}/notes/{noteId}/delete")
    public String deleteNote(@PathVariable long recipeId, @PathVariable long noteId) {
        notes.delete(noteId);
        return "redirect:/recipes/" + recipeId;
    }

    private String save(Model model, RecipeForm form, BindingResult errors, Recipe existing,
                        Function<RecipeCommand, Recipe> action) {
        try {
            Optional<RecipeCommand> recipeCommand = RecipeFormMapper.toCommand(form, errors);
            if (recipeCommand.isEmpty()) {
                return editor(model, form, existing);
            }
            return "redirect:/recipes/" + action.apply(recipeCommand.get()).getId();
        } catch (CookbookException rejected) {
            model.addAttribute("errorKey", rejected.messageKey());
            model.addAttribute("errorArguments", rejected.messageArguments());
            return editor(model, form, existing);
        }
    }

    private String editor(Model model, RecipeForm form, Recipe existing) {
        model.addAttribute(FORM, form);
        model.addAttribute("recipe", existing);
        model.addAttribute("sourceTypes", SourceType.values());
        model.addAttribute("baseCandidates", recipes.search(RecipeKind.STANDARD, null, null).stream()
                .filter(candidate -> existing == null || !candidate.getId().equals(existing.getId()))
                .toList());
        return EDITOR_VIEW;
    }

    private static Integer clampServings(Integer servings) {
        return servings == null ? null : Math.clamp(servings, 1, RecipeScale.MAX_SERVINGS);
    }
}

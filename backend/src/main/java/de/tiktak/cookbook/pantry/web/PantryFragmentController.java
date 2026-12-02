package de.tiktak.cookbook.pantry.web;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import de.tiktak.cookbook.common.CookbookException;
import de.tiktak.cookbook.pantry.PantryService;
import de.tiktak.cookbook.pantry.RecentlyCookedException;

/**
 * Pantry parts of the recipe and meal plan pages, loaded and posted with htmx.
 * Errors are shown inside the part (with status 200, as htmx swaps only successful
 * responses), so a missing Grocy never breaks the page around it.
 */
@Controller
public class PantryFragmentController {

    private static final String FRAGMENTS = "pantry/fragments";

    private final PantryService pantry;

    public PantryFragmentController(PantryService pantry) {
        this.pantry = pantry;
    }

    @GetMapping("/recipes/{id}/pantry")
    public String recipePanel(@PathVariable long id, @RequestParam(required = false) Integer servings, Model model) {
        model.addAttribute("recipeId", id);
        model.addAttribute("servings", servings);
        model.addAttribute("stock", pantry.availability(id, servings));
        return FRAGMENTS + " :: panel";
    }

    @PostMapping("/recipes/{id}/cooked")
    public String cooked(@PathVariable long id, @RequestParam(required = false) Integer servings,
                         @RequestParam(defaultValue = "false") boolean force, Model model) {
        model.addAttribute("recipeId", id);
        model.addAttribute("servings", servings);
        try {
            model.addAttribute("result", pantry.cook(id, servings, force));
            return FRAGMENTS + " :: cookResult";
        } catch (RecentlyCookedException recentlyCooked) {
            model.addAttribute("messageKey", recentlyCooked.messageKey());
            model.addAttribute("messageArguments", recentlyCooked.messageArguments());
            return FRAGMENTS + " :: confirmCook";
        }
    }

    @PostMapping("/pantry/cooking/{logId}/undo")
    public String undo(@PathVariable long logId) {
        pantry.undo(logId);
        return FRAGMENTS + " :: undone";
    }

    @PostMapping("/meal-plans/{weekStart}/shopping-list")
    public String shoppingList(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
                               Model model) {
        model.addAttribute("result", pantry.fillShoppingList(weekStart));
        return FRAGMENTS + " :: shoppingResult";
    }

    @ExceptionHandler(CookbookException.class)
    String failed(CookbookException exception, Model model) {
        model.addAttribute("messageKey", exception.messageKey());
        model.addAttribute("messageArguments", exception.messageArguments());
        return FRAGMENTS + " :: failed";
    }
}

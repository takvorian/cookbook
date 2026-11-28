package de.tiktak.cookbook.importing.web;

import java.util.function.Supplier;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import de.tiktak.cookbook.common.CookbookException;
import de.tiktak.cookbook.importing.ImportService;
import de.tiktak.cookbook.recipe.Recipe;

/** Import page; every import ends in the editor so the draft can be checked. */
@Controller
@RequestMapping("/import")
public class ImportWebController {

    private static final String VIEW = "import/index";

    private final ImportService imports;

    public ImportWebController(ImportService imports) {
        this.imports = imports;
    }

    @GetMapping
    public String page() {
        return VIEW;
    }

    @PostMapping("/url")
    public String importUrl(@RequestParam String url, Model model) {
        model.addAttribute("url", url);
        return importing(model, () -> imports.importFromUrl(url));
    }

    @PostMapping("/text")
    public String importText(@RequestParam String title, @RequestParam(required = false) String ingredients,
                             @RequestParam(required = false) String instructions, Model model) {
        model.addAttribute("title", title);
        model.addAttribute("ingredients", ingredients);
        model.addAttribute("instructions", instructions);
        return importing(model, () -> imports.importFromText(title, ingredients, instructions));
    }

    private static String importing(Model model, Supplier<Recipe> action) {
        try {
            return "redirect:/recipes/" + action.get().getId() + "/edit";
        } catch (CookbookException failed) {
            model.addAttribute("errorKey", failed.messageKey());
            model.addAttribute("errorArguments", failed.messageArguments());
            return VIEW;
        }
    }
}

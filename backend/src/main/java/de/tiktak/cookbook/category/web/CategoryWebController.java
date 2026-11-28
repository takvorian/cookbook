package de.tiktak.cookbook.category.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import de.tiktak.cookbook.category.CategoryService;
import de.tiktak.cookbook.common.CookbookException;

@Controller
@RequestMapping("/categories")
public class CategoryWebController {

    private final CategoryService categories;

    public CategoryWebController(CategoryService categories) {
        this.categories = categories;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("categories", categories.findAll());
        return "categories/list";
    }

    @PostMapping
    public String create(@RequestParam String name, RedirectAttributes redirect) {
        try {
            categories.create(name);
        } catch (CookbookException rejected) {
            redirect.addFlashAttribute("errorKey", rejected.messageKey());
            redirect.addFlashAttribute("errorArguments", rejected.messageArguments());
        }
        return "redirect:/categories";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable long id) {
        categories.delete(id);
        return "redirect:/categories";
    }
}

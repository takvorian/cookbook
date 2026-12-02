package de.tiktak.cookbook.pantry.web;

import java.util.List;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

import de.tiktak.cookbook.common.InvalidInputException;
import de.tiktak.cookbook.pantry.IngredientMappingView;
import de.tiktak.cookbook.pantry.IngredientMappingView.State;
import de.tiktak.cookbook.pantry.PantryService;

/** Page to link ingredient names with Grocy products or mark them as not kept in stock. */
@Controller
@RequestMapping("/pantry")
public class PantryWebController {

    /** Choice that removes an explicit link, so a product with the same name applies again. */
    static final String AUTOMATIC = "auto";
    /** Choice for ingredients that are not kept in stock. */
    static final String UNTRACKED = "untracked";

    private final PantryService pantry;

    public PantryWebController(PantryService pantry) {
        this.pantry = pantry;
    }

    /** Shows the names that need a decision, or with {@code all} every name. */
    @GetMapping
    public String mappings(@RequestParam(defaultValue = "false") boolean all, Model model) {
        List<IngredientMappingView> mappings = pantry.mappings();
        List<IngredientMappingView> open = mappings.stream().filter(mapping -> mapping.state() == State.OPEN).toList();
        model.addAttribute("mappings", all ? mappings : open);
        model.addAttribute("openCount", open.size());
        model.addAttribute("products", pantry.products());
        model.addAttribute("all", all);
        return "pantry/mappings";
    }

    @PostMapping("/mappings")
    public String link(@RequestParam String name, @RequestParam String choice,
                       @RequestParam(defaultValue = "false") boolean all) {
        switch (choice) {
            case AUTOMATIC -> pantry.link(name, null, true);
            case UNTRACKED -> pantry.link(name, null, false);
            default -> pantry.link(name, productId(choice), true);
        }
        return "redirect:" + UriComponentsBuilder.fromPath("/pantry").queryParam("all", all).toUriString();
    }

    private static long productId(String choice) {
        try {
            return Long.parseLong(choice);
        } catch (NumberFormatException notANumber) {
            throw new InvalidInputException("error.pantry.invalidChoice");
        }
    }
}

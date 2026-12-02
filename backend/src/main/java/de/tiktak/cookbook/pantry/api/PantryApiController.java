package de.tiktak.cookbook.pantry.api;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import de.tiktak.cookbook.pantry.CookingResult;
import de.tiktak.cookbook.pantry.IngredientMappingView;
import de.tiktak.cookbook.pantry.IngredientStock;
import de.tiktak.cookbook.pantry.PantryService;
import de.tiktak.cookbook.pantry.ShoppingListResult;
import de.tiktak.cookbook.recipe.RecipeScale;

/** Pantry stock kept in Grocy. Every endpoint except the status answers 404 while Grocy is not configured. */
@RestController
@RequestMapping("/api/v1")
public class PantryApiController {

    private final PantryService pantry;

    public PantryApiController(PantryService pantry) {
        this.pantry = pantry;
    }

    @GetMapping("/pantry")
    public PantryStatus status() {
        return new PantryStatus(pantry.enabled());
    }

    @GetMapping("/recipes/{id}/availability")
    public List<IngredientStock> availability(@PathVariable long id, @RequestParam(required = false) Integer servings) {
        return pantry.availability(id, servings);
    }

    /** Books a recipe as cooked; 409 if it was booked within the last two hours and {@code force} is not set. */
    @PostMapping("/recipes/{id}/cooked")
    public CookingResult cooked(@PathVariable long id, @Valid @RequestBody CookedRequest request) {
        return pantry.cook(id, request.servings(), Boolean.TRUE.equals(request.force()));
    }

    @PostMapping("/cooking-log/{id}/undo")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void undo(@PathVariable long id) {
        pantry.undo(id);
    }

    @PostMapping("/meal-plans/{weekStart}/shopping-list")
    public ShoppingListResult shoppingList(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        return pantry.fillShoppingList(weekStart);
    }

    @GetMapping("/pantry/products")
    public List<ProductResponse> products() {
        return pantry.products().stream().map(product -> new ProductResponse(product.id(), product.name())).toList();
    }

    @GetMapping("/pantry/mappings")
    public List<IngredientMappingView> mappings() {
        return pantry.mappings();
    }

    /** Links an ingredient name: with {@code productId}, as untracked ({@code tracked=false}), or back to automatic. */
    @PutMapping("/pantry/mappings")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void link(@Valid @RequestBody MappingRequest request) {
        pantry.link(request.ingredientName(), request.productId(), request.tracked() == null || request.tracked());
    }

    public record PantryStatus(boolean enabled) {
    }

    public record ProductResponse(long id, String name) {
    }

    /**
     * @param servings servings to book, {@code null} for the recipe's own
     * @param force    book even if the recipe was booked a short while ago
     */
    public record CookedRequest(@Min(1) @Max(RecipeScale.MAX_SERVINGS) Integer servings, Boolean force) {
    }

    public record MappingRequest(@NotBlank @Size(max = 200) String ingredientName, Long productId, Boolean tracked) {
    }
}

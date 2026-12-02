package de.tiktak.cookbook.pantry;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Links an ingredient name to a Grocy product, or marks it as not kept in stock
 * (salt, spices, oil), across all recipes.
 */
@Entity
@Table(name = "pantry_mapping")
public class PantryMapping {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String ingredientName;

    @Column(name = "grocy_product_id")
    private Long productId;

    @Column(nullable = false)
    private boolean tracked;

    protected PantryMapping() {
    }

    PantryMapping(String ingredientName) {
        this.ingredientName = ingredientName;
    }

    void linkTo(Long newProductId, boolean isTracked) {
        this.productId = isTracked ? newProductId : null;
        this.tracked = isTracked;
    }

    public String getIngredientName() {
        return ingredientName;
    }

    public Long getProductId() {
        return productId;
    }

    public boolean isTracked() {
        return tracked;
    }
}

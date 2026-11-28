package de.tiktak.cookbook.recipe;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Nutritional values per serving. Every value is optional. */
@Embeddable
public record Nutrition(
        Integer kcal,
        @Column(name = "protein_grams") BigDecimal proteinGrams,
        @Column(name = "carbs_grams") BigDecimal carbsGrams,
        @Column(name = "fat_grams") BigDecimal fatGrams) {

    public static final Nutrition UNKNOWN = new Nutrition(null, null, null, null);

    public boolean isUnknown() {
        return kcal == null && proteinGrams == null && carbsGrams == null && fatGrams == null;
    }
}

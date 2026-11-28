package de.tiktak.cookbook.recipe;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "ingredient")
public class Ingredient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipe_id")
    private Recipe recipe;

    @Column(nullable = false)
    private int position;

    private BigDecimal quantity;

    private String unit;

    @Column(nullable = false)
    private String name;

    private String note;

    protected Ingredient() {
    }

    Ingredient(Recipe recipe, int position, IngredientData data) {
        this.recipe = recipe;
        update(position, data);
    }

    final void update(int newPosition, IngredientData data) {
        this.position = newPosition;
        this.quantity = data.quantity();
        this.unit = data.unit();
        this.name = data.name();
        this.note = data.note();
    }

    public IngredientData toData() {
        return new IngredientData(quantity, unit, name, note);
    }

    public Long getId() {
        return id;
    }

    public int getPosition() {
        return position;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public String getUnit() {
        return unit;
    }

    public String getName() {
        return name;
    }

    public String getNote() {
        return note;
    }
}

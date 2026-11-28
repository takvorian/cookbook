package de.tiktak.cookbook.recipe;

import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "step")
public class Step {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipe_id")
    private Recipe recipe;

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private String text;

    private Integer durationMinutes;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "step_ingredient", joinColumns = @JoinColumn(name = "step_id"))
    @Column(name = "ingredient_position")
    private Set<Integer> ingredientPositions = new TreeSet<>();

    protected Step() {
    }

    Step(Recipe recipe, int position, StepData data) {
        this.recipe = recipe;
        update(position, data);
    }

    final void update(int newPosition, StepData data) {
        this.position = newPosition;
        this.text = data.text();
        this.durationMinutes = data.durationMinutes();
        if (!ingredientPositions.equals(data.ingredientPositions())) {
            ingredientPositions.clear();
            ingredientPositions.addAll(data.ingredientPositions());
        }
    }

    public StepData toData() {
        return new StepData(text, durationMinutes, ingredientPositions);
    }

    public Long getId() {
        return id;
    }

    public Recipe getRecipe() {
        return recipe;
    }

    public int getPosition() {
        return position;
    }

    /** One-based number for display. */
    public int getNumber() {
        return position + 1;
    }

    public String getText() {
        return text;
    }

    public Integer getDurationMinutes() {
        return durationMinutes;
    }

    public Set<Integer> getIngredientPositions() {
        return Collections.unmodifiableSortedSet(new TreeSet<>(ingredientPositions));
    }
}

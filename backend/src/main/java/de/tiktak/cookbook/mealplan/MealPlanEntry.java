package de.tiktak.cookbook.mealplan;

import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import de.tiktak.cookbook.recipe.Recipe;

/**
 * One meal of a plan. A leftover entry points to the recipe of the meal it was
 * cooked for, so both show the same recipe.
 */
@Entity
@Table(name = "meal_plan_entry")
public class MealPlanEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "meal_plan_id")
    private MealPlan mealPlan;

    @Column(name = "entry_date", nullable = false)
    private LocalDate date;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private MealSlot slot;

    private Integer servings;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipe_id")
    private Recipe recipe;

    @Column(nullable = false)
    private boolean leftover;

    protected MealPlanEntry() {
    }

    MealPlanEntry(MealPlan mealPlan, LocalDate date, MealSlot slot) {
        this.mealPlan = mealPlan;
        this.date = date;
        this.slot = slot;
    }

    void assign(Recipe newRecipe, Integer newServings, boolean isLeftover) {
        this.recipe = newRecipe;
        this.servings = newServings;
        this.leftover = isLeftover;
    }

    public MealSlotKey key() {
        return new MealSlotKey(date, slot);
    }

    public Long getId() {
        return id;
    }

    public LocalDate getDate() {
        return date;
    }

    public MealSlot getSlot() {
        return slot;
    }

    public Integer getServings() {
        return servings;
    }

    public Recipe getRecipe() {
        return recipe;
    }

    public boolean isLeftover() {
        return leftover;
    }
}

package de.tiktak.cookbook.pantry;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A recipe booked as cooked, with the Grocy transactions needed to undo it. */
@Entity
@Table(name = "cooking_log")
public class CookingLog {

    private static final String SEPARATOR = ",";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private long recipeId;

    private Integer servings;

    @Column(nullable = false)
    private Instant cookedAt;

    @Column(nullable = false)
    private String transactionIds;

    @Column(nullable = false)
    private boolean undone;

    protected CookingLog() {
    }

    CookingLog(long recipeId, Integer servings, Instant cookedAt, List<String> transactionIds) {
        this.recipeId = recipeId;
        this.servings = servings;
        this.cookedAt = cookedAt;
        this.transactionIds = String.join(SEPARATOR, transactionIds);
    }

    List<String> transactionIds() {
        return transactionIds.isEmpty() ? List.of() : Arrays.asList(transactionIds.split(SEPARATOR));
    }

    void markUndone() {
        this.undone = true;
    }

    public Long getId() {
        return id;
    }

    public long getRecipeId() {
        return recipeId;
    }

    public Integer getServings() {
        return servings;
    }

    public Instant getCookedAt() {
        return cookedAt;
    }

    public boolean isUndone() {
        return undone;
    }
}

package de.tiktak.cookbook.note;

import java.time.Instant;
import java.util.Optional;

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
import de.tiktak.cookbook.recipe.Step;

/**
 * A remark made while cooking a step. The step text is kept as a snapshot, so a
 * note stays understandable when its step is later removed from the recipe
 * (the database then clears {@code step_id}).
 */
@Entity
@Table(name = "step_note")
public class StepNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recipe_id")
    private Recipe recipe;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "step_id")
    private Step step;

    @Column(nullable = false)
    private String stepTextSnapshot;

    @Column(nullable = false)
    private String text;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private InputMethod inputMethod;

    @Column(nullable = false)
    private Instant createdAt;

    protected StepNote() {
    }

    public StepNote(Step step, String text, InputMethod inputMethod, Instant createdAt) {
        this.recipe = step.getRecipe();
        this.step = step;
        this.stepTextSnapshot = step.getText();
        this.text = text;
        this.inputMethod = inputMethod;
        this.createdAt = createdAt;
    }

    /** Called when the step is removed; the snapshot keeps the note understandable. */
    public void detachFromStep() {
        this.step = null;
    }

    public Long getId() {
        return id;
    }

    public Recipe getRecipe() {
        return recipe;
    }

    public Optional<Step> getStep() {
        return Optional.ofNullable(step);
    }

    public String getStepTextSnapshot() {
        return stepTextSnapshot;
    }

    public String getText() {
        return text;
    }

    public InputMethod getInputMethod() {
        return inputMethod;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

package de.tiktak.cookbook.recipe.web;

import java.util.Optional;
import java.util.function.BiConsumer;

/**
 * Structural edits of the recipe editor, sent as {@code command=<name>[:<index>]}
 * by the editor buttons.
 */
enum EditorCommand {

    ADD_INGREDIENT("addIngredient", (form, index) -> form.addIngredient()),
    REMOVE_INGREDIENT("removeIngredient", RecipeForm::removeIngredient),
    MOVE_INGREDIENT_UP("moveIngredientUp", (form, index) -> form.moveIngredient(index, -1)),
    MOVE_INGREDIENT_DOWN("moveIngredientDown", (form, index) -> form.moveIngredient(index, 1)),
    ADD_STEP("addStep", (form, index) -> form.addStep()),
    REMOVE_STEP("removeStep", RecipeForm::removeStep),
    MOVE_STEP_UP("moveStepUp", (form, index) -> form.moveStep(index, -1)),
    MOVE_STEP_DOWN("moveStepDown", (form, index) -> form.moveStep(index, 1));

    private static final String SEPARATOR = ":";
    private static final int NO_INDEX = -1;

    private final String name;
    private final BiConsumer<RecipeForm, Integer> action;

    EditorCommand(String name, BiConsumer<RecipeForm, Integer> action) {
        this.name = name;
        this.action = action;
    }

    /** Applies a command such as {@code removeStep:2}; unknown commands are ignored. */
    static boolean apply(String command, RecipeForm form) {
        if (command == null || command.isBlank()) {
            return false;
        }
        String[] parts = command.split(SEPARATOR, 2);
        Optional<EditorCommand> match = find(parts[0]);
        match.ifPresent(found -> found.action.accept(form, parseIndex(parts)));
        return match.isPresent();
    }

    private static Optional<EditorCommand> find(String name) {
        for (EditorCommand command : values()) {
            if (command.name.equals(name)) {
                return Optional.of(command);
            }
        }
        return Optional.empty();
    }

    private static int parseIndex(String[] parts) {
        if (parts.length < 2) {
            return NO_INDEX;
        }
        try {
            return Integer.parseInt(parts[1]);
        } catch (NumberFormatException invalid) {
            return NO_INDEX;
        }
    }
}

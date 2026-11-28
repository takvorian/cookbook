package de.tiktak.cookbook.mealplan.api;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import de.tiktak.cookbook.common.InvalidInputException;
import de.tiktak.cookbook.mealplan.MealPlanCommand;
import de.tiktak.cookbook.mealplan.MealPlanService;
import de.tiktak.cookbook.mealplan.MealSlotKey;
import de.tiktak.cookbook.recipe.api.RecipeApiMapper;

@RestController
@RequestMapping("/api/v1/meal-plans")
@Transactional
public class MealPlanApiController {

    private final MealPlanService plans;

    public MealPlanApiController(MealPlanService plans) {
        this.plans = plans;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<MealPlanResponse> list() {
        return plans.findAll().stream().map(MealPlanResponse::of).toList();
    }

    @GetMapping("/current")
    @Transactional(readOnly = true)
    public ResponseEntity<MealPlanResponse> current() {
        return ResponseEntity.of(plans.current().map(MealPlanResponse::of));
    }

    @GetMapping("/{weekStart}")
    @Transactional(readOnly = true)
    public MealPlanResponse get(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        return MealPlanResponse.of(plans.get(weekStart));
    }

    /** Creates or replaces the plan of a week. Calling it again with the same data changes nothing. */
    @PutMapping("/{weekStart}")
    public MealPlanResponse save(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
                                 @Valid @RequestBody MealPlanRequest request) {
        return MealPlanResponse.of(plans.save(toCommand(weekStart, request)));
    }

    @DeleteMapping("/{weekStart}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        plans.delete(weekStart);
    }

    private static MealPlanCommand toCommand(LocalDate weekStart, MealPlanRequest request) {
        if (request.weekStart() != null && !request.weekStart().equals(weekStart)) {
            throw new InvalidInputException("error.mealPlan.weekStartMismatch", request.weekStart(), weekStart);
        }
        List<MealPlanCommand.Entry> entries = request.entries().stream()
                .map(entry -> new MealPlanCommand.Entry(
                        new MealSlotKey(entry.date(), entry.slot()),
                        entry.servings(),
                        entry.recipe() == null ? null : RecipeApiMapper.toCommand(entry.recipe()),
                        entry.leftoverOf() == null ? null
                                : new MealSlotKey(entry.leftoverOf().date(), entry.leftoverOf().slot())))
                .toList();
        return new MealPlanCommand(weekStart, request.weekEnd(), request.version(), entries);
    }
}

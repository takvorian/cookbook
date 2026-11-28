package de.tiktak.cookbook.mealplan.web;

import java.time.LocalDate;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import de.tiktak.cookbook.mealplan.MealPlanService;

@Controller
@RequestMapping("/meal-plans")
@Transactional(readOnly = true)
public class MealPlanWebController {

    private final MealPlanService plans;

    public MealPlanWebController(MealPlanService plans) {
        this.plans = plans;
    }

    @GetMapping
    public String list(Model model) {
        model.addAttribute("plans", plans.findAll());
        model.addAttribute("current", plans.current().orElse(null));
        return "mealplans/list";
    }

    @GetMapping("/{weekStart}")
    public String detail(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
                         Model model) {
        model.addAttribute("plan", plans.get(weekStart));
        return "mealplans/detail";
    }

    @PostMapping("/{weekStart}/delete")
    @Transactional
    public String delete(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        plans.delete(weekStart);
        return "redirect:/meal-plans";
    }
}

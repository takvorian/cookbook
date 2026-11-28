package de.tiktak.cookbook.mealplan;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MealPlanRepository extends JpaRepository<MealPlan, Long> {

    Optional<MealPlan> findByWeekStart(LocalDate weekStart);

    List<MealPlan> findAllByOrderByWeekStartDesc();

    @Query("select p from MealPlan p where p.weekStart <= :day and p.weekEnd >= :day")
    Optional<MealPlan> findContaining(@Param("day") LocalDate day);
}

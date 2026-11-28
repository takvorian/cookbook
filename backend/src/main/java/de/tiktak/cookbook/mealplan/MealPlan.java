package de.tiktak.cookbook.mealplan;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import de.tiktak.cookbook.common.InvalidInputException;

@Entity
@Table(name = "meal_plan")
public class MealPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate weekStart;

    @Column(nullable = false)
    private LocalDate weekEnd;

    private String version;

    @Column(nullable = false)
    private Instant updatedAt;

    @OneToMany(mappedBy = "mealPlan", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<MealPlanEntry> entries = new ArrayList<>();

    protected MealPlan() {
    }

    public MealPlan(LocalDate weekStart) {
        this.weekStart = weekStart;
    }

    void updatePeriod(LocalDate newWeekEnd, String newVersion, Instant now) {
        if (newWeekEnd.isBefore(weekStart)) {
            throw new InvalidInputException("error.mealPlan.endBeforeStart");
        }
        this.weekEnd = newWeekEnd;
        this.version = newVersion;
        this.updatedAt = now;
    }

    Optional<MealPlanEntry> findEntry(MealSlotKey key) {
        return entries.stream().filter(entry -> entry.key().equals(key)).findFirst();
    }

    MealPlanEntry entryFor(MealSlotKey key) {
        if (key.date().isBefore(weekStart) || key.date().isAfter(weekEnd)) {
            throw new InvalidInputException("error.mealPlan.dateOutsideWeek", key.date());
        }
        return findEntry(key).orElseGet(() -> {
            MealPlanEntry entry = new MealPlanEntry(this, key.date(), key.slot());
            entries.add(entry);
            return entry;
        });
    }

    void removeEntriesNotIn(Set<MealSlotKey> keys) {
        entries.removeIf(entry -> !keys.contains(entry.key()));
    }

    public Map<LocalDate, List<MealPlanEntry>> entriesByDay() {
        return getEntries().stream().collect(Collectors.groupingBy(MealPlanEntry::getDate,
                TreeMap::new, Collectors.toList()));
    }

    public Map<MealSlotKey, MealPlanEntry> entriesByKey() {
        return entries.stream().collect(Collectors.toMap(MealPlanEntry::key, Function.identity()));
    }

    public Long getId() {
        return id;
    }

    public LocalDate getWeekStart() {
        return weekStart;
    }

    public LocalDate getWeekEnd() {
        return weekEnd;
    }

    public String getVersion() {
        return version;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /** Entries ordered by date and slot. */
    public List<MealPlanEntry> getEntries() {
        return entries.stream().sorted(Comparator.comparing(MealPlanEntry::key)).toList();
    }
}

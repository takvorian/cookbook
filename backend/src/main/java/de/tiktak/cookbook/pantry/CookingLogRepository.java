package de.tiktak.cookbook.pantry;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CookingLogRepository extends JpaRepository<CookingLog, Long> {

    Optional<CookingLog> findFirstByRecipeIdAndUndoneFalseOrderByCookedAtDesc(long recipeId);
}

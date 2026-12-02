package de.tiktak.cookbook.pantry;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PantryMappingRepository extends JpaRepository<PantryMapping, Long> {

    Optional<PantryMapping> findByIngredientName(String ingredientName);
}

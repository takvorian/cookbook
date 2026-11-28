package de.tiktak.cookbook.note;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StepNoteRepository extends JpaRepository<StepNote, Long> {

    @Query("select n from StepNote n left join fetch n.step where n.recipe.id = :recipeId order by n.createdAt")
    List<StepNote> findByRecipe(@Param("recipeId") long recipeId);

    @Query("select n from StepNote n where n.step.id in :stepIds")
    List<StepNote> findByStepIds(@Param("stepIds") Collection<Long> stepIds);
}

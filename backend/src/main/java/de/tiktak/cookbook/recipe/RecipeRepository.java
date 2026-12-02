package de.tiktak.cookbook.recipe;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RecipeRepository extends JpaRepository<Recipe, Long> {

    @Query("""
            select distinct r from Recipe r
            left join r.categories c
            where r.kind = :kind
              and (:categoryId is null or c.id = :categoryId)
              and (:text is null
                   or lower(r.title) like lower(concat('%', :text, '%'))
                   or exists (select i from Ingredient i
                              where i.recipe = r and lower(i.name) like lower(concat('%', :text, '%'))))
            order by r.title
            """)
    List<Recipe> search(@Param("kind") RecipeKind kind,
                        @Param("categoryId") Long categoryId,
                        @Param("text") String text);

    @Query("select r from Recipe r where r.baseRecipe = :base order by r.title")
    List<Recipe> findVariantsOf(@Param("base") Recipe base);

    /** The ingredient name of every ingredient row (one entry per row, so names repeat). */
    @Query("select i.name from Ingredient i")
    List<String> findAllIngredientNames();
}

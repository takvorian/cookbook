package de.tiktak.cookbook.data.api

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/** Retrofit definition of the endpoints the app uses. Paths are relative to the server URL. */
interface CookbookApi {

    /** Returns HTTP 404 when no meal plan exists yet. */
    @GET("api/v1/meal-plans/current")
    suspend fun currentMealPlan(): Response<MealPlanDto>

    @GET("api/v1/recipes")
    suspend fun searchRecipes(
        @Query("q") query: String?,
        @Query("kind") kind: String = STANDARD_KIND,
    ): List<RecipeSummaryDto>

    /** [servings] (1-100) scales the quantities; `null` keeps the original servings. */
    @GET("api/v1/recipes/{id}")
    suspend fun recipe(@Path("id") id: Long, @Query("servings") servings: Int? = null): RecipeDto

    @POST("api/v1/recipes/{recipeId}/steps/{stepId}/notes")
    suspend fun addNote(
        @Path("recipeId") recipeId: Long,
        @Path("stepId") stepId: Long,
        @Body note: NoteRequestDto,
    ): NoteDto

    /** Stock per ingredient from Grocy; HTTP 404 while the server has no pantry set up. */
    @GET("api/v1/recipes/{id}/availability")
    suspend fun availability(
        @Path("id") recipeId: Long,
        @Query("servings") servings: Int? = null,
    ): Response<List<IngredientStockDto>>

    /** Books the recipe as cooked; HTTP 409 if it was booked a short while ago and [CookedRequestDto.force] is not set. */
    @POST("api/v1/recipes/{id}/cooked")
    suspend fun cooked(@Path("id") recipeId: Long, @Body request: CookedRequestDto): Response<CookingResultDto>

    @POST("api/v1/cooking-log/{id}/undo")
    suspend fun undoCooking(@Path("id") logId: Long): Response<Unit>

    companion object {
        const val STANDARD_KIND = "STANDARD"
    }
}

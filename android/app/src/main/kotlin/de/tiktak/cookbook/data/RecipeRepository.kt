package de.tiktak.cookbook.data

import de.tiktak.cookbook.data.api.CookbookApi
import de.tiktak.cookbook.data.api.CookbookApiFactory
import de.tiktak.cookbook.data.api.CookedRequestDto
import de.tiktak.cookbook.data.api.CookingResultDto
import de.tiktak.cookbook.data.api.IngredientStockDto
import de.tiktak.cookbook.data.api.InputMethod
import de.tiktak.cookbook.data.api.MealPlanDto
import de.tiktak.cookbook.data.api.NoteDto
import de.tiktak.cookbook.data.api.NoteRequestDto
import de.tiktak.cookbook.data.api.RecipeDto
import de.tiktak.cookbook.data.api.RecipeSummaryDto
import de.tiktak.cookbook.data.settings.Settings
import de.tiktak.cookbook.data.settings.SettingsRepository
import java.net.HttpURLConnection
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException

/** Access to recipes, meal plans and notes. */
interface RecipeRepository {

    /** The plan of the current week, or `null` if the server has none. */
    suspend fun currentMealPlan(): MealPlanDto?

    suspend fun searchRecipes(query: String): List<RecipeSummaryDto>

    /** [servings] scales the quantities; `null` loads the original servings. */
    suspend fun recipe(id: Long, servings: Int? = null): RecipeDto

    suspend fun addNote(recipeId: Long, stepId: Long, text: String, inputMethod: InputMethod): NoteDto

    /** Stock per ingredient for [servings], or `null` if the server has no pantry (Grocy) set up. */
    suspend fun availability(recipeId: Long, servings: Int?): List<IngredientStockDto>?

    /** Books the recipe as cooked for [servings]; [force] books even if it was booked a short while ago. */
    suspend fun cook(recipeId: Long, servings: Int?, force: Boolean): CookOutcome

    suspend fun undoCooking(logId: Long)
}

/** Result of booking a recipe as cooked. */
sealed interface CookOutcome {
    data class Booked(val result: CookingResultDto) : CookOutcome

    /** Booked a short while ago already; booking again needs confirmation. */
    data object RecentlyCooked : CookOutcome
}

/** Talks to the server configured in the settings; the client is rebuilt when they change. */
class RemoteRecipeRepository(
    private val settings: SettingsRepository,
    private val apiFactory: (serverUrl: String, apiKey: String) -> CookbookApi = CookbookApiFactory::create,
) : RecipeRepository {

    private val mutex = Mutex()
    private var cachedSettings: Settings? = null
    private var cachedApi: CookbookApi? = null

    override suspend fun currentMealPlan(): MealPlanDto? {
        val response = api().currentMealPlan()
        return when {
            response.isSuccessful -> response.body()
            response.code() == HttpURLConnection.HTTP_NOT_FOUND -> null
            else -> throw HttpException(response)
        }
    }

    override suspend fun searchRecipes(query: String): List<RecipeSummaryDto> =
        api().searchRecipes(query.trim().ifEmpty { null })

    override suspend fun recipe(id: Long, servings: Int?): RecipeDto = api().recipe(id, servings)

    override suspend fun addNote(recipeId: Long, stepId: Long, text: String, inputMethod: InputMethod): NoteDto =
        api().addNote(recipeId, stepId, NoteRequestDto(text.trim(), inputMethod))

    override suspend fun availability(recipeId: Long, servings: Int?): List<IngredientStockDto>? {
        val response = api().availability(recipeId, servings)
        return when {
            response.isSuccessful -> response.body().orEmpty()
            response.code() == HttpURLConnection.HTTP_NOT_FOUND -> null
            else -> throw HttpException(response)
        }
    }

    override suspend fun cook(recipeId: Long, servings: Int?, force: Boolean): CookOutcome {
        val response = api().cooked(recipeId, CookedRequestDto(servings, force))
        val result = response.body()
        return when {
            response.isSuccessful && result != null -> CookOutcome.Booked(result)
            response.code() == HttpURLConnection.HTTP_CONFLICT -> CookOutcome.RecentlyCooked
            else -> throw HttpException(response)
        }
    }

    override suspend fun undoCooking(logId: Long) {
        val response = api().undoCooking(logId)
        if (!response.isSuccessful) throw HttpException(response)
    }

    private suspend fun api(): CookbookApi = mutex.withLock {
        val current = settings.settings.first()
        cachedApi?.takeIf { current == cachedSettings }
            ?: apiFactory(current.serverUrl, current.apiKey).also {
                cachedApi = it
                cachedSettings = current
            }
    }
}

package de.tiktak.cookbook.data

import de.tiktak.cookbook.data.api.CookbookApi
import de.tiktak.cookbook.data.api.CookbookApiFactory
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

    private suspend fun api(): CookbookApi = mutex.withLock {
        val current = settings.settings.first()
        cachedApi?.takeIf { current == cachedSettings }
            ?: apiFactory(current.serverUrl, current.apiKey).also {
                cachedApi = it
                cachedSettings = current
            }
    }
}

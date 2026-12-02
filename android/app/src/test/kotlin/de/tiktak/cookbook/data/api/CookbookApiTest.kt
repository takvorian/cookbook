package de.tiktak.cookbook.data.api

import de.tiktak.cookbook.data.CookOutcome
import de.tiktak.cookbook.data.RemoteRecipeRepository
import de.tiktak.cookbook.data.settings.Settings
import de.tiktak.cookbook.testing.FakeSettingsRepository
import java.net.HttpURLConnection
import java.util.Locale
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CookbookApiTest {

    private val server = MockWebServer()
    private lateinit var repository: RemoteRecipeRepository

    @Before
    fun startServer() {
        server.start()
        val settings = FakeSettingsRepository(Settings(serverUrl = server.url("/").toString(), apiKey = API_KEY))
        repository = RemoteRecipeRepository(settings)
    }

    @After
    fun stopServer() = server.shutdown()

    @Test
    fun `loads a recipe with ingredients, steps and notes`() = runTest {
        server.enqueue(json(RECIPE_JSON))

        val recipe = repository.recipe(7)

        val request = server.takeRequest()
        assertEquals("/api/v1/recipes/7", request.path)
        assertEquals(API_KEY, request.getHeader(CookbookApiFactory.API_KEY_HEADER))
        assertEquals("Mung Dal mit Spinat", recipe.title)
        assertEquals(0.5, recipe.ingredients[1].quantity!!, DELTA)
        assertEquals("TL", recipe.ingredients[1].unit)
        assertEquals(listOf("Zwiebeln"), recipe.ingredientsOf(recipe.steps[0]).map { it.name })
        assertEquals(InputMethod.VOICE, recipe.steps[0].notes.single().inputMethod)
        assertEquals(450, recipe.nutrition?.kcal)
    }

    @Test
    fun `requests scaled servings in the device language and reads the display fields`() = runTest {
        server.enqueue(json(SCALED_RECIPE_JSON))
        val defaultLocale = Locale.getDefault()
        Locale.setDefault(Locale.GERMANY)

        val recipe = try {
            repository.recipe(7, servings = 4)
        } finally {
            Locale.setDefault(defaultLocale)
        }

        val request = server.takeRequest()
        assertEquals("/api/v1/recipes/7?servings=4", request.path)
        assertEquals("de-DE", request.getHeader(CookbookApiFactory.ACCEPT_LANGUAGE_HEADER))
        assertEquals(4, recipe.displayServings)
        assertTrue(recipe.isScaled)
        assertEquals(1.0, recipe.ingredients[0].shownQuantity!!, DELTA)
        assertEquals(0.5, recipe.ingredients[0].quantity!!, DELTA)
        assertEquals("1 TL Kurkuma anrösten", recipe.steps[0].shownText)
    }

    @Test
    fun `falls back to raw values when an older server omits the display fields`() = runTest {
        server.enqueue(json(RECIPE_JSON))

        val recipe = repository.recipe(7)

        assertEquals("/api/v1/recipes/7", server.takeRequest().path)
        assertNull(recipe.displayServings)
        assertEquals(0.5, recipe.ingredients[1].shownQuantity!!, DELTA)
        assertEquals("3 Zwiebeln hacken", recipe.steps[0].shownText)
        assertEquals("Kurkuma zugeben", recipe.steps[1].shownText)
    }

    @Test
    fun `missing meal plan is returned as null`() = runTest {
        server.enqueue(MockResponse().setResponseCode(HttpURLConnection.HTTP_NOT_FOUND))

        assertNull(repository.currentMealPlan())
        assertEquals("/api/v1/meal-plans/current", server.takeRequest().path)
    }

    @Test
    fun `parses the current meal plan`() = runTest {
        server.enqueue(json(MEAL_PLAN_JSON))

        val plan = repository.currentMealPlan()

        assertEquals(MealSlot.DINNER, plan?.entries?.first()?.slot)
        assertEquals(true, plan?.entries?.last()?.leftover)
    }

    @Test
    fun `searches standard recipes and omits a blank query`() = runTest {
        server.enqueue(json("""[{"id":1,"title":"Dal","kind":"STANDARD","categories":["Indisch"],"stepCount":4}]"""))

        val recipes = repository.searchRecipes("  ")

        assertEquals("/api/v1/recipes?kind=STANDARD", server.takeRequest().path)
        assertEquals(4, recipes.single().stepCount)
    }

    @Test
    fun `posts a note as JSON`() = runTest {
        server.enqueue(
            json("""{"id":5,"stepId":11,"stepText":"Hacken","text":"Feiner","inputMethod":"TYPED","createdAt":"2026-11-28T18:00:00Z"}"""),
        )

        val note = repository.addNote(recipeId = 7, stepId = 11, text = " Feiner ", inputMethod = InputMethod.TYPED)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/recipes/7/steps/11/notes", request.path)
        assertEquals("""{"text":"Feiner","inputMethod":"TYPED"}""", request.body.readUtf8())
        assertEquals(5L, note.id)
    }

    @Test
    fun `reads the stock per ingredient for the chosen servings`() = runTest {
        server.enqueue(
            json(
                """[{"position":0,"name":"Zwiebeln","status":"LOW","productName":"Zwiebeln",
                    "needed":240,"inStock":80,"unit":"g"},
                   {"position":1,"name":"Salz","status":"UNTRACKED"}]""",
            ),
        )

        val stock = repository.availability(recipeId = 7, servings = 4)!!

        assertEquals("/api/v1/recipes/7/availability?servings=4", server.takeRequest().path)
        assertEquals(StockStatus.LOW, stock[0].status)
        assertEquals(80.0, stock[0].inStock!!, DELTA)
        assertEquals(StockStatus.UNTRACKED, stock[1].status)
        assertNull(stock[1].unit)
    }

    @Test
    fun `stock is null without a pantry on the server`() = runTest {
        server.enqueue(MockResponse().setResponseCode(HttpURLConnection.HTTP_NOT_FOUND))

        assertNull(repository.availability(recipeId = 7, servings = null))
    }

    @Test
    fun `books a recipe as cooked`() = runTest {
        server.enqueue(
            json(
                """{"logId":3,"consumed":[{"productName":"Zwiebeln","amount":240,"unit":"g"}],
                    "shortages":[{"productName":"Möhren","amount":70,"unit":"g"}],
                    "unmapped":["Kurkuma"],"unconvertible":[]}""",
            ),
        )

        val outcome = repository.cook(recipeId = 7, servings = 4, force = true)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/recipes/7/cooked", request.path)
        val body = request.body.readUtf8()
        assertTrue(body, body.contains("\"servings\":4") && body.contains("\"force\":true"))
        val result = (outcome as CookOutcome.Booked).result
        assertEquals(3L, result.logId)
        assertEquals("Möhren", result.shortages.single().productName)
        assertEquals(listOf("Kurkuma"), result.unmapped)
    }

    @Test
    fun `a conflict means the recipe was cooked a short while ago`() = runTest {
        server.enqueue(MockResponse().setResponseCode(HttpURLConnection.HTTP_CONFLICT))

        assertEquals(CookOutcome.RecentlyCooked, repository.cook(recipeId = 7, servings = null, force = false))
    }

    @Test
    fun `undoes a booking`() = runTest {
        server.enqueue(MockResponse().setResponseCode(HttpURLConnection.HTTP_NO_CONTENT))

        repository.undoCooking(logId = 3)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/cooking-log/3/undo", request.path)
    }

    @Test
    fun `base url gets a trailing slash`() {
        assertEquals("http://nas:8081/", CookbookApiFactory.normalizeBaseUrl(" http://nas:8081 "))
        assertEquals("http://nas:8081/", CookbookApiFactory.normalizeBaseUrl("http://nas:8081/"))
    }

    private fun json(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)

    private companion object {
        const val API_KEY = "secret-key"
        const val DELTA = 0.0001

        val RECIPE_JSON = """
            {
              "id": 7, "title": "Mung Dal mit Spinat", "description": null, "servings": 2,
              "nutrition": {"kcal": 450, "proteinGrams": 25.5, "carbsGrams": null, "fatGrams": 9},
              "kind": "MEAL_PLAN", "sourceType": "MEAL_PLAN", "sourceRef": "v112",
              "categories": ["Indisch"], "baseRecipe": {"id": 3, "title": "Mung Dal"}, "variants": [],
              "ingredients": [
                {"id": 1, "position": 0, "quantity": 3, "unit": null, "name": "Zwiebeln", "note": null},
                {"id": 2, "position": 1, "quantity": 0.5, "unit": "TL", "name": "Kurkuma", "note": "Vorrat"}
              ],
              "steps": [
                {"id": 11, "position": 0, "text": "{{3}} Zwiebeln hacken", "durationMinutes": 5,
                 "ingredientPositions": [0],
                 "notes": [{"id": 4, "stepId": 11, "stepText": "3 Zwiebeln hacken", "text": "Feiner hacken",
                            "inputMethod": "VOICE", "createdAt": "2026-11-27T19:30:00.123456Z"}]},
                {"id": 12, "position": 1, "text": "Kurkuma zugeben", "durationMinutes": null,
                 "ingredientPositions": [1], "notes": []}
              ],
              "notesWithoutStep": [],
              "createdAt": "2026-11-27T10:00:00Z", "updatedAt": "2026-11-27T10:00:00Z"
            }
        """.trimIndent()

        val SCALED_RECIPE_JSON = """
            {
              "id": 7, "title": "Kurkuma", "servings": 2, "displayServings": 4,
              "ingredients": [
                {"id": 1, "position": 0, "quantity": 0.5, "displayQuantity": 1, "unit": "TL", "name": "Kurkuma"}
              ],
              "steps": [
                {"id": 11, "position": 0, "text": "{{0.5 TL}} Kurkuma anrösten", "displayText": "1 TL Kurkuma anrösten",
                 "ingredientPositions": [0], "notes": []}
              ]
            }
        """.trimIndent()

        val MEAL_PLAN_JSON = """
            {
              "weekStart": "2026-11-28", "weekEnd": "2026-12-04", "version": "v112",
              "updatedAt": "2026-11-27T10:00:00Z",
              "entries": [
                {"date": "2026-11-30", "slot": "DINNER", "servings": 2, "leftover": false, "recipeId": 7,
                 "recipeTitle": "Mung Dal", "kcal": 450, "stepCount": 6},
                {"date": "2026-12-01", "slot": "LUNCH", "servings": 1, "leftover": true, "recipeId": 7,
                 "recipeTitle": "Mung Dal", "kcal": 450, "stepCount": 6}
              ]
            }
        """.trimIndent()
    }
}

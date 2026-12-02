package de.tiktak.cookbook.ui.cooking

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.tiktak.cookbook.R
import de.tiktak.cookbook.data.api.IngredientDto
import de.tiktak.cookbook.data.api.IngredientStockDto
import de.tiktak.cookbook.data.api.InputMethod
import de.tiktak.cookbook.data.api.NoteDto
import de.tiktak.cookbook.data.api.RecipeDto
import de.tiktak.cookbook.data.api.StepDto
import de.tiktak.cookbook.data.api.StockStatus
import de.tiktak.cookbook.ui.common.Formatting
import de.tiktak.cookbook.ui.common.currentLocale

private val ENOUGH_COLOR = Color(0xFF2F7D55)
private val LOW_COLOR = Color(0xFFC08A00)

/**
 * @param stock pantry stock per ingredient position; ingredients without a known stock show none
 */
@Composable
fun IngredientsPage(
    recipe: RecipeDto,
    stock: Map<Int, IngredientStockDto> = emptyMap(),
    servingsSelector: @Composable () -> Unit,
) {
    Text(stringResource(R.string.ingredients_title), style = MaterialTheme.typography.headlineSmall)
    servingsSelector()
    Spacer(Modifier.height(12.dp))
    if (recipe.ingredients.isEmpty()) {
        Text(stringResource(R.string.ingredients_empty))
    }
    recipe.ingredients.forEach { ingredient ->
        IngredientLine(ingredient, stock[ingredient.position])
        HorizontalDivider()
    }
}

/** @param footer shown below the step, e.g. the "cooked" button on the last step */
@Composable
fun StepPage(recipe: RecipeDto, step: StepDto, footer: @Composable () -> Unit = {}) {
    Text(step.shownText, style = MaterialTheme.typography.headlineSmall)
    step.durationMinutes?.let { minutes ->
        Text(
            pluralStringResource(R.plurals.duration_minutes, minutes, minutes),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
    val ingredients = recipe.ingredientsOf(step)
    if (ingredients.isNotEmpty()) {
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.step_ingredients_title), style = MaterialTheme.typography.titleMedium)
        ingredients.forEach { IngredientLine(it) }
    }
    if (step.notes.isNotEmpty()) {
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.notes_title), style = MaterialTheme.typography.titleMedium)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            step.notes.forEach { NoteCard(it) }
        }
    }
    footer()
    // Leaves room so the floating button never covers the last line.
    Spacer(Modifier.height(80.dp))
}

@Composable
private fun IngredientLine(ingredient: IngredientDto, stock: IngredientStockDto? = null) {
    val locale = currentLocale()
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(Formatting.ingredient(ingredient, locale), style = MaterialTheme.typography.bodyLarge)
        ingredient.note?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        stock?.takeIf { it.status.isKnown }?.let { StockLine(it) }
    }
}

/** A coloured dot plus text, so the status does not depend on colour alone. */
@Composable
private fun StockLine(stock: IngredientStockDto) {
    val locale = currentLocale()
    val inStock = Formatting.quantity(stock.inStock ?: 0.0, locale)
    val unit = stock.unit.orEmpty()
    val (color, text) = when (stock.status) {
        StockStatus.ENOUGH -> ENOUGH_COLOR to stringResource(R.string.stock_enough, inStock, unit)
        StockStatus.LOW -> LOW_COLOR to stringResource(R.string.stock_low, inStock, unit)
        else -> MaterialTheme.colorScheme.error to stringResource(R.string.stock_missing)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(top = 2.dp).testTag(CookingTestTags.stock(stock.position)),
    ) {
        Spacer(Modifier.size(10.dp).background(color, CircleShape))
        Text(
            text.trim(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

@Composable
private fun NoteCard(note: NoteDto) {
    val locale = currentLocale()
    val inputLabel = stringResource(
        if (note.inputMethod == InputMethod.VOICE) R.string.note_input_voice else R.string.note_input_typed,
    )
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(note.text, style = MaterialTheme.typography.bodyLarge)
            Text(
                "${Formatting.timestamp(note.createdAt, locale)} · $inputLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

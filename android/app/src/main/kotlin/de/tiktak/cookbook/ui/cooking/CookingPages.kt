package de.tiktak.cookbook.ui.cooking

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.tiktak.cookbook.R
import de.tiktak.cookbook.data.api.IngredientDto
import de.tiktak.cookbook.data.api.InputMethod
import de.tiktak.cookbook.data.api.NoteDto
import de.tiktak.cookbook.data.api.RecipeDto
import de.tiktak.cookbook.data.api.StepDto
import de.tiktak.cookbook.ui.common.Formatting
import de.tiktak.cookbook.ui.common.currentLocale

@Composable
fun IngredientsPage(recipe: RecipeDto) {
    Text(stringResource(R.string.ingredients_title), style = MaterialTheme.typography.headlineSmall)
    recipe.servings?.let { servings ->
        Text(
            pluralStringResource(R.plurals.servings, servings, servings),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(12.dp))
    if (recipe.ingredients.isEmpty()) {
        Text(stringResource(R.string.ingredients_empty))
    }
    recipe.ingredients.forEach { ingredient ->
        IngredientLine(ingredient)
        HorizontalDivider()
    }
}

@Composable
fun StepPage(recipe: RecipeDto, step: StepDto) {
    Text(step.text, style = MaterialTheme.typography.headlineSmall)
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
    // Leaves room so the floating button never covers the last line.
    Spacer(Modifier.height(80.dp))
}

@Composable
private fun IngredientLine(ingredient: IngredientDto) {
    val locale = currentLocale()
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(Formatting.ingredient(ingredient, locale), style = MaterialTheme.typography.bodyLarge)
        ingredient.note?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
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

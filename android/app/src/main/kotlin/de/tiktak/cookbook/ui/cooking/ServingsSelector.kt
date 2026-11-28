package de.tiktak.cookbook.ui.cooking

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.tiktak.cookbook.R
import de.tiktak.cookbook.data.api.RecipeDto

/** "− 4 servings +" plus a hint when the quantities are scaled; static servings if the recipe cannot be scaled. */
@Composable
fun ServingsSelector(recipe: RecipeDto, state: CookingUiState, actions: CookingActions) {
    val servings = state.servings
    if (servings == null) {
        recipe.servings?.let { StaticServings(it) }
        return
    }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(
                onClick = actions.onDecreaseServings,
                enabled = state.canDecreaseServings,
                modifier = Modifier.testTag(CookingTestTags.SERVINGS_DECREASE),
            ) {
                Icon(Icons.Filled.Remove, contentDescription = stringResource(R.string.servings_decrease))
            }
            Text(
                pluralStringResource(R.plurals.servings, servings, servings),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag(CookingTestTags.SERVINGS_VALUE),
            )
            FilledTonalIconButton(
                onClick = actions.onIncreaseServings,
                enabled = state.canIncreaseServings,
                modifier = Modifier.testTag(CookingTestTags.SERVINGS_INCREASE),
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.servings_increase))
            }
        }
        val original = recipe.servings
        if (recipe.isScaled && original != null) {
            Text(
                pluralStringResource(R.plurals.servings_scaled_from, original, original),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag(CookingTestTags.SERVINGS_HINT),
            )
        }
    }
}

@Composable
private fun StaticServings(servings: Int) {
    Text(
        pluralStringResource(R.plurals.servings, servings, servings),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

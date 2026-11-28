package de.tiktak.cookbook.ui.cooking

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.tiktak.cookbook.R
import de.tiktak.cookbook.ui.common.currentLocale

private const val MIN_NOTE_LINES = 3

/** Bottom sheet to type or dictate a note; dictated text can be corrected before saving. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteSheet(onDismiss: () -> Unit, onSave: (text: String, dictated: Boolean) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var dictated by rememberSaveable { mutableStateOf(false) }
    var speechUnavailable by rememberSaveable { mutableStateOf(false) }
    val startDictation = rememberDictation(
        onRecognized = { recognized ->
            text = listOf(text.trim(), recognized).filter { it.isNotEmpty() }.joinToString(" ")
            dictated = true
        },
        onUnavailable = { speechUnavailable = true },
    )

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.note_title), style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    placeholder = { Text(stringResource(R.string.note_hint)) },
                    minLines = MIN_NOTE_LINES,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalIconButton(onClick = startDictation, modifier = Modifier.padding(start = 8.dp)) {
                    Icon(Icons.Filled.Mic, contentDescription = stringResource(R.string.action_dictate))
                }
            }
            if (speechUnavailable) {
                Text(stringResource(R.string.speech_unavailable), color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = { onSave(text, dictated) },
                enabled = text.isNotBlank(),
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    }
}

/** Returns a function that starts the system speech recognizer in the app language. */
@Composable
private fun rememberDictation(onRecognized: (String) -> Unit, onUnavailable: () -> Unit): () -> Unit {
    val languageTag = currentLocale().toLanguageTag()
    val prompt = stringResource(R.string.note_dictation_prompt)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(onRecognized)
        }
    }
    return {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
        try {
            launcher.launch(intent)
        } catch (missing: ActivityNotFoundException) {
            onUnavailable()
        }
    }
}

package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** A searchable list in a dialog. [onSearch] runs when it opens and whenever the text changes. */
@Composable
fun <T> SearchPickerDialog(
  title: String,
  choices: List<T>,
  label: (T) -> String,
  isLoading: Boolean,
  error: String?,
  emptyText: String,
  onSearch: (String) -> Unit,
  onPick: (T) -> Unit,
  onDismiss: () -> Unit,
) {
  var query by remember { mutableStateOf("") }
  val context = LocalContext.current
  LaunchedEffect(query) { onSearch(query) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          label = { Text("Search") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (isLoading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
        if (!isLoading && error == null && choices.isEmpty()) {
          Text(emptyText, style = MaterialTheme.typography.bodySmall)
          TextButton(onClick = { openUrlInBrowser(context, "https://app.koyeb.com/") }) { Text("Open Koyeb") }
        }
        LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
          items(choices) { item ->
            TextButton(onClick = { onPick(item) }, modifier = Modifier.fillMaxWidth()) { Text(label(item)) }
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

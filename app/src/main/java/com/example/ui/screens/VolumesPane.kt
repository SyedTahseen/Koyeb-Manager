package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.remote.VolumeDto
import com.example.ui.MainUiState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.ConsoleCard

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VolumesPane(
  state: MainUiState,
  onCreate: (name: String, region: String, sizeGb: Long) -> Unit,
  onDelete: (String) -> Unit,
) {
  var showCreate by remember { mutableStateOf(false) }
  var deleteTarget by remember { mutableStateOf<VolumeDto?>(null) }

  LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    item {
      Button(onClick = { showCreate = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("New Volume") }
    }
    item {
      Text(
        "Koyeb volumes are a public preview: use them for testing and keep your own backups.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    items(state.volumes, key = { it.id }) { volume ->
      val service = state.services.firstOrNull { it.service.id == volume.serviceId }
      ConsoleCard {
        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f)) {
            Text(volume.name, style = MaterialTheme.typography.titleMedium)
            Text(
              "${volume.region.uppercase()} • ${volume.maxSizeGb} GB • " +
                if (volume.serviceId.isBlank()) "Free" else "Used by ${service?.service?.name ?: "a service"}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = { deleteTarget = volume }, enabled = volume.serviceId.isBlank()) {
            Icon(Icons.Rounded.Delete, contentDescription = "Delete volume")
          }
        }
      }
    }
  }

  deleteTarget?.let { volume ->
    ConfirmDialog(
      title = "Delete ${volume.name}?",
      message = "All data on this volume is lost. This cannot be undone.",
      onConfirm = { onDelete(volume.id) },
      onDismiss = { deleteTarget = null },
    )
  }

  if (showCreate) {
    var name by remember { mutableStateOf("") }
    var region by remember { mutableStateOf("fra") }
    var size by remember { mutableStateOf("1") }
    val sizeGb = size.toLongOrNull()?.takeIf { it in 1..10 }
    AlertDialog(
      onDismissRequest = { showCreate = false },
      title = { Text("New Volume") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // Koyeb offers volumes in these two regions only.
            listOf("fra" to "Frankfurt", "was" to "Washington").forEach { (id, label) ->
              FilterChip(selected = region == id, onClick = { region = id }, label = { Text(label) })
            }
          }
          OutlinedTextField(value = size, onValueChange = { size = it }, label = { Text("Size in GB (1 to 10)") }, singleLine = true, isError = sizeGb == null, modifier = Modifier.fillMaxWidth())
        }
      },
      confirmButton = {
        Button(
          enabled = name.isNotBlank() && sizeGb != null,
          onClick = {
            sizeGb?.let { onCreate(name, region, it) }
            showCreate = false
          },
        ) { Text("Create") }
      },
      dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RegistrySecretDialog(
  onDismiss: () -> Unit,
  onSave: (name: String, provider: String, url: String, username: String, password: String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var provider by remember { mutableStateOf("dockerhub") }
  var url by remember { mutableStateOf("") }
  var username by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  val complete =
    name.isNotBlank() && username.isNotBlank() && password.isNotEmpty() && (provider != "private" || url.isNotBlank())

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("New Registry Secret") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("dockerhub" to "Docker Hub", "github" to "GitHub", "gitlab" to "GitLab", "private" to "Other").forEach { (id, label) ->
            FilterChip(selected = provider == id, onClick = { provider = id }, label = { Text(label) })
          }
        }
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Secret name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (provider == "private") {
          OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Registry URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          label = { Text("Password or access token") },
          singleLine = true,
          visualTransformation = PasswordVisualTransformation(),
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(enabled = complete, onClick = { onSave(name, provider, url.trim(), username, password) }) { Text("Save") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

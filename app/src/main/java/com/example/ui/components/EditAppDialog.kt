package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.remote.AppDto
import com.example.data.remote.DomainDto
import com.example.data.remote.normalizeSubdomain

fun autoDomain(app: AppDto, domains: List<DomainDto>): Pair<String, String>? =
  app.domains.firstOrNull { it.type == "AUTOASSIGNED" }?.let { it.id to it.name }
    ?: domains.firstOrNull { it.appId == app.id && it.type == "AUTOASSIGNED" }?.let { it.id to it.name }

@Composable
fun EditAppDialog(
  app: AppDto,
  domain: Pair<String, String>?,
  onDismiss: () -> Unit,
  onSave: (newName: String?, domainId: String?, newSubdomain: String?) -> Unit,
) {
  val currentSubdomain = domain?.second?.substringBefore('.').orEmpty()
  val domainSuffix = domain?.second?.substringAfter('.').orEmpty()
  var name by remember(app.id) { mutableStateOf(app.name) }
  var subdomain by remember(app.id) { mutableStateOf(currentSubdomain) }
  val newName = name.trim()
  val newSubdomain = normalizeSubdomain(subdomain, domainSuffix)
  val nameChanged = newName.isNotEmpty() && newName != app.name
  val urlChanged = domain != null && newSubdomain.isNotEmpty() && newSubdomain != currentSubdomain

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Edit ${app.name}") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("App name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (nameChanged) {
          Text(
            "Services that call each other through <service>.${app.name}.internal must be updated to the new name.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
        if (domain != null) {
          OutlinedTextField(
            value = subdomain,
            onValueChange = { subdomain = it },
            label = { Text("Public URL") },
            suffix = { Text(".$domainSuffix") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          if (urlChanged) {
            Text(
              "The old address ${domain.second} will stop working. Update any links or webhooks that use it.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        enabled = nameChanged || urlChanged,
        onClick = {
          onSave(
            newName.takeIf { nameChanged },
            domain?.first?.takeIf { urlChanged },
            newSubdomain.takeIf { urlChanged },
          )
          onDismiss()
        },
      ) { Text("Save") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

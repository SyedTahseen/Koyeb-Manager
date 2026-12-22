package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.remote.EnvVarDto
import com.example.data.remote.SecretDto
import com.example.ui.theme.JetBrainsMonoFontFamily

private val SecretRef = Regex("""^\{\{\s*secret\.([^}\s]+)\s*\}\}$""")
private val Escape = Regex("""\\(.)""")

private fun toRaw(items: List<EnvVarDto>): String =
  items.filter { it.key.isNotBlank() }.joinToString("\n") { env ->
    val value = env.value.orEmpty()
    val needsQuotes = value.contains('\n') || value != value.trim() || value.startsWith("\"") || value.startsWith("'")
    val text =
      when {
        env.secret != null -> "{{ secret.${env.secret} }}"
        needsQuotes -> "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\""
        else -> value
      }
    "${env.key}=$text"
  }

private fun parseRaw(raw: String, previous: List<EnvVarDto>): List<EnvVarDto>? {
  val result = LinkedHashMap<String, EnvVarDto>()
  for (line in raw.lines().map { it.trim() }) {
    if (line.isEmpty() || line.startsWith("#")) continue
    val key = line.substringBefore('=').removePrefix("export ").trim()
    if ('=' !in line || key.isEmpty()) return null
    var value = line.substringAfter('=').trim()
    val secret = SecretRef.find(value)?.groupValues?.get(1)
    if (value.length >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
      value = Escape.replace(value.drop(1).dropLast(1)) { m ->
        if (m.groupValues[1] == "n") "\n" else m.groupValues[1]
      }
    } else if (value.length >= 2 && value.startsWith("'") && value.endsWith("'")) {
      value = value.drop(1).dropLast(1)
    }
    val scopes = previous.firstOrNull { it.key == key }?.scopes
    result[key] = EnvVarDto(key, if (secret == null) value else null, secret, scopes)
  }
  return result.values.toList()
}

@Composable
fun EnvVarEditor(items: SnapshotStateList<EnvVarDto>, allSecrets: List<SecretDto>) {
  // Registry secrets are only for pulling images, not for variables.
  val secrets = allSecrets.filter { it.type != "REGISTRY" }
  var rawText by remember { mutableStateOf<String?>(null) }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    items.forEachIndexed { idx, env ->
      OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = env.key,
            onValueChange = { items[idx] = env.copy(key = it) },
            label = { Text("Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          var menuOpen by remember { mutableStateOf(false) }
          OutlinedTextField(
            value = env.secret ?: env.value.orEmpty(),
            onValueChange = { items[idx] = env.copy(value = it) },
            readOnly = env.secret != null,
            label = { Text(if (env.secret != null) "Value (secret)" else "Value") },
            maxLines = 4,
            trailingIcon =
              if (secrets.isEmpty() && env.secret == null) null
              else {
                {
                  Box {
                    IconButton(onClick = { menuOpen = true }) {
                      Icon(Icons.Rounded.ArrowDropDown, contentDescription = "Choose a secret")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                      DropdownMenuItem(
                        text = { Text("Plain value") },
                        onClick = {
                          if (env.secret != null) items[idx] = env.copy(value = "", secret = null)
                          menuOpen = false
                        },
                      )
                      secrets.forEach { secret ->
                        DropdownMenuItem(
                          text = { Text(secret.name) },
                          onClick = {
                            items[idx] = env.copy(value = null, secret = secret.name)
                            menuOpen = false
                          },
                        )
                      }
                    }
                  }
                }
              },
            modifier = Modifier.fillMaxWidth(),
          )
          OutlinedButton(onClick = { items.removeAt(idx) }) {
            Text("Delete variable")
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
          }
        }
      }
    }
    TextButton(onClick = { items.add(EnvVarDto(key = "", value = "")) }) {
      Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(8.dp))
      Text("Add another")
    }
    OutlinedButton(onClick = { rawText = toRaw(items) }) { Text("Raw editor") }
  }

  rawText?.let { text ->
    val parsed = parseRaw(text, items)
    AlertDialog(
      onDismissRequest = { rawText = null },
      title = { Text("Raw editor") },
      text = {
        OutlinedTextField(
          value = text,
          onValueChange = { rawText = it },
          placeholder = { Text("WEB_PIN=1122") },
          isError = parsed == null,
          supportingText = { Text(if (parsed == null) "Each line must be NAME=value" else "One NAME=value per line") },
          textStyle = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMonoFontFamily, color = androidx.compose.material3.LocalContentColor.current),
          minLines = 6,
          maxLines = 12,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          enabled = parsed != null,
          onClick = {
            parsed?.let {
              items.clear()
              items.addAll(it)
              rawText = null
            }
          },
        ) { Text("Apply") }
      },
      dismissButton = { TextButton(onClick = { rawText = null }) { Text("Cancel") } },
    )
  }
}

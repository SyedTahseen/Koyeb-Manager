package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.remote.HealthType
import com.example.data.remote.SecretDto
import com.example.data.remote.ServiceOptions
import com.example.data.remote.VolumeDto

@Composable
private fun Hint(text: String) {
  Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Field(value: String, label: String, onChange: (String) -> Unit) {
  OutlinedTextField(
    value = value,
    onValueChange = onChange,
    label = { Text(label) },
    singleLine = true,
    modifier = Modifier.fillMaxWidth(),
  )
}

@Composable
fun RegistrySecretPicker(selected: String, secrets: List<SecretDto>, onSelect: (String) -> Unit) {
  var open by remember { mutableStateOf(false) }
  val registrySecrets = secrets.filter { it.type == "REGISTRY" }
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Box {
      OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        Text(if (selected.isBlank()) "No registry credential selected" else "Registry secret: $selected")
      }
      DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
        DropdownMenuItem(text = { Text("No registry credential") }, onClick = { onSelect(""); open = false })
        registrySecrets.forEach { secret ->
          DropdownMenuItem(text = { Text(secret.name) }, onClick = { onSelect(secret.name); open = false })
        }
      }
    }
    if (registrySecrets.isEmpty()) Hint("For a private image, first add a registry secret in Accounts → Secrets.")
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ServiceOptionsEditor(
  options: ServiceOptions,
  onChange: (ServiceOptions) -> Unit,
  isWeb: Boolean,
  defaultPort: String,
  volumes: List<VolumeDto>,
  volumeLocked: Boolean = false,
  part: String? = null,
  onVolumePicked: (VolumeDto) -> Unit = {},
) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    if (isWeb && (part == null || part == "health")) {
      Text("Health check", style = MaterialTheme.typography.labelLarge)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(HealthType.DEFAULT to "Default", HealthType.TCP to "TCP", HealthType.HTTP to "HTTP").forEach { (type, label) ->
          FilterChip(
            selected = options.healthType == type,
            onClick = {
              onChange(options.copy(healthType = type, healthPort = options.healthPort.ifBlank { defaultPort }))
            },
            label = { Text(label) },
          )
        }
      }
      if (options.healthType != HealthType.DEFAULT) {
        Field(options.healthPort, "Port") { onChange(options.copy(healthPort = it)) }
        if (options.healthType == HealthType.HTTP) {
          Field(options.healthPath, "Path") { onChange(options.copy(healthPath = it)) }
        }
        Hint("Timings are in seconds. Leave blank to use Koyeb's defaults.")
        Field(options.gracePeriod, "Grace period") { onChange(options.copy(gracePeriod = it)) }
        Field(options.interval, "Interval") { onChange(options.copy(interval = it)) }
        Field(options.timeout, "Timeout") { onChange(options.copy(timeout = it)) }
        Field(options.restartLimit, "Restart limit") { onChange(options.copy(restartLimit = it)) }
      }
    }
    if (isWeb && (part == null || part == "tcp")) {
      Text("Public TCP ports", style = MaterialTheme.typography.labelLarge)
      Field(options.tcpPorts, "Ports, for example 5432, 22") { onChange(options.copy(tcpPorts = it)) }
      Hint("Koyeb assigns a public host and port. Needs Min Scale of 1 or more.")
    }

    if (part != null && part != "volume") return@Column
    Text("Volume", style = MaterialTheme.typography.labelLarge)
    val attached = volumes.firstOrNull { it.id == options.volumeId }
    if (volumeLocked) {
      Hint("Attached: ${attached?.name ?: options.volumeId.take(8)}. Koyeb only detaches a volume when its service is deleted.")
    } else {
      val free = volumes.filter { it.serviceId.isBlank() }
      if (free.isEmpty()) {
        Hint("No free volumes. Create one in Accounts → Volumes.")
      } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          FilterChip(
            selected = options.volumeId.isBlank(),
            onClick = { onChange(options.copy(volumeId = "")) },
            label = { Text("None") },
          )
          free.forEach { volume ->
            FilterChip(
              selected = options.volumeId == volume.id,
              onClick = {
                onChange(options.copy(volumeId = volume.id))
                onVolumePicked(volume)
              },
              label = { Text("${volume.name} · ${volume.region.uppercase()} · ${volume.maxSizeGb} GB") },
            )
          }
        }
      }
    }
    if (options.volumeId.isNotBlank()) {
      Field(options.volumePath, "Mount path") { onChange(options.copy(volumePath = it)) }
      Hint("Needs one instance (Min and Max 1), the volume's region, and a Standard or GPU size.")
    }
  }
}

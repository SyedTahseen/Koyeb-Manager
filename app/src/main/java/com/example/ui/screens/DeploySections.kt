package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.remote.HealthType
import com.example.data.remote.InstanceTypeDto
import com.example.data.remote.ServiceOptions

val DEPLOY_HEALTH_DEFAULTS =
  ServiceOptions(healthType = HealthType.TCP, healthPort = "8000", gracePeriod = "5", interval = "30", restartLimit = "3", timeout = "5")

@Composable
fun Hint(text: String) =
  Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun ChoiceRow(label: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
  Row(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    RadioButton(selected, onClick = null, enabled = enabled)
    Spacer(Modifier.width(12.dp))
    Text(label)
  }
}

@Composable
fun CheckRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
  Row(Modifier.fillMaxWidth().clickable(enabled = enabled) { onChange(!checked) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Checkbox(checked, onCheckedChange = null, enabled = enabled)
    Spacer(Modifier.width(12.dp))
    Text(label)
  }
}

@Composable
fun Input(label: String, value: String, enabled: Boolean = true, modifier: Modifier = Modifier.fillMaxWidth(), onChange: (String) -> Unit) =
  OutlinedTextField(value, onChange, modifier, enabled = enabled, singleLine = true, label = { Text(label) })

@Composable
fun OverrideField(label: String, value: String, onChange: (String) -> Unit) {
  var on by remember(label) { mutableStateOf(value.isNotEmpty()) }
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    Input(label, value, on, Modifier.weight(1f), onChange)
    Switch(on, onCheckedChange = { on = it; if (!it) onChange("") })
    Text("Override", style = MaterialTheme.typography.bodySmall)
  }
}

@Composable
fun InstanceCards(
  types: List<InstanceTypeDto>,
  fallback: List<Pair<String, String>>,
  selected: String,
  regions: List<Pair<String, String>>,
  chosen: MutableList<String>,
  onSelect: (String) -> Unit,
) {
  fun group(id: String) = if ("gpu" in id) 2 else if (id == "free" || id.startsWith("eco")) 0 else 1
  var tab by remember { mutableIntStateOf(group(selected)) }
  TabRow(selectedTabIndex = tab) {
    listOf("CPU Eco", "CPU Standard", "GPU").forEachIndexed { i, name -> Tab(tab == i, onClick = { tab = i }, text = { Text(name) }) }
  }
  Hint("The Hobby plan includes the Free instance only. Other types need a plan upgrade.")
  fallback.filter { group(it.first) == tab }.sortedBy { it.first != "free" }.forEach { (id, name) ->
    val type = types.firstOrNull { it.id == id }
    val allowed =
      regions.filter { (region, _) ->
        if (id == "free") region == "fra" || region == "was" else type?.regions.isNullOrEmpty() || region in type!!.regions
      }
    OutlinedCard(Modifier.fillMaxWidth()) {
      Column(Modifier.padding(12.dp)) {
        ChoiceRow(name, selected == id) {
          onSelect(id)
          val keep = chosen.filter { c -> allowed.any { it.first == c } || id == "free" && (c == "fra" || c == "was") }
          chosen.clear()
          chosen.addAll((if (id == "free") keep.take(1) else keep).ifEmpty { listOf("fra") })
        }
        if (type != null) {
          Hint("${type.vcpu} vCPU · ${type.memory} RAM · ${type.disk} disk")
          if (type.priceMonthly.isNotBlank()) Hint("$${type.priceHourly}/h · $${type.priceMonthly}/month")
        }
        if (selected == id) {
          Spacer(Modifier.height(8.dp))
          Text("Deploy in regions", style = MaterialTheme.typography.labelLarge)
          allowed.forEach { (region, label) ->
            if (id == "free") {
              ChoiceRow(label, region in chosen) { chosen.clear(); chosen.add(region) }
            } else {
              CheckRow(label, region in chosen) { on -> if (on) chosen.add(region) else if (chosen.size > 1) chosen.remove(region) }
            }
          }
        }
      }
    }
  }
}

@Composable
fun HealthFields(o: ServiceOptions, port: String, onChange: (ServiceOptions) -> Unit) {
  Input("Port", o.healthPort) { onChange(o.copy(healthPort = it)) }
  Dropdown("Protocol", o.healthType.name, listOf("TCP" to "TCP", "HTTP" to "HTTP")) { onChange(o.copy(healthType = HealthType.valueOf(it))) }
  if (o.healthType == HealthType.HTTP) Input("Path", o.healthPath) { onChange(o.copy(healthPath = it)) }
  Hint("Wait before the first check, 5 to 900")
  Input("Grace period (s)", o.gracePeriod) { onChange(o.copy(gracePeriod = it)) }
  Hint("Time between checks, 30 to 300")
  Input("Interval (s)", o.interval) { onChange(o.copy(interval = it)) }
  Hint("Failures before a restart, 1 to 10")
  Input("Restart limit", o.restartLimit) { onChange(o.copy(restartLimit = it)) }
  Hint("How long one check may take")
  Input("Timeout (s)", o.timeout) { onChange(o.copy(timeout = it)) }
  TextButton(onClick = {
    onChange(o.copy(healthType = HealthType.TCP, healthPort = port, gracePeriod = "5", interval = "30", restartLimit = "3", timeout = "5"))
  }) { Text("Restore defaults") }
}

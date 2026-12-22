package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.remote.KoyebHttpClient
import com.example.data.remote.PortConfig
import com.example.data.remote.normalizeRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONArray

@Composable
fun Dropdown(label: String, value: String, choices: List<Pair<String, String>>, onPick: (String) -> Unit) {
  var open by remember { mutableStateOf(false) }
  Column {
    Hint(label)
    Box {
      OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
        Text(choices.firstOrNull { it.first == value }?.second ?: value, Modifier.weight(1f))
        Text("▾")
      }
      DropdownMenu(open, onDismissRequest = { open = false }) {
        choices.forEach { (id, name) -> DropdownMenuItem(text = { Text(name) }, onClick = { onPick(id); open = false }) }
      }
    }
  }
}

/** Branches of a public GitHub repository. Falls back to typing if GitHub can't be reached. */
@Composable
fun BranchField(repo: String, branch: String, onChange: (String) -> Unit) {
  val branches by produceState(emptyList<String>(), repo) {
    value = emptyList()
    delay(700)
    val path = normalizeRepository(repo).removePrefix("github.com/")
    if (path.count { it == '/' } == 1) {
      value = withContext(Dispatchers.IO) {
        runCatching {
          val request = Request.Builder().url("https://api.github.com/repos/$path/branches?per_page=100").build()
          KoyebHttpClient.okHttpClient.newCall(request).execute().use { response ->
            val list = JSONArray(response.body!!.string())
            List(list.length()) { list.getJSONObject(it).getString("name") }
          }
        }.getOrDefault(emptyList())
      }
    }
  }
  if (branches.isEmpty()) Input("Branch", branch, onChange = onChange)
  else Dropdown("Select branch", branch, branches.map { it to it }, onChange)
}

@Composable
fun PortCards(ports: List<PortConfig>, free: Boolean, onChange: (List<PortConfig>) -> Unit) {
  ports.forEachIndexed { i, p ->
    fun set(new: PortConfig) = onChange(ports.mapIndexed { j, old -> if (i == j) new else old })
    OutlinedCard(Modifier.fillMaxWidth()) {
      Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            "${p.port} ${p.protocol.uppercase()}" + if (p.public && p.protocol != "tcp") " · Public HTTPS access" else "",
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
          )
          if (ports.size > 1) TextButton(onClick = { onChange(ports.filterIndexed { j, _ -> j != i }) }) { Text("Delete") }
        }
        Input("Port", p.port) { set(p.copy(port = it.filter(Char::isDigit).take(5))) }
        Dropdown("Protocol", p.protocol, listOf("http" to "HTTP", "http2" to "HTTP/2", "tcp" to "TCP")) { set(p.copy(protocol = it)) }
        if (p.protocol != "tcp") {
          CheckRow("Public HTTPS access", p.public) { set(p.copy(public = it)) }
          Hint("Expose the HTTP port to the Internet on a specific path")
          if (p.public) {
            Input("Path", p.path) { set(p.copy(path = it)) }
            Hint("Will be publicly accessible at: https://[subdomain].koyeb.app${p.path}")
          }
        }
        CheckRow("Proxy TCP access", p.proxy, !free) { set(p.copy(proxy = it)) }
        Hint("Koyeb creates a proxy domain and port that forward traffic to this TCP port")
      }
    }
  }
  OutlinedButton(onClick = { onChange(ports + PortConfig(port = "")) }) { Text("+ Add port") }
}

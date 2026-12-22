package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.remote.EnvVarDto
import com.example.data.remote.InstanceTypeScopeDto
import com.example.data.remote.ScalingDto
import com.example.data.remote.SecretDto
import com.example.data.remote.ServiceDefinitionDto
import com.example.data.remote.ServiceOptions
import com.example.data.remote.VolumeDto
import com.example.data.remote.serviceRuleError
import com.example.data.remote.withValidTargets
import com.example.ui.LogsUiState
import com.example.ui.ServiceDetailState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.ConsoleCard
import com.example.ui.components.EnvVarEditor
import com.example.ui.components.MonoBadge
import com.example.ui.components.RegistrySecretPicker
import com.example.ui.components.ServiceOptionsEditor
import com.example.ui.components.StatusPill
import com.example.ui.components.UsageRow
import com.example.ui.components.copyToClipboard
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.formatShortId
import com.example.ui.components.openUrlInBrowser
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KoyebThemeExtras
import com.example.ui.theme.TerminalBg
import com.example.ui.theme.TerminalGreen
import com.example.ui.theme.TerminalMuted
import com.example.ui.theme.TerminalRed
import com.example.ui.theme.TerminalText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServiceDetailScreen(
  detail: ServiceDetailState,
  logsState: LogsUiState,
  secrets: List<SecretDto>,
  volumes: List<VolumeDto>,
  snackbarHostState: SnackbarHostState,
  onBack: () -> Unit,
  onRefresh: () -> Unit,
  onRedeploy: (Boolean) -> Unit,
  onPause: () -> Unit,
  onResume: () -> Unit,
  onDelete: () -> Unit,
  onUpdateDefinition: (ServiceDefinitionDto, (Boolean) -> Unit) -> Unit,
  onCancelDeployment: (String) -> Unit,
  onStartLogs: (type: String, deploymentId: String?) -> Unit,
  onStopLogs: () -> Unit,
  onClearLogs: () -> Unit,
  onOpenConsole: (serviceId: String, instanceId: String) -> Unit,
  onOpenFiles: (serviceId: String, instanceId: String) -> Unit,
) {
  BackHandler(onBack = onBack)

  val context = LocalContext.current
  val svc = detail.service
  var selectedTab by remember { mutableIntStateOf(0) }
  var showDeleteConfirm by remember { mutableStateOf(false) }
  var showScaleDialog by remember { mutableStateOf(false) }
  var showSettings by remember { mutableStateOf(false) }
  var showEnvEditor by remember { mutableStateOf(false) }
  var showActionsMenu by remember { mutableStateOf(false) }

  val isPaused = svc.service.status.uppercase().contains("PAUS")
  val tabs = listOf("Overview", "Deploys", "Instances", "Logs")

  LaunchedEffect(selectedTab, svc.service.id) {
    if (selectedTab == 3 && !logsState.isStreaming && logsState.lines.isEmpty()) {
      onStartLogs("runtime", null)
    }
  }
  DisposableEffect(Unit) { onDispose { onStopLogs() } }

  Scaffold(
    snackbarHost = { SnackbarHost(snackbarHostState) },
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
          }
        },
        title = {
          Column {
            Text(svc.service.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge)
            Text(svc.appName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        },
        actions = {
          if (svc.publicUrl != null) {
            IconButton(onClick = { openUrlInBrowser(context, svc.publicUrl!!) }) {
              Icon(Icons.Rounded.OpenInNew, contentDescription = stringResource(R.string.cd_open_url))
            }
          }
          IconButton(onClick = onRefresh) {
            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh))
          }
        },
      )
    },
    containerColor = MaterialTheme.colorScheme.background,
  ) { innerPadding ->
    Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
      if (detail.isLoading || detail.actionInFlight != null) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        detail.actionInFlight?.let {
          Text(
            it,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
          )
        }
      }

      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          StatusPill(svc.service.status)
          MonoBadge(svc.service.type.ifBlank { "WEB" })
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Button(
            onClick = { onRedeploy(true) },
            contentPadding = PaddingValues(horizontal = 8.dp),
            modifier = Modifier.weight(1f).height(52.dp).testTag("detail_redeploy_button"),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Redeploy", maxLines = 1, softWrap = false)
          }
          OutlinedButton(
            onClick = { if (isPaused) onResume() else onPause() },
            contentPadding = PaddingValues(horizontal = 8.dp),
            modifier = Modifier.weight(1f).height(52.dp).testTag("detail_pause_resume_button"),
          ) {
            Icon(if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (isPaused) "Resume" else "Pause", maxLines = 1, softWrap = false)
          }
          Box {
            IconButton(onClick = { showActionsMenu = true }) {
              Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.cd_more_options))
            }
            DropdownMenu(expanded = showActionsMenu, onDismissRequest = { showActionsMenu = false }) {
              DropdownMenuItem(
                text = { Text("Scale") },
                leadingIcon = { Icon(Icons.Rounded.Tune, contentDescription = null) },
                enabled = svc.activeDeployment?.definition != null,
                onClick = { showActionsMenu = false; showScaleDialog = true },
              )
              DropdownMenuItem(
                text = { Text("Settings") },
                leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                enabled = svc.activeDeployment?.definition != null && !detail.isLoading,
                onClick = { showActionsMenu = false; showSettings = true },
              )
              DropdownMenuItem(
                text = { Text("Redeploy without cache") },
                leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                onClick = { showActionsMenu = false; onRedeploy(false) },
              )
              DropdownMenuItem(
                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = { showActionsMenu = false; showDeleteConfirm = true },
              )
            }
          }
        }
      }

      ScrollableTabRow(
        selectedTabIndex = selectedTab,
        containerColor = MaterialTheme.colorScheme.background,
        edgePadding = 8.dp,
      ) {
        tabs.forEachIndexed { idx, title ->
          Tab(
            selected = selectedTab == idx,
            onClick = { selectedTab = idx },
            text = { Text(title, maxLines = 1) },
          )
        }
      }

      when (selectedTab) {
        0 -> OverviewSubTab(detail, onOpenEnvEditor = { showEnvEditor = true })
        1 ->
          DeploymentsSubTab(
            detail = detail,
            onCancel = onCancelDeployment,
            onViewLogs = { depId, type ->
              selectedTab = 3
              onStartLogs(type, depId)
            },
          )
        2 ->
          InstancesSubTab(
            detail = detail,
            onOpenConsole = { instId -> onOpenConsole(svc.service.id, instId) },
            onOpenFiles = { instId -> onOpenFiles(svc.service.id, instId) },
          )
        3 ->
          LogsSubTab(
            serviceName = svc.service.name,
            logsState = logsState,
            onStart = onStartLogs,
            onStop = onStopLogs,
            onClear = onClearLogs,
          )
      }
    }
  }

  if (showDeleteConfirm) {
    ConfirmDialog(
      title = "Delete ${svc.service.name}?",
      message = "This action cannot be undone and stops all running instances.",
      onConfirm = onDelete,
      onDismiss = { showDeleteConfirm = false },
    )
  }

  // Edit the newest configuration, not the running one, so a pending change is not reverted.
  val latestDefinition =
    detail.deployments.firstOrNull { it.id == svc.service.latestDeploymentId }?.definition
      ?: detail.deployments.firstOrNull()?.definition
      ?: svc.activeDeployment?.definition

  if (showScaleDialog) {
    latestDefinition?.let { def ->
      ScaleConfigDialog(
        definition = def,
        onDismiss = { showScaleDialog = false },
        onSave = { updated ->
          onUpdateDefinition(updated) { ok -> if (ok) showScaleDialog = false }
        },
      )
    }
  }

  if (showSettings) {
    latestDefinition?.let { def ->
      ServiceSettingsDialog(
        definition = def,
        secrets = secrets,
        volumes = volumes,
        onDismiss = { showSettings = false },
        onSave = { updated ->
          onUpdateDefinition(updated) { ok -> if (ok) showSettings = false }
        },
      )
    }
  }

  if (showEnvEditor) {
    latestDefinition?.let { def ->
      EnvEditorDialog(
        definition = def,
        secrets = secrets,
        onDismiss = { showEnvEditor = false },
        onSave = { updated ->
          onUpdateDefinition(updated) { ok -> if (ok) showEnvEditor = false }
        },
      )
    }
  }
}

@Composable
private fun OverviewSubTab(detail: ServiceDetailState, onOpenEnvEditor: () -> Unit) {
  val context = LocalContext.current
  val svc = detail.service
  val def = svc.activeDeployment?.definition
  var revealValues by remember { mutableStateOf(false) }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      val usage = detail.usage
      ConsoleCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
          Text("Usage", style = MaterialTheme.typography.titleMedium)
          UsageRow(
            "CPU",
            usage?.let { "%.0f%%".format(it.cpuPercent) } ?: "—",
            usage?.let { (it.cpuPercent / 100.0).toFloat() },
          )
          UsageRow(
            "Memory",
            usage?.let { u -> "%.0f MB".format(u.memoryMb) + (u.memoryLimitMb?.let { " / %.0f MB".format(it) } ?: "") } ?: "—",
            usage?.let { u -> u.memoryLimitMb?.takeIf { it > 0 }?.let { (u.memoryMb / it).toFloat() } },
          )
        }
      }
    }

    item {
      ConsoleCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Runtime Configuration", style = MaterialTheme.typography.titleMedium)
          KeyValueRow("Service ID", svc.service.id, copyable = true)
          KeyValueRow("App ID", svc.service.appId, copyable = true)
          KeyValueRow("Source", svc.sourceLabel)
          KeyValueRow("Regions", svc.regions.joinToString(", ").uppercase().ifBlank { "—" })
          KeyValueRow("Instance Type", svc.instanceType)
          KeyValueRow(
            "Scaling",
            def?.scalings?.firstOrNull()?.let { "min ${it.min} / max ${it.max}" } ?: "—",
          )
          def?.ports?.takeIf { it.isNotEmpty() }?.let { ports ->
            KeyValueRow("Ports", ports.joinToString(", ") { "${it.port}/${it.protocol}" })
          }
          if (svc.primaryDomain.isNotBlank()) {
            KeyValueRow("Public Domain", svc.primaryDomain, copyable = true)
          }
          def?.healthChecks?.firstOrNull()?.let { check ->
            KeyValueRow(
              "Health Check",
              check.http?.let { "HTTP ${it.port}${it.path.orEmpty()}" }
                ?: check.tcp?.let { "TCP ${it.port}" }
                ?: "gRPC",
            )
          }
          def?.volumes?.forEach { KeyValueRow("Volume", it.path) }
          def?.docker?.imageRegistrySecret?.takeIf { it.isNotBlank() }?.let { KeyValueRow("Registry Secret", it) }
          svc.activeDeployment?.metadata?.proxyPorts?.forEach { proxy ->
            KeyValueRow("TCP ${proxy.port}", "${proxy.host}:${proxy.publicPort}", copyable = true)
          }
          KeyValueRow("Updated", formatRelativeTime(svc.service.updatedAt))
        }
      }
    }

    item {
      ConsoleCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text("Environment Variables (${def?.env?.size ?: 0})", style = MaterialTheme.typography.titleMedium)
            Row {
              IconButton(onClick = { revealValues = !revealValues }) {
                Icon(
                  if (revealValues) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                  contentDescription = stringResource(R.string.cd_toggle_visibility),
                  modifier = Modifier.size(18.dp),
                )
              }
              if (def != null) {
                IconButton(onClick = onOpenEnvEditor) {
                  Icon(Icons.Rounded.Edit, contentDescription = "Edit env vars", modifier = Modifier.size(18.dp))
                }
              }
            }
          }
          val envs = def?.env.orEmpty()
          if (envs.isEmpty()) {
            Text("No environment variables configured.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          } else {
            envs.forEach { env ->
              Row(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(env.key, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                  val displayVal =
                    when {
                      !env.secret.isNullOrBlank() -> "secret:${env.secret}"
                      revealValues -> env.value.orEmpty()
                      else -> "••••••••••••"
                    }
                  Text(displayVal, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
                if (!env.value.isNullOrBlank() && revealValues) {
                  IconButton(onClick = { copyToClipboard(context, env.key, env.value) }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_copy), modifier = Modifier.size(16.dp))
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun KeyValueRow(label: String, value: String, copyable: Boolean = false) {
  val context = LocalContext.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Spacer(Modifier.width(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f, fill = false)) {
      Text(
        value,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (copyable) {
        IconButton(onClick = { copyToClipboard(context, label, value) }) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_copy), modifier = Modifier.size(15.dp))
        }
      }
    }
  }
}

@Composable
private fun DeploymentsSubTab(
  detail: ServiceDetailState,
  onCancel: (String) -> Unit,
  onViewLogs: (deploymentId: String, type: String) -> Unit,
) {
  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (detail.deployments.isEmpty()) {
      item {
        ConsoleCard {
          Text(
            "No deployments found for this service.",
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      items(detail.deployments, key = { it.id }) { dep ->
        val st = dep.status.uppercase()
        val cancellable = st in setOf("PENDING", "PROVISIONING", "SCHEDULED", "ALLOCATING", "STARTING")
        ConsoleCard {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              StatusPill(dep.status)
              Text(formatRelativeTime(dep.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("Deployment ${formatShortId(dep.id)}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.titleSmall)
            dep.metadata?.trigger?.git?.let { git ->
              if (git.message.isNotBlank() || git.sha.isNotBlank()) {
                Text(
                  text = "${git.sha.take(7)} • ${git.message.ifBlank { git.branch }}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
            dep.messages.firstOrNull()?.let { msg ->
              Text(msg, style = MaterialTheme.typography.bodySmall, color = KoyebThemeExtras.status.warning)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { onViewLogs(dep.id, "build") },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.height(48.dp),
              ) { Text("Build Logs") }
              OutlinedButton(
                onClick = { onViewLogs(dep.id, "runtime") },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.height(48.dp),
              ) { Text("Runtime") }
              if (cancellable) {
                TextButton(
                  onClick = { onCancel(dep.id) },
                  colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                  Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Cancel")
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun InstancesSubTab(
  detail: ServiceDetailState,
  onOpenConsole: (String) -> Unit,
  onOpenFiles: (String) -> Unit,
) {
  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    if (detail.instances.isEmpty()) {
      item {
        ConsoleCard {
          Text(
            "No running instances right now. Resume or deploy the service to spawn instances.",
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      items(detail.instances, key = { it.id }) { inst ->
        ConsoleCard {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              StatusPill(inst.status)
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (inst.region.isNotBlank()) MonoBadge(inst.region.uppercase())
                if (inst.datacenter.isNotBlank()) MonoBadge(inst.datacenter)
              }
            }
            Text("Instance ${formatShortId(inst.id)}", fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.titleMedium)
            Text(
              "Created ${formatRelativeTime(inst.createdAt)} • Alloc ${formatShortId(inst.allocationId)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { onOpenConsole(inst.id) },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(1f).height(48.dp),
              ) {
                Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Shell Exec", maxLines = 1, softWrap = false)
              }
              OutlinedButton(
                onClick = { onOpenFiles(inst.id) },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier.weight(1f).height(48.dp),
              ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Files", maxLines = 1, softWrap = false)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LogsSubTab(
  serviceName: String,
  logsState: LogsUiState,
  onStart: (type: String, deploymentId: String?) -> Unit,
  onStop: () -> Unit,
  onClear: () -> Unit,
) {
  val context = LocalContext.current
  var filter by remember { mutableStateOf("") }
  val listState = rememberLazyListState()

  val filteredLines =
    remember(logsState.lines, filter) {
      if (filter.isBlank()) logsState.lines
      else logsState.lines.filter { it.message.contains(filter, ignoreCase = true) }
    }

  val exportLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
      if (uri != null) {
        val result =
          runCatching {
            val dump = filteredLines.joinToString("\n") { "[${it.timestamp}] ${it.message}" }
            context.contentResolver.openOutputStream(uri)?.use { it.write(dump.toByteArray(Charsets.UTF_8)) }
              ?: error("Unable to open destination file")
          }
        val message = if (result.isSuccess) "Logs exported" else "Export failed"
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
      }
    }

  LaunchedEffect(filteredLines.size) {
    if (filteredLines.isNotEmpty()) {
      listState.scrollToItem(filteredLines.lastIndex)
    }
  }

  Column(modifier = Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      FilterChip(
        selected = logsState.logType == "runtime",
        onClick = { onStart("runtime", logsState.deploymentId) },
        label = { Text("Runtime") },
      )
      FilterChip(
        selected = logsState.logType == "build",
        onClick = { onStart("build", logsState.deploymentId) },
        label = { Text("Build") },
      )
      Spacer(Modifier.weight(1f))
      IconButton(onClick = {
        if (logsState.isStreaming) onStop() else onStart(logsState.logType, logsState.deploymentId)
      }) {
        Icon(
          if (logsState.isStreaming) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
          contentDescription = if (logsState.isStreaming) "Stop stream" else "Start stream",
          tint = if (logsState.isStreaming) TerminalRed else TerminalGreen,
        )
      }
      IconButton(onClick = {
        exportLauncher.launch("${serviceName}-${logsState.logType}.log")
      }) {
        Icon(Icons.Rounded.Download, contentDescription = "Export logs")
      }
      IconButton(onClick = onClear) {
        Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.cd_clear_output))
      }
    }

    OutlinedTextField(
      value = filter,
      onValueChange = { filter = it },
      placeholder = { Text("Filter log output…") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
    )

    if (!logsState.error.isNullOrBlank()) {
      Text(logsState.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }

    Surface(
      modifier = Modifier.fillMaxWidth().weight(1f),
      color = TerminalBg,
      shape = MaterialTheme.shapes.medium,
      border = BorderStroke(1.dp, KoyebThemeExtras.status.border),
    ) {
      if (filteredLines.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
          Text(
            if (logsState.isStreaming) "Waiting for ${logsState.logType} log entries…" else "No logs loaded yet.",
            color = TerminalMuted,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
          )
        }
      } else {
        LazyColumn(
          state = listState,
          contentPadding = PaddingValues(10.dp),
          verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          items(filteredLines, key = { it.id }) { line ->
            val color = if (line.stream.equals("stderr", true)) TerminalRed else TerminalText
            Text(
              text = line.message,
              color = color,
              fontFamily = JetBrainsMonoFontFamily,
              fontSize = 11.sp,
              lineHeight = 15.sp,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ScaleConfigDialog(
  definition: ServiceDefinitionDto,
  onDismiss: () -> Unit,
  onSave: (ServiceDefinitionDto) -> Unit,
) {
  val initialScaling = definition.scalings.firstOrNull() ?: ScalingDto(1, 1)
  var minScale by remember { mutableStateOf(initialScaling.min.toString()) }
  var maxScale by remember { mutableStateOf(initialScaling.max.toString()) }
  var instanceType by remember { mutableStateOf(definition.instanceTypes.firstOrNull()?.type ?: "nano") }
  var regions by remember { mutableStateOf(definition.regions.joinToString(",")) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Scale Service") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = minScale,
            onValueChange = { minScale = it.filter(Char::isDigit) },
            label = { Text("Min") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = maxScale,
            onValueChange = { maxScale = it.filter(Char::isDigit) },
            label = { Text("Max") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = instanceType,
          onValueChange = { instanceType = it },
          label = { Text("Instance type") },
          placeholder = { Text("free, nano, micro, small…") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = regions,
          onValueChange = { regions = it },
          label = { Text("Regions (comma separated)") },
          placeholder = { Text("fra, was, sin, tyo, par") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(onClick = {
        val minVal = minScale.toIntOrNull()?.coerceIn(0, 20) ?: 1
        val maxVal = maxScale.toIntOrNull()?.coerceIn(minVal.coerceAtLeast(1), 20) ?: 1
        val regionList = regions.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }.ifEmpty { listOf("fra") }
        onSave(
          definition.copy(
            // Keep per-region entries: apply the new range to each of them.
            scalings =
              definition.scalings.ifEmpty { listOf(initialScaling) }
                .map { it.copy(min = minVal, max = maxVal).withValidTargets() },
            instanceTypes =
              listOf(
                (definition.instanceTypes.firstOrNull() ?: InstanceTypeScopeDto())
                  .copy(type = instanceType.trim().ifEmpty { "nano" })
              ),
            regions = regionList,
          )
        )
      }) { Text("Apply & Redeploy") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun EnvEditorDialog(
  definition: ServiceDefinitionDto,
  secrets: List<SecretDto>,
  onDismiss: () -> Unit,
  onSave: (ServiceDefinitionDto) -> Unit,
) {
  val items = remember {
    mutableStateListOf<EnvVarDto>().apply {
      addAll(definition.env.orEmpty().map { it.copy(secret = it.secret?.takeIf(String::isNotBlank)) })
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Edit Environment Variables") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        EnvVarEditor(items, secrets)
      }
    },
    confirmButton = {
      Button(onClick = {
        val cleaned = items.filter { it.key.isNotBlank() }
        onSave(definition.copy(env = cleaned.ifEmpty { null }))
      }) { Text("Save & Deploy") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun ServiceSettingsDialog(
  definition: ServiceDefinitionDto,
  secrets: List<SecretDto>,
  volumes: List<VolumeDto>,
  onDismiss: () -> Unit,
  onSave: (ServiceDefinitionDto) -> Unit,
) {
  // Captured once, so a background refresh does not overwrite what is being typed.
  val original = remember { definition }
  val initial = remember { ServiceOptions.from(original) }
  var options by remember { mutableStateOf(initial) }
  val error =
    options.inputError()
      ?: if (options == initial) null else serviceRuleError(options.applyTo(original, initial), volumes)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Service Settings") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (original.docker != null) {
          RegistrySecretPicker(options.registrySecret, secrets) { options = options.copy(registrySecret = it) }
        }
        ServiceOptionsEditor(
          options = options,
          onChange = { options = it },
          isWeb = original.type.equals("WEB", true),
          defaultPort = original.ports?.firstOrNull()?.port?.toString().orEmpty(),
          volumes = volumes,
          volumeLocked = initial.volumeId.isNotBlank(),
        )
        if (error != null) Text(error, color = MaterialTheme.colorScheme.error)
      }
    },
    confirmButton = {
      Button(
        enabled = error == null && options != initial,
        onClick = { onSave(options.applyTo(original, initial)) },
      ) { Text("Save & Deploy") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

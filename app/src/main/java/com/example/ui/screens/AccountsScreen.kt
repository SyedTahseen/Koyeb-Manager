package com.example.ui.screens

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.AccountEntity
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.remote.AppDto
import com.example.data.remote.DomainDto
import com.example.data.remote.SecretDto
import com.example.ui.MainUiState
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.ConsoleCard
import com.example.ui.components.MonoBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun AccountsScreen(
  state: MainUiState,
  prefs: UserPreferences,
  onAddAccount: () -> Unit,
  onSwitchAccount: (Long) -> Unit,
  onRenameAccount: (AccountEntity, String) -> Unit,
  onVerifyAccount: (AccountEntity) -> Unit,
  onDeleteAccount: (AccountEntity) -> Unit,
  onCreateApp: (String) -> Unit,
  onDeleteApp: (String) -> Unit,
  onCreateSecret: (name: String, value: String) -> Unit,
  onUpdateSecret: (id: String, value: String) -> Unit,
  onDeleteSecret: (String) -> Unit,
  onCreateDomain: (name: String, appId: String) -> Unit,
  onRefreshDomain: (String) -> Unit,
  onDeleteDomain: (String) -> Unit,
  onPauseApp: (String) -> Unit,
  onResumeApp: (String) -> Unit,
  onCreateRegistrySecret: (name: String, provider: String, url: String, username: String, password: String) -> Unit,
  onCreateVolume: (name: String, region: String, sizeGb: Long) -> Unit,
  onDeleteVolume: (String) -> Unit,
  onSetThemeMode: (ThemeMode) -> Unit,
  onSetTerminalFontSize: (Int) -> Unit,
  onSetShowHiddenFiles: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  var subTab by remember { mutableIntStateOf(0) }
  val subTabs = listOf("Accounts", "Apps", "Secrets", "Domains", "Volumes", "Prefs")

  Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    ScrollableTabRow(selectedTabIndex = subTab, containerColor = MaterialTheme.colorScheme.background, edgePadding = 8.dp) {
      subTabs.forEachIndexed { idx, label ->
        Tab(
          selected = subTab == idx,
          onClick = { subTab = idx },
          text = { Text(label, maxLines = 1, style = MaterialTheme.typography.labelLarge) },
        )
      }
    }

    when (subTab) {
      0 ->
        AccountsListPane(
          state = state,
          onAddAccount = onAddAccount,
          onSwitch = onSwitchAccount,
          onRename = onRenameAccount,
          onVerify = onVerifyAccount,
          onDelete = onDeleteAccount,
        )
      1 -> AppsPane(state, onCreateApp, onDeleteApp, onPauseApp, onResumeApp)
      2 -> SecretsPane(state, onCreateSecret, onUpdateSecret, onDeleteSecret, onCreateRegistrySecret)
      3 -> DomainsPane(state, onCreateDomain, onRefreshDomain, onDeleteDomain)
      4 -> VolumesPane(state, onCreateVolume, onDeleteVolume)
      5 -> PrefsPane(prefs, onSetThemeMode, onSetTerminalFontSize, onSetShowHiddenFiles)
    }
  }
}

@Composable
private fun AccountsListPane(
  state: MainUiState,
  onAddAccount: () -> Unit,
  onSwitch: (Long) -> Unit,
  onRename: (AccountEntity, String) -> Unit,
  onVerify: (AccountEntity) -> Unit,
  onDelete: (AccountEntity) -> Unit,
) {
  var renameTarget by remember { mutableStateOf<AccountEntity?>(null) }
  var deleteTarget by remember { mutableStateOf<AccountEntity?>(null) }

  LazyColumn(
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Button(
        onClick = onAddAccount,
        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("accounts_add_button"),
        shape = MaterialTheme.shapes.medium,
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Add Koyeb Account")
      }
    }

    items(state.accounts, key = { it.id }) { acc ->
      val isActive = acc.id == state.activeAccount?.id
      ConsoleCard(onClick = { if (!isActive) onSwitch(acc.id) }) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
              modifier =
                Modifier
                  .size(42.dp)
                  .clip(CircleShape)
                  .background(if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                acc.label.take(2).uppercase(),
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(acc.label, style = MaterialTheme.typography.titleMedium)
                if (acc.orgPlan.isNotBlank()) MonoBadge(acc.orgPlan.uppercase())
              }
              Text(
                listOf(acc.orgName, acc.tokenHint).filter { it.isNotBlank() }.joinToString(" • "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (isActive) {
              Icon(Icons.Rounded.CheckCircle, contentDescription = "Active account", tint = MaterialTheme.colorScheme.primary)
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { onVerify(acc) }, modifier = Modifier.height(48.dp)) {
              Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Verify")
            }
            IconButton(onClick = { renameTarget = acc }) {
              Icon(Icons.Rounded.Edit, contentDescription = "Rename account")
            }
            IconButton(onClick = { deleteTarget = acc }) {
              Icon(Icons.Rounded.Delete, contentDescription = "Remove account", tint = MaterialTheme.colorScheme.error)
            }
          }
        }
      }
    }
  }

  renameTarget?.let { acc ->
    var draft by remember { mutableStateOf(acc.label) }
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text("Rename Account") },
      text = {
        OutlinedTextField(value = draft, onValueChange = { draft = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      },
      confirmButton = {
        Button(onClick = { onRename(acc, draft); renameTarget = null }) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } },
    )
  }

  deleteTarget?.let { acc ->
    ConfirmDialog(
      title = "Remove ${acc.label}?",
      message = "Removes the encrypted API token from this device. Your Koyeb services remain running.",
      confirmLabel = "Remove",
      onConfirm = { onDelete(acc) },
      onDismiss = { deleteTarget = null },
    )
  }
}

@Composable
private fun AppsPane(
  state: MainUiState,
  onCreate: (String) -> Unit,
  onDelete: (String) -> Unit,
  onPause: (String) -> Unit,
  onResume: (String) -> Unit,
) {
  var pauseTarget by remember { mutableStateOf<AppDto?>(null) }
  var showCreate by remember { mutableStateOf(false) }
  var appName by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<AppDto?>(null) }

  LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    item {
      Button(onClick = { showCreate = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Create App")
      }
    }
    items(state.apps, key = { it.id }) { app ->
      ConsoleCard {
        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(app.name, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              StatusPill(app.status)
              Text(formatRelativeTime(app.updatedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
          if (app.status.uppercase().startsWith("PAUS")) {
            IconButton(onClick = { onResume(app.id) }) {
              Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume app")
            }
          } else {
            IconButton(onClick = { pauseTarget = app }) {
              Icon(Icons.Rounded.Pause, contentDescription = "Pause app")
            }
          }
          IconButton(onClick = { deleteTarget = app }) {
            Icon(Icons.Rounded.Delete, contentDescription = "Delete app", tint = MaterialTheme.colorScheme.error)
          }
        }
      }
    }
  }

  pauseTarget?.let { app ->
    ConfirmDialog(
      title = "Pause ${app.name}?",
      message = "All services in this app stop serving traffic until you resume it.",
      confirmLabel = "Pause",
      onConfirm = { onPause(app.id) },
      onDismiss = { pauseTarget = null },
    )
  }

  deleteTarget?.let { app ->
    ConfirmDialog(
      title = "Delete ${app.name}?",
      message = "This permanently deletes the app and its services.",
      onConfirm = { onDelete(app.id) },
      onDismiss = { deleteTarget = null },
    )
  }

  if (showCreate) {
    AlertDialog(
      onDismissRequest = { showCreate = false },
      title = { Text("Create Koyeb App") },
      text = {
        OutlinedTextField(value = appName, onValueChange = { appName = it }, label = { Text("App name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      },
      confirmButton = {
        Button(onClick = { if (appName.isNotBlank()) { onCreate(appName); appName = ""; showCreate = false } }) { Text("Create") }
      },
      dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } },
    )
  }
}

@Composable
private fun SecretsPane(
  state: MainUiState,
  onCreate: (String, String) -> Unit,
  onUpdate: (String, String) -> Unit,
  onDelete: (String) -> Unit,
  onCreateRegistry: (name: String, provider: String, url: String, username: String, password: String) -> Unit,
) {
  var showCreate by remember { mutableStateOf(false) }
  var showRegistry by remember { mutableStateOf(false) }
  var rotateTargetId by remember { mutableStateOf<Pair<String, String>?>(null) }
  var deleteTarget by remember { mutableStateOf<SecretDto?>(null) }
  var name by remember { mutableStateOf("") }
  var value by remember { mutableStateOf("") }

  LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    item {
      Button(onClick = { name = ""; value = ""; showCreate = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        Icon(Icons.Rounded.Key, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("New Secret")
      }
    }
    item {
      OutlinedButton(onClick = { showRegistry = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        Text("New Registry Secret (private images)")
      }
    }
    items(state.secrets, key = { it.id }) { secret ->
      ConsoleCard {
        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(secret.name, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.titleSmall)
            Text("${secret.type} • Updated ${formatRelativeTime(secret.updatedAt)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          if (secret.type == "SIMPLE") {
            IconButton(onClick = { value = ""; rotateTargetId = secret.id to secret.name }) {
              Icon(Icons.Rounded.Edit, contentDescription = "Rotate secret value")
            }
          }
          IconButton(onClick = { deleteTarget = secret }) {
            Icon(Icons.Rounded.Delete, contentDescription = "Delete secret", tint = MaterialTheme.colorScheme.error)
          }
        }
      }
    }
  }

  deleteTarget?.let { secret ->
    ConfirmDialog(
      title = "Delete ${secret.name}?",
      message = "Services that reference this secret may fail on their next deployment.",
      onConfirm = { onDelete(secret.id) },
      onDismiss = { deleteTarget = null },
    )
  }

  if (showCreate) {
    AlertDialog(
      onDismissRequest = { showCreate = false },
      title = { Text("Create Secret") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Secret name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(
            value = value,
            onValueChange = { value = it },
            label = { Text("Secret value") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(onClick = { if (name.isNotBlank() && value.isNotEmpty()) { onCreate(name, value); showCreate = false } }) { Text("Save") }
      },
      dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } },
    )
  }

  if (showRegistry) {
    RegistrySecretDialog(
      onDismiss = { showRegistry = false },
      onSave = { n, provider, url, user, password ->
        onCreateRegistry(n, provider, url, user, password)
        showRegistry = false
      },
    )
  }

  rotateTargetId?.let { (id, sName) ->
    AlertDialog(
      onDismissRequest = { rotateTargetId = null },
      title = { Text("Update Secret: $sName") },
      text = {
        OutlinedTextField(
          value = value,
          onValueChange = { value = it },
          label = { Text("New value") },
          visualTransformation = PasswordVisualTransformation(),
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(onClick = { if (value.isNotEmpty()) { onUpdate(id, value); rotateTargetId = null } }) { Text("Update") }
      },
      dismissButton = { TextButton(onClick = { rotateTargetId = null }) { Text("Cancel") } },
    )
  }
}

@Composable
private fun DomainsPane(
  state: MainUiState,
  onCreate: (String, String) -> Unit,
  onRefresh: (String) -> Unit,
  onDelete: (String) -> Unit,
) {
  var showCreate by remember { mutableStateOf(false) }
  var domainName by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<DomainDto?>(null) }
  var selectedAppId by remember(state.apps) { mutableStateOf(state.apps.firstOrNull()?.id.orEmpty()) }

  LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    item {
      Button(
        onClick = { showCreate = true },
        enabled = state.apps.isNotEmpty(),
        modifier = Modifier.fillMaxWidth().height(48.dp),
      ) {
        Icon(Icons.Rounded.Public, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Add Custom Domain")
      }
    }
    items(state.domains, key = { it.id }) { domain ->
      ConsoleCard {
        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(domain.name, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
              StatusPill(domain.status)
              MonoBadge(domain.type)
            }
            if (domain.intendedCname.isNotBlank() && domain.type == "CUSTOM") {
              Text("CNAME → ${domain.intendedCname}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
          IconButton(onClick = { onRefresh(domain.id) }) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh domain status")
          }
          if (domain.type == "CUSTOM") {
            IconButton(onClick = { deleteTarget = domain }) {
              Icon(Icons.Rounded.Delete, contentDescription = "Delete domain", tint = MaterialTheme.colorScheme.error)
            }
          }
        }
      }
    }
  }

  deleteTarget?.let { domain ->
    ConfirmDialog(
      title = "Delete ${domain.name}?",
      message = "Traffic to this domain will stop reaching your app.",
      onConfirm = { onDelete(domain.id) },
      onDismiss = { deleteTarget = null },
    )
  }

  if (showCreate) {
    AlertDialog(
      onDismissRequest = { showCreate = false },
      title = { Text("Add Custom Domain") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = domainName,
            onValueChange = { domainName = it },
            label = { Text("Domain") },
            placeholder = { Text("api.example.com") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          Text("Attach to App", style = MaterialTheme.typography.labelLarge)
          state.apps.take(6).forEach { app ->
            FilterChip(selected = selectedAppId == app.id, onClick = { selectedAppId = app.id }, label = { Text(app.name) })
          }
        }
      },
      confirmButton = {
        Button(onClick = { if (domainName.isNotBlank() && selectedAppId.isNotBlank()) { onCreate(domainName, selectedAppId); domainName = ""; showCreate = false } }) { Text("Add") }
      },
      dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } },
    )
  }
}

@Composable
private fun PrefsPane(
  prefs: UserPreferences,
  onSetThemeMode: (ThemeMode) -> Unit,
  onSetTerminalFontSize: (Int) -> Unit,
  onSetShowHiddenFiles: (Boolean) -> Unit,
) {
  LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    item {
      ConsoleCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Appearance", style = MaterialTheme.typography.titleMedium)
          val modes = listOf(ThemeMode.DARK to "Dark", ThemeMode.LIGHT to "Light", ThemeMode.SYSTEM to "System")
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            modes.forEachIndexed { idx, (mode, label) ->
              SegmentedButton(
                selected = prefs.themeMode == mode,
                onClick = { onSetThemeMode(mode) },
                shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
              ) { Text(label) }
            }
          }
        }
      }
    }
    item {
      ConsoleCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Terminal Font Size", style = MaterialTheme.typography.titleMedium)
            MonoBadge("${prefs.terminalFontSizeSp} sp")
          }
          Slider(
            value = prefs.terminalFontSizeSp.toFloat(),
            onValueChange = { onSetTerminalFontSize(it.toInt()) },
            valueRange = 10f..18f,
            steps = 7,
          )
        }
      }
    }
    item {
      ConsoleCard {
        Row(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Show Hidden Dotfiles", style = MaterialTheme.typography.titleMedium)
            Text("Display .env, .git, and dotfiles in the remote file manager.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(checked = prefs.showHiddenFiles, onCheckedChange = onSetShowHiddenFiles)
        }
      }
    }
  }
}

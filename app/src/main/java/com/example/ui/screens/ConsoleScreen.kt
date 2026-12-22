package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.CommandHistoryEntity
import com.example.data.repository.EnrichedService
import com.example.ui.ConsoleStatus
import com.example.ui.ConsoleUiState
import com.example.ui.TerminalEntry
import com.example.ui.components.MonoBadge
import com.example.ui.components.copyToClipboard
import com.example.ui.components.formatShortId
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KoyebThemeExtras
import com.example.ui.theme.TerminalAmber
import com.example.ui.theme.TerminalBg
import com.example.ui.theme.TerminalCyan
import com.example.ui.theme.TerminalGreen
import com.example.ui.theme.TerminalMuted
import com.example.ui.theme.TerminalRed
import com.example.ui.theme.TerminalSurface
import com.example.ui.theme.TerminalText

@Composable
fun ConsoleScreen(
  services: List<EnrichedService>,
  state: ConsoleUiState,
  history: List<CommandHistoryEntity>,
  fontSizeSp: Int,
  onSelectTarget: (serviceId: String, instanceId: String) -> Unit,
  onConnect: (String) -> Unit,
  onDisconnect: () -> Unit,
  onDraftChange: (String) -> Unit,
  onSendCommand: (String?) -> Unit,
  onSendInterrupt: () -> Unit,
  onClear: () -> Unit,
  onFontSizeChange: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val listState = rememberLazyListState()
  var targetMenuOpen by remember { mutableStateOf(false) }

  val targets =
    remember(services) {
      services.flatMap { svc ->
        svc.instances.map { inst -> Triple(svc, inst, "${svc.service.name} · ${formatShortId(inst.id)} (${inst.region.uppercase()})") }
      }
    }
  val activeLabel =
    targets.firstOrNull { it.second.id == state.selectedInstanceId }?.third
      ?: "Select running instance"

  LaunchedEffect(state.lines.size) {
    if (state.lines.isNotEmpty()) {
      listState.scrollToItem(state.lines.lastIndex)
    }
  }

  val isConnected = state.status == ConsoleStatus.CONNECTED
  val isConnecting = state.status == ConsoleStatus.CONNECTING
  val dotColor =
    when (state.status) {
      ConsoleStatus.CONNECTED -> TerminalGreen
      ConsoleStatus.CONNECTING -> TerminalAmber
      ConsoleStatus.ERROR -> TerminalRed
      else -> TerminalMuted
    }

  Column(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 12.dp, vertical = 6.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Target Instance Picker & Connect Toolbar
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(modifier = Modifier.weight(1f)) {
        Surface(
          onClick = { if (targets.isNotEmpty()) targetMenuOpen = true },
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, KoyebThemeExtras.status.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
            Text(
              text = activeLabel,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
          }
        }
        DropdownMenu(expanded = targetMenuOpen, onDismissRequest = { targetMenuOpen = false }) {
          targets.forEach { (svc, inst, label) ->
            DropdownMenuItem(
              text = {
                Column {
                  Text(label, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp)
                  Text("${svc.appName} • ${inst.status}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
              },
              onClick = {
                targetMenuOpen = false
                onSelectTarget(svc.service.id, inst.id)
              },
            )
          }
        }
      }

      if (isConnected || isConnecting) {
        OutlinedButton(
          onClick = onDisconnect,
          contentPadding = PaddingValues(horizontal = 12.dp),
          modifier = Modifier.height(48.dp).testTag("console_disconnect_button"),
        ) {
          Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Stop")
        }
      } else {
        Button(
          onClick = { onConnect("/bin/sh") },
          enabled = state.selectedInstanceId != null,
          contentPadding = PaddingValues(horizontal = 12.dp),
          modifier = Modifier.height(48.dp).testTag("console_connect_button"),
        ) {
          Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Shell")
        }
      }
    }

    // Quick Commands & Utility Bar
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      val quickCmds = listOf("ls -la", "pwd", "ps aux", "df -h", "uname -a", "env")
      quickCmds.forEach { cmd ->
        AssistChip(
          onClick = { onSendCommand(cmd) },
          enabled = state.selectedInstanceId != null,
          label = { Text(cmd, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp) },
        )
      }
      if (isConnected) {
        AssistChip(
          onClick = onSendInterrupt,
          label = { Text("Ctrl+C", fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, color = TerminalRed) },
        )
      }
    }

    // Terminal Toolbar
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MonoBadge(
          text = state.statusMessage.ifBlank { if (isConnected) "LIVE" else "READY" }.uppercase(),
          containerColor = if (isConnected) TerminalBg else MaterialTheme.colorScheme.surfaceContainerHigh,
          contentColor = dotColor,
        )
        Text("${fontSizeSp}sp", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Row {
        IconButton(onClick = { onFontSizeChange((fontSizeSp - 1).coerceAtLeast(10)) }) {
          Icon(Icons.Rounded.TextDecrease, contentDescription = "Decrease font size", modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = { onFontSizeChange((fontSizeSp + 1).coerceAtMost(18)) }) {
          Icon(Icons.Rounded.TextIncrease, contentDescription = "Increase font size", modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = {
          val all = state.lines.joinToString("") { it.text }
          copyToClipboard(context, "terminal output", all)
        }) {
          Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_copy), modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onClear) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_clear_output), modifier = Modifier.size(18.dp))
        }
      }
    }

    // Terminal Viewport
    Surface(
      modifier = Modifier.fillMaxWidth().weight(1f),
      shape = MaterialTheme.shapes.medium,
      color = TerminalBg,
      border = BorderStroke(1.dp, KoyebThemeExtras.status.border),
    ) {
      if (state.lines.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = if (targets.isEmpty()) "No running instances available" else "Ready for Koyeb Exec",
              color = TerminalGreen,
              fontFamily = JetBrainsMonoFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 14.sp,
            )
            Text(
              text =
                if (targets.isEmpty()) {
                  "Deploy or resume a service first to open a shell or run commands."
                } else {
                  "Tap Shell for an interactive /bin/sh session, or type a command below to run immediately."
                },
              color = TerminalMuted,
              fontFamily = JetBrainsMonoFontFamily,
              fontSize = 11.sp,
            )
          }
        }
      } else {
        SelectionContainer {
          LazyColumn(
            state = listState,
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            items(state.lines, key = { it.id }) { line ->
              val color =
                when (line.kind) {
                  TerminalEntry.Kind.STDOUT -> TerminalText
                  TerminalEntry.Kind.STDERR -> TerminalRed
                  TerminalEntry.Kind.INPUT -> TerminalGreen
                  TerminalEntry.Kind.SYSTEM -> TerminalCyan
                  TerminalEntry.Kind.ERROR -> TerminalAmber
                }
              Text(
                text = line.text.trimEnd('\n'),
                color = color,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = fontSizeSp.sp,
                lineHeight = (fontSizeSp + 4).sp,
              )
            }
          }
        }
      }
    }

    // Saved History Chips
    if (history.isNotEmpty()) {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(history.take(10), key = { it.id }) { item ->
          FilterChip(
            selected = false,
            onClick = { onDraftChange(item.command) },
            leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(14.dp)) },
            label = { Text(item.command, fontFamily = JetBrainsMonoFontFamily, fontSize = 11.sp, maxLines = 1) },
          )
        }
      }
    }

    // Command Prompt Input Bar
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = TerminalSurface,
      border = BorderStroke(1.dp, KoyebThemeExtras.status.border),
      modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "$",
          color = TerminalGreen,
          fontFamily = JetBrainsMonoFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = 15.sp,
        )
        OutlinedTextField(
          value = state.commandDraft,
          onValueChange = onDraftChange,
          placeholder = { Text("Enter shell command…", color = TerminalMuted, fontFamily = JetBrainsMonoFontFamily, fontSize = 13.sp) },
          singleLine = true,
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = TerminalSurface,
              unfocusedContainerColor = TerminalSurface,
              focusedBorderColor = TerminalSurface,
              unfocusedBorderColor = TerminalSurface,
              focusedTextColor = TerminalText,
              unfocusedTextColor = TerminalText,
              cursorColor = TerminalGreen,
            ),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions = KeyboardActions(onSend = { if (state.commandDraft.isNotBlank()) onSendCommand(null) }),
          modifier = Modifier.weight(1f).testTag("console_command_input"),
        )
        IconButton(
          onClick = { onSendCommand(null) },
          enabled = state.selectedInstanceId != null && state.commandDraft.isNotBlank(),
          modifier = Modifier.testTag("console_send_button"),
        ) {
          Icon(
            Icons.AutoMirrored.Rounded.Send,
            contentDescription = stringResource(R.string.cd_send_command),
            tint = if (state.commandDraft.isNotBlank()) TerminalGreen else TerminalMuted,
          )
        }
      }
    }
  }
}

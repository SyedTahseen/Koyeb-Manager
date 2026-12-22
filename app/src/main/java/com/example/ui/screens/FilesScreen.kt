package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.remote.RemoteFileEntry
import com.example.data.remote.RemoteFileManager
import com.example.data.repository.EnrichedService
import com.example.ui.FileSortMode
import com.example.ui.FilesUiState
import com.example.ui.OpenFileEditorState
import com.example.ui.components.ConsoleCard
import com.example.ui.components.MonoBadge
import com.example.ui.components.formatShortId
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KoyebThemeExtras
import com.example.ui.theme.TerminalBg
import com.example.ui.theme.TerminalText

@Composable
fun FilesScreen(
  services: List<EnrichedService>,
  state: FilesUiState,
  showHidden: Boolean,
  onToggleHidden: (Boolean) -> Unit,
  onSelectTarget: (serviceId: String, instanceId: String) -> Unit,
  onNavigate: (String) -> Unit,
  onRefresh: () -> Unit,
  onSortChange: (FileSortMode) -> Unit,
  onOpenFile: (RemoteFileEntry) -> Unit,
  onCreateFolder: (String) -> Unit,
  onCreateFile: (String) -> Unit,
  onDelete: (RemoteFileEntry) -> Unit,
  onRename: (RemoteFileEntry, String) -> Unit,
  onChmod: (RemoteFileEntry, String) -> Unit,
  onInspect: (RemoteFileEntry) -> Unit,
  onDismissStat: () -> Unit,
  onUploadUri: (Uri, String) -> Unit,
  onDownloadToUri: (RemoteFileEntry, Uri) -> Unit,
  onEditorChange: (String) -> Unit,
  onEditorSave: () -> Unit,
  onEditorClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  state.editor?.let { editor ->
    RemoteFileEditorView(
      editor = editor,
      onChange = onEditorChange,
      onSave = onEditorSave,
      onClose = onEditorClose,
    )
    return
  }

  val context = LocalContext.current
  var targetMenuOpen by remember { mutableStateOf(false) }
  var sortMenuOpen by remember { mutableStateOf(false) }
  var showCreateFolderDialog by remember { mutableStateOf(false) }
  var showCreateFileDialog by remember { mutableStateOf(false) }
  var showGotoPathDialog by remember { mutableStateOf(false) }
  var renameTarget by remember { mutableStateOf<RemoteFileEntry?>(null) }
  var chmodTarget by remember { mutableStateOf<RemoteFileEntry?>(null) }
  var deleteTarget by remember { mutableStateOf<RemoteFileEntry?>(null) }
  var pendingDownloadEntry by remember { mutableStateOf<RemoteFileEntry?>(null) }

  val uploadLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        val name =
          context.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
          } ?: "upload_${System.currentTimeMillis()}"
        onUploadUri(uri, name)
      }
    }

  val downloadLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
      val entry = pendingDownloadEntry
      pendingDownloadEntry = null
      if (uri != null && entry != null) {
        onDownloadToUri(entry, uri)
      }
    }

  val targets =
    remember(services) {
      services.flatMap { svc ->
        svc.instances.map { inst -> Triple(svc, inst, "${svc.service.name} · ${formatShortId(inst.id)} (${inst.region.uppercase()})") }
      }
    }
  val activeLabel =
    targets.firstOrNull { it.second.id == state.selectedInstanceId }?.third
      ?: "Select running instance"

  val displayEntries =
    remember(state.entries, showHidden, state.sortMode) {
      val filtered = if (showHidden) state.entries else state.entries.filterNot { it.name.startsWith(".") }
      when (state.sortMode) {
        FileSortMode.NAME ->
          filtered.sortedWith(compareByDescending<RemoteFileEntry> { it.isDirectory }.thenBy { it.name.lowercase() })
        FileSortMode.SIZE ->
          filtered.sortedWith(compareByDescending<RemoteFileEntry> { it.isDirectory }.thenByDescending { it.sizeBytes })
        FileSortMode.TYPE ->
          filtered.sortedWith(
            compareByDescending<RemoteFileEntry> { it.isDirectory }
              .thenBy { it.name.substringAfterLast('.', "").lowercase() }
              .thenBy { it.name.lowercase() }
          )
      }
    }

  Column(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 12.dp, vertical = 6.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Target Instance Picker + Refresh
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box(modifier = Modifier.weight(1f)) {
        Surface(
          onClick = { if (targets.isNotEmpty()) targetMenuOpen = true },
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, KoyebThemeExtras.status.border),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = activeLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
          )
        }
        DropdownMenu(expanded = targetMenuOpen, onDismissRequest = { targetMenuOpen = false }) {
          targets.forEach { (svc, inst, label) ->
            DropdownMenuItem(
              text = { Text(label, fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp) },
              onClick = {
                targetMenuOpen = false
                onSelectTarget(svc.service.id, inst.id)
              },
            )
          }
        }
      }

      IconButton(onClick = onRefresh, enabled = state.selectedInstanceId != null) {
        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh))
      }
      Box {
        IconButton(onClick = { sortMenuOpen = true }) {
          Icon(Icons.Rounded.Sort, contentDescription = "Sort files")
        }
        DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
          FileSortMode.entries.forEach { mode ->
            DropdownMenuItem(
              text = { Text("Sort by ${mode.name.lowercase().replaceFirstChar(Char::uppercase)}") },
              onClick = {
                sortMenuOpen = false
                onSortChange(mode)
              },
            )
          }
        }
      }
      IconButton(onClick = { onToggleHidden(!showHidden) }) {
        Icon(
          if (showHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
          contentDescription = "Toggle hidden files",
        )
      }
    }

    // Breadcrumb Path Bar + Action Row
    Surface(
      onClick = { if (state.selectedInstanceId != null) showGotoPathDialog = true },
      shape = MaterialTheme.shapes.small,
      color = MaterialTheme.colorScheme.surfaceContainer,
      border = BorderStroke(1.dp, KoyebThemeExtras.status.border),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        val parts = state.currentPath.split("/").filter { it.isNotEmpty() }
        Text(
          text = "/",
          fontFamily = JetBrainsMonoFontFamily,
          color = MaterialTheme.colorScheme.primary,
          fontSize = 13.sp,
        )
        parts.forEachIndexed { idx, segment ->
          Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(
            text = segment,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 12.sp,
            color = if (idx == parts.lastIndex) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedButton(
        onClick = { onNavigate(RemoteFileManager.parentPath(state.currentPath)) },
        enabled = state.selectedInstanceId != null && state.currentPath != "/",
        modifier = Modifier.height(48.dp),
      ) {
        Icon(Icons.Rounded.ArrowUpward, contentDescription = stringResource(R.string.cd_parent_folder), modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Up")
      }
      OutlinedButton(
        onClick = { showCreateFileDialog = true },
        enabled = state.selectedInstanceId != null,
        modifier = Modifier.height(48.dp).testTag("files_new_file_button"),
      ) {
        Icon(Icons.Rounded.NoteAdd, contentDescription = stringResource(R.string.cd_new_file), modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("New File")
      }
      OutlinedButton(
        onClick = { showCreateFolderDialog = true },
        enabled = state.selectedInstanceId != null,
        modifier = Modifier.height(48.dp).testTag("files_new_folder_button"),
      ) {
        Icon(Icons.Rounded.CreateNewFolder, contentDescription = stringResource(R.string.cd_new_folder), modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Folder")
      }
      Button(
        onClick = { uploadLauncher.launch(arrayOf("*/*")) },
        enabled = state.selectedInstanceId != null && !state.isBusy,
        modifier = Modifier.height(48.dp).testTag("files_upload_button"),
      ) {
        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Upload")
      }
    }

    if (state.isLoading || state.isBusy) {
      LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
      if (state.busyLabel.isNotBlank()) {
        Text(state.busyLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
      }
    }

    if (!state.error.isNullOrBlank()) {
      Surface(
        color = KoyebThemeExtras.status.errorContainer,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(state.error, style = MaterialTheme.typography.bodySmall, color = KoyebThemeExtras.status.error, modifier = Modifier.weight(1f))
          TextButton(onClick = onRefresh) { Text("Retry") }
        }
      }
    }

    if (state.selectedInstanceId == null) {
      ConsoleCard {
        Text(
          "No running instance selected. Deploy or resume a service to browse, edit, upload, and manage container files.",
          modifier = Modifier.padding(18.dp),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    } else if (displayEntries.isEmpty() && !state.isLoading) {
      ConsoleCard {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            if (state.entries.isEmpty()) "Directory is empty — or tap Load to connect." else "All entries here are hidden dotfiles.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedButton(onClick = onRefresh) { Text("Load ${state.currentPath}") }
        }
      }
    } else {
      LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        items(displayEntries, key = { it.fullPath }) { entry ->
          FileEntryRow(
            entry = entry,
            onOpen = { onOpenFile(entry) },
            onDownload = {
              pendingDownloadEntry = entry
              downloadLauncher.launch(entry.name)
            },
            onRename = { renameTarget = entry },
            onChmod = { chmodTarget = entry },
            onInspect = { onInspect(entry) },
            onDelete = { deleteTarget = entry },
          )
        }
      }
    }
  }

  // Dialogs
  if (showCreateFolderDialog) {
    SingleInputDialog(
      title = "Create Folder",
      label = "Folder name",
      placeholder = "logs",
      confirmLabel = "Create",
      onDismiss = { showCreateFolderDialog = false },
      onConfirm = {
        showCreateFolderDialog = false
        if (it.isNotBlank()) onCreateFolder(it.trim())
      },
    )
  }

  if (showCreateFileDialog) {
    SingleInputDialog(
      title = "Create File",
      label = "File name",
      placeholder = "config.env",
      confirmLabel = "Create",
      onDismiss = { showCreateFileDialog = false },
      onConfirm = {
        showCreateFileDialog = false
        if (it.isNotBlank()) onCreateFile(it.trim())
      },
    )
  }

  if (showGotoPathDialog) {
    SingleInputDialog(
      title = "Go to Path",
      label = "Absolute path",
      initial = state.currentPath,
      confirmLabel = "Open",
      onDismiss = { showGotoPathDialog = false },
      onConfirm = {
        showGotoPathDialog = false
        onNavigate(it.ifBlank { "/" })
      },
    )
  }

  renameTarget?.let { entry ->
    SingleInputDialog(
      title = "Rename / Move",
      label = "New name or full path",
      initial = entry.name,
      confirmLabel = "Apply",
      onDismiss = { renameTarget = null },
      onConfirm = {
        renameTarget = null
        if (it.isNotBlank()) onRename(entry, it.trim())
      },
    )
  }

  chmodTarget?.let { entry ->
    SingleInputDialog(
      title = "Permissions (chmod)",
      label = "Octal mode (e.g. 644, 755)",
      initial = "644",
      confirmLabel = "Apply",
      onDismiss = { chmodTarget = null },
      onConfirm = {
        chmodTarget = null
        onChmod(entry, it.trim())
      },
    )
  }

  deleteTarget?.let { entry ->
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      title = { Text("Delete ${entry.name}?") },
      text = {
        Text(
          if (entry.isDirectory) "This runs rm -rf on the folder and all contents inside ${entry.fullPath}."
          else "This permanently deletes ${entry.fullPath} from the running instance."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            deleteTarget = null
            onDelete(entry)
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) { Text("Delete") }
      },
      dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
    )
  }

  state.inspectedStat?.let { (name, statText) ->
    AlertDialog(
      onDismissRequest = onDismissStat,
      title = { Text("Properties: $name") },
      text = {
        Surface(color = TerminalBg, shape = MaterialTheme.shapes.small) {
          Text(
            statText,
            color = TerminalText,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            modifier = Modifier.padding(10.dp),
          )
        }
      },
      confirmButton = { TextButton(onClick = onDismissStat) { Text("Close") } },
    )
  }
}

@Composable
private fun FileEntryRow(
  entry: RemoteFileEntry,
  onOpen: () -> Unit,
  onDownload: () -> Unit,
  onRename: () -> Unit,
  onChmod: () -> Unit,
  onInspect: () -> Unit,
  onDelete: () -> Unit,
) {
  var menuOpen by remember { mutableStateOf(false) }

  Surface(
    onClick = onOpen,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, KoyebThemeExtras.status.border.copy(alpha = 0.7f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
              if (entry.isDirectory) MaterialTheme.colorScheme.primaryContainer
              else MaterialTheme.colorScheme.surfaceContainerHigh
            ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector =
            when {
              entry.isDirectory -> Icons.Rounded.Folder
              entry.isSymlink -> Icons.Rounded.Link
              else -> Icons.AutoMirrored.Rounded.InsertDriveFile
            },
          contentDescription = null,
          tint = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp),
        )
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = if (entry.isSymlink && entry.symlinkTarget.isNotBlank()) "${entry.name} → ${entry.symlinkTarget}" else entry.name,
          style = MaterialTheme.typography.titleSmall,
          fontFamily = JetBrainsMonoFontFamily,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          MonoBadge(entry.permissions)
          if (!entry.isDirectory) {
            Text(RemoteFileManager.formatFileSize(entry.sizeBytes), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Text(entry.modified, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
      }

      Box {
        IconButton(onClick = { menuOpen = true }) {
          Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.cd_more_options))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
          DropdownMenuItem(
            text = { Text(if (entry.isDirectory) "Open Folder" else "View / Edit") },
            leadingIcon = { Icon(if (entry.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Edit, contentDescription = null) },
            onClick = { menuOpen = false; onOpen() },
          )
          if (!entry.isDirectory) {
            DropdownMenuItem(
              text = { Text("Download to Device") },
              leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
              onClick = { menuOpen = false; onDownload() },
            )
          }
          DropdownMenuItem(
            text = { Text("Rename / Move") },
            leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
            onClick = { menuOpen = false; onRename() },
          )
          DropdownMenuItem(
            text = { Text("Permissions (chmod)") },
            leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
            onClick = { menuOpen = false; onChmod() },
          )
          DropdownMenuItem(
            text = { Text("Inspect (stat)") },
            leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
            onClick = { menuOpen = false; onInspect() },
          )
          DropdownMenuItem(
            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            onClick = { menuOpen = false; onDelete() },
          )
        }
      }
    }
  }
}

@Composable
private fun RemoteFileEditorView(
  editor: OpenFileEditorState,
  onChange: (String) -> Unit,
  onSave: () -> Unit,
  onClose: () -> Unit,
) {
  BackHandler(onBack = onClose)

  Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
        IconButton(onClick = onClose) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
        }
        Column {
          Text(
            text = editor.name + if (editor.isDirty) " •" else "",
            style = MaterialTheme.typography.titleMedium,
            fontFamily = JetBrainsMonoFontFamily,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(editor.path, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
      }
      Button(
        onClick = onSave,
        enabled = editor.isDirty && !editor.isSaving && !editor.isLoading,
        modifier = Modifier.padding(end = 4.dp).height(48.dp).testTag("file_editor_save_button"),
      ) {
        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (editor.isSaving) "Saving…" else "Save")
      }
    }

    if (editor.isLoading || editor.isSaving) {
      LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
    if (!editor.error.isNullOrBlank()) {
      Text(
        editor.error,
        color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.bodySmall,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
      )
    }

    OutlinedTextField(
      value = editor.content,
      onValueChange = onChange,
      textStyle = TextStyle(fontFamily = JetBrainsMonoFontFamily, fontSize = 12.sp, lineHeight = 18.sp),
      enabled = !editor.isLoading,
      modifier = Modifier.fillMaxSize().padding(12.dp).testTag("file_editor_content"),
      shape = MaterialTheme.shapes.medium,
    )
  }
}

@Composable
private fun SingleInputDialog(
  title: String,
  label: String,
  initial: String = "",
  placeholder: String = "",
  confirmLabel: String,
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var value by remember { mutableStateOf(initial) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
      OutlinedTextField(
        value = value,
        onValueChange = { value = it },
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
    },
    confirmButton = { Button(onClick = { onConfirm(value) }) { Text(confirmLabel) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

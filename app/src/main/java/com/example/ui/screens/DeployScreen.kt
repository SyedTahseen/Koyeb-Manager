package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.remote.EnvVarDto
import com.example.data.remote.HealthType
import com.example.data.remote.RepositoryDto
import com.example.data.remote.ServiceOptions
import com.example.data.remote.normalizeRepository
import com.example.data.remote.RemoteFileManager
import com.example.ui.MainUiState
import com.example.ui.components.ConsoleCard
import com.example.ui.components.EnvVarEditor
import com.example.ui.components.MonoBadge
import com.example.ui.components.RegistrySecretPicker
import com.example.ui.components.SearchPickerDialog
import com.example.ui.components.ServiceOptionsEditor
import com.example.ui.components.SectionHeader
import com.example.ui.theme.KoyebThemeExtras
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeployScreen(
  state: MainUiState,
  onDeploy: (
    existingAppId: String?,
    newAppName: String?,
    serviceName: String,
    serviceType: String,
    sourceMode: String,
    dockerImage: String,
    dockerCommand: String,
    gitRepo: String,
    gitBranch: String,
    gitBuilder: String,
    gitBuildCmd: String,
    gitRunCmd: String,
    gitDockerfile: String,
    archiveBytes: ByteArray?,
    starterTemplateName: String?,
    regions: List<String>,
    instanceType: String,
    minScale: Int,
    maxScale: Int,
    port: Int,
    protocol: String,
    envVars: List<EnvVarDto>,
    options: ServiceOptions,
  ) -> Unit,
  onSearchRepositories: (String) -> Unit,
  onSearchBranches: (repositoryId: String, query: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  var selectedAppId by remember(state.apps) { mutableStateOf(state.apps.firstOrNull()?.id) }
  var createNewApp by remember { mutableStateOf(state.apps.isEmpty()) }
  var newAppName by remember { mutableStateOf("") }
  var serviceName by remember { mutableStateOf("") }
  var serviceType by remember { mutableStateOf("WEB") }
  var sourceMode by remember { mutableStateOf("DOCKER") }

  var dockerImage by remember { mutableStateOf("nginx:alpine") }
  var dockerCommand by remember { mutableStateOf("") }

  var gitRepo by remember { mutableStateOf("") }
  var gitBranch by remember { mutableStateOf("main") }
  var gitBuilder by remember { mutableStateOf("buildpack") }
  var gitBuildCmd by remember { mutableStateOf("") }
  var gitRunCmd by remember { mutableStateOf("") }
  var gitDockerfile by remember { mutableStateOf("Dockerfile") }

  var archiveBytes by remember { mutableStateOf<ByteArray?>(null) }
  var archiveFileName by remember { mutableStateOf<String?>(null) }
  var starterTemplate by remember { mutableStateOf("node-hello") }

  val scope = rememberCoroutineScope()
  val archivePicker =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
      if (uri != null) {
        scope.launch {
          runCatching {
            withContext(Dispatchers.IO) {
              val name =
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                  val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                  if (c.moveToFirst() && idx >= 0) c.getString(idx) else null
                } ?: "archive.tar.gz"
              val bytes =
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                  ?: error("Unable to open archive")
              name to bytes
            }
          }
            .onSuccess { (name, bytes) ->
              archiveFileName = name
              archiveBytes = bytes
            }
            .onFailure { Toast.makeText(context, "Could not read archive", Toast.LENGTH_SHORT).show() }
        }
      }
    }

  val availableRegions =
    remember(state.regions) {
      state.regions
        .filter { it.status.isBlank() || it.status.equals("AVAILABLE", true) }
        .map { it.id to it.name }
        .ifEmpty {
        listOf(
          "fra" to "Frankfurt",
          "was" to "Washington, D.C.",
          "sin" to "Singapore",
          "tyo" to "Tokyo",
          "par" to "Paris",
          "sfo" to "San Francisco",
        )
      }
    }
  val selectedRegions = remember { mutableStateListOf("fra") }

  val availableInstanceTypes =
    remember(state.instanceTypes) {
      state.instanceTypes.filter { it.status.isBlank() || it.status.equals("AVAILABLE", true) }
        .map { it.id to (it.displayName.ifBlank { it.id }) }
        .ifEmpty {
          listOf(
            "free" to "Free",
            "nano" to "Nano",
            "micro" to "Micro",
            "small" to "Small",
            "medium" to "Medium",
          )
        }
    }
  var selectedInstanceType by remember { mutableStateOf("free") }
  var minScale by remember { mutableIntStateOf(1) }
  var maxScale by remember { mutableIntStateOf(1) }
  var portText by remember { mutableStateOf("8000") }
  var protocol by remember { mutableStateOf("http") }

  val envVars = remember { mutableStateListOf<EnvVarDto>() }
  var options by remember(state.activeAccount?.id) { mutableStateOf(ServiceOptions()) }
  var showRepoPicker by remember { mutableStateOf(false) }
  var showBranchPicker by remember { mutableStateOf(false) }
  var pickedRepository by remember(state.activeAccount?.id) { mutableStateOf<RepositoryDto?>(null) }

  val canDeploy =
    !state.isDeploying &&
      serviceName.trim().isNotEmpty() &&
      when (sourceMode) {
        "DOCKER" -> dockerImage.trim().isNotEmpty()
        "GIT" -> gitRepo.trim().isNotEmpty()
        else -> true
      }

  var open by remember { mutableStateOf("Source") }

  LazyColumn(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
    verticalArrangement = Arrangement.spacedBy(0.dp),
  ) {
    item {
      SectionHeader(
        title = "Deploy New Service",
        subtitle = "Launch containers, Git repos, or .tar.gz archives to Koyeb edge",
      )
    }

    item {
      Section("Service type", if (serviceType == "WEB") "Web service" else "Worker", open == "Service type", { open = if (open == "Service type") "" else "Service type" }) {
        if (selectedInstanceType == "free") {
          Text("Workers are not available with the Free instance.", style = MaterialTheme.typography.bodySmall)
        }
        OptionCard("Web service", "Accessible from the internet and the service mesh", serviceType == "WEB") { serviceType = "WEB" }
        OptionCard("Worker", "Runs in the background, not internet accessible", serviceType == "WORKER", selectedInstanceType != "free") { serviceType = "WORKER" }
      }
    }

    item {
      Section("Source", when (sourceMode) { "GIT" -> gitRepo.ifBlank { "Git repository" }; "DOCKER" -> dockerImage; else -> "Archive" }, open == "Source", { open = if (open == "Source") "" else "Source" }) {
        val modes = listOf("DOCKER" to "Docker", "GIT" to "Git Repo", "ARCHIVE" to "Archive")
          SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            modes.forEachIndexed { idx, (key, label) ->
              SegmentedButton(
                selected = sourceMode == key,
                onClick = { sourceMode = key },
                shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
                icon = {
                  Icon(
                    when (key) {
                      "DOCKER" -> Icons.Rounded.ViewInAr
                      "GIT" -> Icons.Rounded.Code
                      else -> Icons.Rounded.Archive
                    },
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                  )
                },
              ) { Text(label) }
            }
          }

          when (sourceMode) {
            "DOCKER" -> {
              OutlinedTextField(
                value = dockerImage,
                onValueChange = { dockerImage = it },
                label = { Text("Container Image") },
                placeholder = { Text("koyeb/demo or ghcr.io/org/app:latest") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("deploy_docker_image_input"),
              )
              OutlinedTextField(
                value = dockerCommand,
                onValueChange = { dockerCommand = it },
                label = { Text("Override Command (optional)") },
                placeholder = { Text("/bin/sh -c 'node server.js'") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )
              RegistrySecretPicker(options.registrySecret, state.secrets) { options = options.copy(registrySecret = it) }
            }
            "GIT" -> {
              OutlinedButton(onClick = { showRepoPicker = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Choose from GitHub")
              }
              OutlinedTextField(
                value = gitRepo,
                onValueChange = { gitRepo = it },
                label = { Text("Repository") },
                placeholder = { Text("github.com/username/repo") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("deploy_git_repo_input"),
              )
              OutlinedTextField(
                value = gitBranch,
                onValueChange = { gitBranch = it },
                label = { Text("Branch") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
              )

              val repo = pickedRepository?.takeIf { repositoryAddress(it) == gitRepo }
              if (repo != null) {
                TextButton(onClick = { showBranchPicker = true }) { Text("Choose branch") }
              }
          }
            "ARCHIVE" -> {
              Text(
                "Pick a local .tar.gz source archive from your device, or deploy a ready-to-run starter app.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              OutlinedButton(
                onClick = { archivePicker.launch(arrayOf("application/gzip", "application/x-gzip", "application/octet-stream", "*/*")) },
                modifier = Modifier.fillMaxWidth().height(48.dp),
              ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                  if (archiveFileName != null && archiveBytes != null) {
                    "$archiveFileName (${RemoteFileManager.formatFileSize(archiveBytes!!.size.toLong())})"
                  } else {
                    "Pick .tar.gz Archive"
                  }
                )
              }
              if (archiveBytes == null) {
                Text("Or use a starter template:", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  FilterChip(
                    selected = starterTemplate == "node-hello",
                    onClick = { starterTemplate = "node-hello" },
                    label = { Text("Node.js HTTP") },
                  )
                  FilterChip(
                    selected = starterTemplate == "python-http",
                    onClick = { starterTemplate = "python-http" },
                    label = { Text("Python HTTP") },
                  )
                }
              }
            }
          }
      }
    }

    if (sourceMode == "GIT") {
    item {
      Section("Builder", if (gitBuilder == "docker") "Dockerfile" else "Buildpack", open == "Builder", { open = if (open == "Builder") "" else "Builder" }) {
        OptionCard("Buildpack", "Detects the language and builds a runnable image", gitBuilder == "buildpack") { gitBuilder = "buildpack" }
        OptionCard("Dockerfile", "Builds the image from your repository's Dockerfile", gitBuilder == "docker") { gitBuilder = "docker" }
        if (gitBuilder == "buildpack") {
                OutlinedTextField(
                  value = gitBuildCmd,
                  onValueChange = { gitBuildCmd = it },
                  label = { Text("Build Command (optional)") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                  value = gitRunCmd,
                  onValueChange = { gitRunCmd = it },
                  label = { Text("Run Command (optional)") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
              } else {
                OutlinedTextField(
                  value = gitDockerfile,
                  onValueChange = { gitDockerfile = it },
                  label = { Text("Dockerfile Path") },
                  singleLine = true,
                  modifier = Modifier.fillMaxWidth(),
                )
              }
      }
    }
    }

    item {
      Section("Environment variables", "${envVars.size} variables", open == "Environment variables", { open = if (open == "Environment variables") "" else "Environment variables" }) {
        EnvVarEditor(envVars, state.secrets)
      }
    }

    item {
      Section("Instance", "$selectedInstanceType · ${selectedRegions.joinToString().uppercase()}", open == "Instance", { open = if (open == "Instance") "" else "Instance" }) {
        Text("Instance Size", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            availableInstanceTypes.forEach { (id, label) ->
              FilterChip(
                selected = selectedInstanceType == id,
                onClick = { selectedInstanceType = id },
                label = { Text(label) },
              )
            }
          }
        Text("Regions", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            availableRegions.forEach { (id, name) ->
              val selected = selectedRegions.contains(id)
              FilterChip(
                selected = selected,
                onClick = {
                  if (selected && selectedRegions.size > 1) selectedRegions.remove(id)
                  else if (!selected) selectedRegions.add(id)
                },
                label = { Text("${id.uppercase()} · ${name.substringBefore(",")}") },
              )
            }
          }
      }
    }

    item {
      Section("Scaling", if (selectedInstanceType == "free") "0 to 1 (fixed on Free)" else "$minScale to $maxScale", open == "Scaling", { open = if (open == "Scaling") "" else "Scaling" }) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            ScaleStepper("Min Scale", if (selectedInstanceType == "free") 0 else minScale, onDecrement = { if (selectedInstanceType != "free" && minScale > 0) minScale-- }, onIncrement = { if (selectedInstanceType != "free") { minScale++; if (maxScale < minScale) maxScale = minScale } }, Modifier.weight(1f))
            ScaleStepper("Max Scale", if (selectedInstanceType == "free") 1 else maxScale, onDecrement = { if (selectedInstanceType != "free" && maxScale > minScale.coerceAtLeast(1)) maxScale-- }, onIncrement = { if (selectedInstanceType != "free") maxScale++ }, Modifier.weight(1f))
          }
      }
    }

    item {
      Section("Volumes", if (options.volumeId.isBlank()) "None" else "1 attached", open == "Volumes", { open = if (open == "Volumes") "" else "Volumes" }) {
        ServiceOptionsEditor(
            options = options,
          part = "volume",
            onChange = { options = it },
            isWeb = serviceType == "WEB",
            defaultPort = portText,
            volumes = state.volumes,
            onVolumePicked = { volume ->
              selectedRegions.clear()
              selectedRegions.add(volume.region)
              minScale = 1
              maxScale = 1
            },
          )
      }
    }

    if (serviceType == "WEB") {
    item {
      Section("Ports", "$portText · ${protocol.uppercase()}", open == "Ports", { open = if (open == "Ports") "" else "Ports" }) {
        if (serviceType == "WEB") {
            OutlinedTextField(
              value = portText,
              onValueChange = { portText = it.filter(Char::isDigit).take(5) },
              label = { Text("Port") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
            Text("Protocol", style = MaterialTheme.typography.labelLarge)
            val protocols = listOf("http" to "HTTP", "http2" to "HTTP/2", "tcp" to "TCP")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              protocols.forEachIndexed { idx, (value, label) ->
                SegmentedButton(
                  selected = protocol == value,
                  onClick = { protocol = value },
                  shape = SegmentedButtonDefaults.itemShape(idx, protocols.size),
                ) { Text(label, maxLines = 1) }
              }
            }
          }
        ServiceOptionsEditor(
            options = options,
          part = "tcp",
            onChange = { options = it },
            isWeb = serviceType == "WEB",
            defaultPort = portText,
            volumes = state.volumes,
            onVolumePicked = { volume ->
              selectedRegions.clear()
              selectedRegions.add(volume.region)
              minScale = 1
              maxScale = 1
            },
          )
      }
    }
    }

    if (serviceType == "WEB") {
    item {
      Section("Health checks", options.healthType.name, open == "Health checks", { open = if (open == "Health checks") "" else "Health checks" }) {
        ServiceOptionsEditor(
            options = options,
          part = "health",
            onChange = { options = it },
            isWeb = serviceType == "WEB",
            defaultPort = portText,
            volumes = state.volumes,
            onVolumePicked = { volume ->
              selectedRegions.clear()
              selectedRegions.add(volume.region)
              minScale = 1
              maxScale = 1
            },
          )
      }
    }
    }

    item {
      Section("Service name", serviceName.ifBlank { "Required" }, open == "Service name", { open = if (open == "Service name") "" else "Service name" }) {
        if (state.apps.isNotEmpty()) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
              SegmentedButton(
                selected = !createNewApp,
                onClick = { createNewApp = false },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
              ) { Text("Existing App") }
              SegmentedButton(
                selected = createNewApp,
                onClick = { createNewApp = true },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
              ) { Text("New App") }
            }
          }

          if (!createNewApp && state.apps.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              state.apps.forEach { app ->
                FilterChip(
                  selected = selectedAppId == app.id,
                  onClick = { selectedAppId = app.id },
                  label = { Text(app.name) },
                )
              }
            }
          } else {
            OutlinedTextField(
              value = newAppName,
              onValueChange = { newAppName = it },
              label = { Text("New App Name") },
              placeholder = { Text("my-koyeb-app") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("deploy_app_name_input"),
            )
          }
        OutlinedTextField(
            value = serviceName,
            onValueChange = { serviceName = it },
            label = { Text("Service Name") },
            placeholder = { Text("api-server") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("deploy_service_name_input"),
          )
      }
    }

    item {
      if (state.deployProgress.isNotBlank()) {
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = MaterialTheme.shapes.medium,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(state.deployProgress, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
          }
        }
      }

      Spacer(Modifier.height(4.dp))
      Button(
        onClick = {
          onDeploy(
            if (!createNewApp) selectedAppId else null,
            if (createNewApp) newAppName else null,
            serviceName,
            serviceType,
            sourceMode,
            dockerImage,
            dockerCommand,
            gitRepo,
            gitBranch,
            gitBuilder,
            gitBuildCmd,
            gitRunCmd,
            gitDockerfile,
            archiveBytes,
            starterTemplate,
            selectedRegions.toList(),
            selectedInstanceType,
            minScale,
            maxScale,
            portText.toIntOrNull()?.coerceIn(1, 65535) ?: 8000,
            protocol,
            envVars.toList(),

            options.copy(registrySecret = if (sourceMode == "DOCKER") options.registrySecret else "").let {
              if (serviceType == "WEB") it else it.copy(healthType = HealthType.DEFAULT, tcpPorts = "")
            },
          )
        },
        enabled = canDeploy,
        modifier = Modifier.fillMaxWidth().height(54.dp).testTag("submit_deploy_button"),
        shape = MaterialTheme.shapes.medium,
      ) {
        Icon(Icons.Rounded.RocketLaunch, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(if (state.isDeploying) "Deploying…" else "Deploy Service", style = MaterialTheme.typography.titleMedium)
      }
    }
  }

  if (showRepoPicker) {
    SearchPickerDialog(
      title = "GitHub repository",
      choices = state.git.repositories,
      label = { repositoryAddress(it).removePrefix("github.com/") },
      isLoading = state.git.isLoading,
      error = state.git.error,
      emptyText = "No repositories found. Connect GitHub to Koyeb in the control panel first.",
      onSearch = onSearchRepositories,
      onPick = { repo ->
        pickedRepository = repo
        gitRepo = repositoryAddress(repo)
        gitBranch = repo.defaultBranch.ifBlank { "main" }
        showRepoPicker = false
      },
      onDismiss = { showRepoPicker = false },
    )
  }

  val branchRepository = pickedRepository
  if (showBranchPicker && branchRepository != null) {
    SearchPickerDialog(
      title = "Branch",
      choices = state.git.branches,
      label = { it.name },
      isLoading = state.git.isLoading,
      error = state.git.error,
      emptyText = "No branches found.",
      onSearch = { onSearchBranches(branchRepository.id, it) },
      onPick = {
        gitBranch = it.name
        showBranchPicker = false
      },
      onDismiss = { showBranchPicker = false },
    )
  }
}

private fun repositoryAddress(repo: RepositoryDto): String = normalizeRepository(repo.url.ifBlank { repo.name })

@Composable
private fun ScaleStepper(
  label: String,
  value: Int,
  onDecrement: () -> Unit,
  onIncrement: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, KoyebThemeExtras.status.border),
  ) {
    Column(modifier = Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconButton(onClick = onDecrement) { Text("−", style = MaterialTheme.typography.titleLarge) }
        Text(value.toString(), style = MaterialTheme.typography.titleLarge)
        IconButton(onClick = onIncrement) { Text("+", style = MaterialTheme.typography.titleLarge) }
      }
    }
  }
}

@Composable
private fun Section(title: String, summary: String, expanded: Boolean, onToggle: () -> Unit, content: @Composable () -> Unit) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Text(if (expanded) "▴" else "▾", style = MaterialTheme.typography.titleLarge)
    }
    if (expanded) {
      Column(modifier = Modifier.padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
    HorizontalDivider()
  }
}

@Composable
private fun OptionCard(title: String, description: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick),
  ) {
    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
      RadioButton(selected = selected, onClick = null, enabled = enabled)
      Spacer(Modifier.width(12.dp))
      Column {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}

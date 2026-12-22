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
import com.example.data.remote.PortConfig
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
  var sourceMode by remember { mutableStateOf("GIT") }

  var dockerImage by remember { mutableStateOf("") }
  var dockerCommand by remember { mutableStateOf("") }

  var gitRepo by remember { mutableStateOf("") }
  var gitBranch by remember { mutableStateOf("main") }
  var gitBuilder by remember { mutableStateOf("buildpack") }
  var gitBuildCmd by remember { mutableStateOf("") }
  var gitRunCmd by remember { mutableStateOf("") }
  var gitDockerfile by remember { mutableStateOf("") }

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
  var options by remember(state.activeAccount?.id) { mutableStateOf(DEPLOY_HEALTH_DEFAULTS) }
  var ports by remember { mutableStateOf(listOf(PortConfig())) }
  var privateRepo by remember { mutableStateOf(false) }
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
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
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

        ChoiceRow("GitHub", sourceMode == "GIT") { sourceMode = "GIT" }
        ChoiceRow("Docker", sourceMode == "DOCKER") { sourceMode = "DOCKER" }
        if (sourceMode == "GIT") {
          Dropdown("Private or public repository", if (privateRepo) "private" else "public", listOf("public" to "Public repository", "private" to "Private repository")) { privateRepo = it == "private" }
          if (privateRepo) OutlinedButton(onClick = { showRepoPicker = true }, modifier = Modifier.fillMaxWidth()) { Text("Choose from GitHub") }
          Input(if (privateRepo) "Repository" else "Public repository URL", gitRepo) { gitRepo = it }
          if (!privateRepo) BranchField(gitRepo, gitBranch) { gitBranch = it }
          else {
            Input("Branch", gitBranch) { gitBranch = it }
            if (pickedRepository?.let { repositoryAddress(it) } == gitRepo) OutlinedButton(onClick = { showBranchPicker = true }, modifier = Modifier.fillMaxWidth()) { Text("Select branch ▾") }
          }
        }
        if (sourceMode == "DOCKER") {
          OutlinedTextField(
            value = dockerImage,
            onValueChange = { dockerImage = it },
            label = { Text("Image path") },
            placeholder = { Text("docker.io/koyeb/demo:latest") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("deploy_docker_image_input"),
          )
          Hint("Registry credential (optional)")
          RegistrySecretPicker(options.registrySecret, state.secrets) { options = options.copy(registrySecret = it) }
        }
      }
    }

    if (sourceMode == "GIT") {
    item {
      Section("Builder", if (gitBuilder == "docker") "Dockerfile" else "Buildpack", open == "Builder", { open = if (open == "Builder") "" else "Builder" }) {

        OptionCard("Buildpack", "Uses buildpacks to detect your project's language, install dependencies, and package the environment into a runnable image", gitBuilder == "buildpack") { gitBuilder = "buildpack" }
        OptionCard("Dockerfile", "If your repository contains a Dockerfile, Koyeb can use it to build a runnable container image for your project", gitBuilder == "docker") { gitBuilder = "docker" }
        val builderName = if (gitBuilder == "docker") "Dockerfile" else "Buildpack"
        Text("Configure $builderName", style = MaterialTheme.typography.titleSmall)
        Hint("Customize $builderName configuration to meet the needs of your repository")
        if (gitBuilder == "buildpack") {
          Hint("Command that builds your app")
          OverrideField("Build command", gitBuildCmd) { gitBuildCmd = it }
          Hint("Command that starts your app")
          OverrideField("Run command", gitRunCmd) { gitRunCmd = it }
        } else {
          Hint("Path to the Dockerfile in the repository")
          OverrideField("Dockerfile location", gitDockerfile) { gitDockerfile = it }
          Hint("Replaces the image entrypoint")
          OverrideField("Entrypoint", options.entrypoint) { options = options.copy(entrypoint = it) }
          Hint("Replaces the image command")
          OverrideField("Command", options.command) { options = options.copy(command = it) }
          Hint("Build stage to use")
          OverrideField("Target", options.target) { options = options.copy(target = it) }
        }
        Hint("Folder in the repository to build from")
          OverrideField("Work directory", options.workdir) { options = options.copy(workdir = it) }
        CheckRow("Privileged", options.privileged) { options = options.copy(privileged = it) }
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

        InstanceCards(state.instanceTypes, availableInstanceTypes, selectedInstanceType, availableRegions, selectedRegions) { selectedInstanceType = it }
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

        PortCards(ports, selectedInstanceType == "free") { new ->
          val first = new.first().port
          if (options.healthPort == ports.first().port) options = options.copy(healthPort = first)
          ports = new
          portText = first
          protocol = new.first().protocol
        }
      }
    }
    }

    if (serviceType == "WEB") {
    item {
      Section("Health checks", options.healthType.name, open == "Health checks", { open = if (open == "Health checks") "" else "Health checks" }) {

        HealthFields(options, portText) { options = it }
      }
    }
    }

    item {
      Section("Service name", serviceName.ifBlank { "Required" }, open == "Service name", { open = if (open == "Service name") "" else "Service name" }) {

        Input("Name", serviceName) { serviceName = it }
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
            state.apps.firstOrNull { it.name == serviceName.trim() }?.id,
            serviceName.trim(),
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

            options.copy(portList = if (serviceType == "WEB") ports else emptyList(), registrySecret = if (sourceMode == "DOCKER") options.registrySecret else "").let {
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
  ConsoleCard {
   Column(modifier = Modifier.padding(horizontal = 18.dp)) {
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
   }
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

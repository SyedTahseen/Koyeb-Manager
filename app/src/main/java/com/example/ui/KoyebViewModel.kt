package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AccountEntity
import com.example.data.local.AppDatabase
import com.example.data.local.CommandHistoryEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.ThemeMode
import com.example.data.local.UserPreferences
import com.example.data.remote.AppDto
import com.example.data.remote.ArchiveSourceDto
import com.example.data.remote.DeploymentDto
import com.example.data.remote.DockerSourceDto
import com.example.data.remote.DomainDto
import com.example.data.remote.EnvVarDto
import com.example.data.remote.GitBuildpackDto
import com.example.data.remote.GitDockerDto
import com.example.data.remote.GitSourceDto
import com.example.data.remote.InstanceDto
import com.example.data.remote.InstanceTypeDto
import com.example.data.remote.InstanceTypeScopeDto
import com.example.data.remote.KoyebExecClient
import com.example.data.remote.KoyebLogsClient
import com.example.data.remote.LogLine
import com.example.data.remote.LogStreamState
import com.example.data.remote.PortDto
import com.example.data.remote.RegionDto
import com.example.data.remote.RemoteFileEntry
import com.example.data.remote.RemoteFileManager
import com.example.data.remote.RouteDto
import com.example.data.remote.ScalingDto
import com.example.data.remote.SecretDto
import com.example.data.remote.serviceRuleError
import com.example.data.remote.VolumeDto
import com.example.data.remote.ServiceOptions
import com.example.data.remote.RepositoryDto
import com.example.data.remote.BranchDto
import com.example.data.remote.ServiceDefinitionDto
import com.example.data.remote.hoursAgoIso
import com.example.data.remote.normalizeRepository
import com.example.data.remote.splitCommandLine
import com.example.data.remote.withValidTargets
import com.example.data.remote.TarGzPackager
import com.example.data.remote.TerminalEvent
import com.example.data.repository.EnrichedService
import com.example.data.repository.KoyebRepository
import com.example.data.repository.ServiceUsage
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class RootTab {
  SERVICES,
  DEPLOY,
  CONSOLE,
  FILES,
  ACCOUNTS,
}

data class ServiceDetailState(
  val service: EnrichedService,
  val deployments: List<DeploymentDto> = emptyList(),
  val instances: List<InstanceDto> = emptyList(),
  val isLoading: Boolean = false,
  val actionInFlight: String? = null,
  val usage: ServiceUsage? = null,
)

data class LogsUiState(
  val isStreaming: Boolean = false,
  val isConnected: Boolean = false,
  val logType: String = "runtime",
  val deploymentId: String? = null,
  val lines: List<LogLine> = emptyList(),
  val error: String? = null,
)

enum class ConsoleStatus {
  IDLE,
  CONNECTING,
  CONNECTED,
  ERROR,
  CLOSED,
}

data class TerminalEntry(
  val id: Long,
  val text: String,
  val kind: Kind,
) {
  enum class Kind {
    STDOUT,
    STDERR,
    INPUT,
    SYSTEM,
    ERROR,
  }
}

data class ConsoleUiState(
  val selectedServiceId: String? = null,
  val selectedInstanceId: String? = null,
  val status: ConsoleStatus = ConsoleStatus.IDLE,
  val lines: List<TerminalEntry> = emptyList(),
  val commandDraft: String = "",
  val statusMessage: String = "",
)

data class OpenFileEditorState(
  val path: String,
  val name: String,
  val content: String,
  val originalContent: String,
  val isSaving: Boolean = false,
  val isLoading: Boolean = false,
  val loadFailed: Boolean = false,
  val error: String? = null,
) {
  val isDirty: Boolean get() = content != originalContent
}

data class FilesUiState(
  val selectedServiceId: String? = null,
  val selectedInstanceId: String? = null,
  val currentPath: String = "/",
  val entries: List<RemoteFileEntry> = emptyList(),
  val isLoading: Boolean = false,
  val isBusy: Boolean = false,
  val busyLabel: String = "",
  val error: String? = null,
  val sortMode: FileSortMode = FileSortMode.NAME,
  val editor: OpenFileEditorState? = null,
  val inspectedStat: Pair<String, String>? = null,
)

enum class FileSortMode {
  NAME,
  SIZE,
  TYPE,
}

data class GitPickerState(
  val repositories: List<RepositoryDto> = emptyList(),
  val branches: List<BranchDto> = emptyList(),
  val isLoading: Boolean = false,
  val error: String? = null,
)

data class MainUiState(
  val currentTab: RootTab = RootTab.SERVICES,
  val accounts: List<AccountEntity> = emptyList(),
  val activeAccount: AccountEntity? = null,
  val isLoadingAccounts: Boolean = true,
  val isRefreshing: Boolean = false,
  val dashboardError: String? = null,
  val apps: List<AppDto> = emptyList(),
  val services: List<EnrichedService> = emptyList(),
  val secrets: List<SecretDto> = emptyList(),
  val domains: List<DomainDto> = emptyList(),
  val regions: List<RegionDto> = emptyList(),
  val instanceTypes: List<InstanceTypeDto> = emptyList(),
  val volumes: List<VolumeDto> = emptyList(),
  val git: GitPickerState = GitPickerState(),
  val searchQuery: String = "",
  val selectedFilter: String = "ALL",
  val serviceDetail: ServiceDetailState? = null,
  val isDeploying: Boolean = false,
  val deployProgress: String = "",
  val showAddAccountDialog: Boolean = false,
  val isAddingAccount: Boolean = false,
  val addAccountError: String? = null,
  val showAccountSwitcherSheet: Boolean = false,
)

private const val MAX_TRANSFER_BYTES = 2 * 1024 * 1024

@OptIn(ExperimentalCoroutinesApi::class)
class KoyebViewModel(application: Application) : AndroidViewModel(application) {
  private val db = AppDatabase.getInstance(application)
  val repository = KoyebRepository(db.koyebDao())
  private val prefsRepo = PreferencesRepository(application)

  private val _uiState = MutableStateFlow(MainUiState())
  val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

  private val _logsState = MutableStateFlow(LogsUiState())
  val logsState: StateFlow<LogsUiState> = _logsState.asStateFlow()

  private val _consoleState = MutableStateFlow(ConsoleUiState())
  val consoleState: StateFlow<ConsoleUiState> = _consoleState.asStateFlow()

  private val _filesState = MutableStateFlow(FilesUiState())
  val filesState: StateFlow<FilesUiState> = _filesState.asStateFlow()

  private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val events: SharedFlow<String> = _events.asSharedFlow()

  val preferences: StateFlow<UserPreferences> =
    prefsRepo.preferences.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      UserPreferences(),
    )

  private val activeAccountIdFlow = MutableStateFlow(-1L)
  val commandHistory: StateFlow<List<CommandHistoryEntity>> =
    activeAccountIdFlow
      .flatMapLatest { id -> if (id > 0) repository.commandHistoryFlow(id) else flowOf(emptyList()) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private var currentToken: String? = null
  private var directoryJob: Job? = null
  private var logJob: Job? = null
  private var consoleJob: Job? = null
  private var activeExecSession: KoyebExecClient.ExecSession? = null
  private var terminalSeq = 0L

  init {
    viewModelScope.launch {
      repository.accountsFlow.collect { accounts ->
        val active = accounts.firstOrNull { it.isActive } ?: accounts.firstOrNull()
        val accountChanged = active?.id != _uiState.value.activeAccount?.id
        _uiState.update {
          it.copy(
            accounts = accounts,
            activeAccount = active,
            isLoadingAccounts = false,
          )
        }
        activeAccountIdFlow.value = active?.id ?: -1L
        if (active == null) {
          resetSession()
        } else if (accountChanged || currentToken == null) {
          resetSession()
          val tokenRes = repository.decryptToken(active)
          tokenRes
            .onSuccess { token ->
              currentToken = token
              refreshDashboard()
            }
            .onFailure { err ->
              _uiState.update {
                it.copy(
                  dashboardError = "Unable to unlock saved token: ${err.message}. Please re-add this account."
                )
              }
            }
        }
      }
    }
  }

  private fun resetSession() {
    currentToken = null
    disconnectConsole()
    stopLogStream()
    directoryJob?.cancel()
    _logsState.value = LogsUiState()
    _consoleState.value = ConsoleUiState()
    _filesState.value = FilesUiState()
    _uiState.update {
      it.copy(
        apps = emptyList(),
        services = emptyList(),
        secrets = emptyList(),
        domains = emptyList(),
        regions = emptyList(),
        instanceTypes = emptyList(),
        volumes = emptyList(),
        git = GitPickerState(),
        serviceDetail = null,
        dashboardError = null,
        isRefreshing = false,
      )
    }
  }

  fun selectTab(tab: RootTab) {
    _uiState.update { it.copy(currentTab = tab) }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { prefsRepo.setThemeMode(mode) }
  }

  fun setTerminalFontSize(sp: Int) {
    viewModelScope.launch { prefsRepo.setTerminalFontSize(sp) }
  }

  fun setShowHiddenFiles(show: Boolean) {
    viewModelScope.launch { prefsRepo.setShowHiddenFiles(show) }
  }

  fun setSearchQuery(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
  }

  fun setFilter(filter: String) {
    _uiState.update { it.copy(selectedFilter = filter) }
  }

  fun showAddAccountDialog(show: Boolean) {
    _uiState.update { it.copy(showAddAccountDialog = show, addAccountError = null) }
  }

  fun showAccountSwitcher(show: Boolean) {
    _uiState.update { it.copy(showAccountSwitcherSheet = show) }
  }

  fun addAccount(label: String, token: String) {
    viewModelScope.launch {
      _uiState.update { it.copy(isAddingAccount = true, addAccountError = null) }
      repository
        .addAccount(label, token)
        .onSuccess { added ->
          _uiState.update {
            it.copy(
              isAddingAccount = false,
              showAddAccountDialog = false,
              currentTab = RootTab.SERVICES,
            )
          }
          emit("Connected to ${added.label}")
        }
        .onFailure { err ->
          _uiState.update {
            it.copy(isAddingAccount = false, addAccountError = err.message ?: "Failed to verify token")
          }
        }
    }
  }

  fun switchAccount(accountId: Long) {
    viewModelScope.launch {
      _uiState.update { it.copy(showAccountSwitcherSheet = false) }
      repository.switchActiveAccount(accountId)
    }
  }

  fun renameAccount(account: AccountEntity, newLabel: String) {
    viewModelScope.launch {
      repository.renameAccount(account, newLabel)
      emit("Renamed account")
    }
  }

  fun reverifyAccount(account: AccountEntity) {
    viewModelScope.launch {
      repository
        .reverifyAccount(account)
        .onSuccess { org -> emit("Verified ${org.name.ifBlank { account.label }}") }
        .onFailure { err -> emit("Verification failed: ${err.message}") }
    }
  }

  fun deleteAccount(account: AccountEntity) {
    viewModelScope.launch {
      repository.deleteAccount(account.id)
      emit("Removed ${account.label}")
    }
  }

  fun refreshDashboard() {
    val token = currentToken ?: return
    viewModelScope.launch {
      _uiState.update { it.copy(isRefreshing = true, dashboardError = null) }
      repository
        .loadDashboard(token)
        .onSuccess { data ->
          // Ignore a late response after the account was switched.
          if (token != currentToken) return@onSuccess
          val openDetailId = _uiState.value.serviceDetail?.service?.service?.id
          val refreshedDetail =
            openDetailId?.let { id ->
              data.services.firstOrNull { it.service.id == id }?.let { svc ->
                _uiState.value.serviceDetail?.copy(service = svc, instances = svc.instances)
              }
            }
          _uiState.update {
            it.copy(
              isRefreshing = false,
              apps = data.apps,
              services = data.services,
              secrets = data.secrets,
              domains = data.domains,
              regions = data.regions,
              instanceTypes = data.instanceTypes,
              volumes = data.volumes,
              serviceDetail = refreshedDetail,
            )
          }
          ensureTargetSelection(data.services)
        }
        .onFailure { err ->
          if (token != currentToken) return@onFailure
          _uiState.update {
            it.copy(
              isRefreshing = false,
              dashboardError = err.message ?: "Unable to fetch Koyeb resources",
            )
          }
        }
    }
  }

  private fun ensureTargetSelection(services: List<EnrichedService>) {
    val firstWithInstance =
      services.firstOrNull { svc -> svc.instances.any { it.status.equals("HEALTHY", true) } }
        ?: services.firstOrNull { it.instances.isNotEmpty() }
    val firstInstance = firstWithInstance?.preferredInstance

    if (_consoleState.value.selectedInstanceId == null && firstWithInstance != null && firstInstance != null) {
      _consoleState.update {
        it.copy(
          selectedServiceId = firstWithInstance.service.id,
          selectedInstanceId = firstInstance.id,
        )
      }
    }
    if (_filesState.value.selectedInstanceId == null && firstWithInstance != null && firstInstance != null) {
      _filesState.update {
        it.copy(
          selectedServiceId = firstWithInstance.service.id,
          selectedInstanceId = firstInstance.id,
        )
      }
    }
  }

  fun openServiceDetail(service: EnrichedService) {
    stopLogStream()
    _logsState.value = LogsUiState()
    _uiState.update {
      it.copy(
        serviceDetail =
          ServiceDetailState(
            service = service,
            instances = service.instances,
            isLoading = true,
          )
      )
    }
    refreshServiceDetail(service.service.id)
  }

  fun closeServiceDetail() {
    stopLogStream()
    _uiState.update { it.copy(serviceDetail = null) }
  }

  fun refreshServiceDetail(serviceId: String) {
    val token = currentToken ?: return
    viewModelScope.launch {
      _uiState.update {
        it.copy(serviceDetail = it.serviceDetail?.copy(isLoading = true))
      }
      val depsResult = repository.fetchServiceDeployments(token, serviceId)
      val instsResult = repository.fetchServiceInstances(token, serviceId)
      (depsResult.exceptionOrNull() ?: instsResult.exceptionOrNull())?.let { emit("Refresh failed: ${it.message}") }
      val instanceType = _uiState.value.serviceDetail?.service?.instanceType.orEmpty()
      val usage = repository.fetchServiceUsage(token, serviceId, instanceType).getOrNull()
      _uiState.update { state ->
        val current = state.serviceDetail ?: return@update state
        if (current.service.service.id != serviceId) return@update state
        val deps = depsResult.getOrNull() ?: current.deployments
        val insts = instsResult.getOrNull() ?: current.instances
        val updatedSvc = current.service.copy(
          instances = insts,
          activeDeployment = deps.firstOrNull { it.id == current.service.service.activeDeploymentId }
            ?: deps.firstOrNull()
            ?: current.service.activeDeployment,
        )
        state.copy(
          serviceDetail = current.copy(service = updatedSvc, deployments = deps, instances = insts, isLoading = false, usage = usage ?: current.usage)
        )
      }
    }
  }

  fun redeployService(serviceId: String, useCache: Boolean = true) =
    runAction("Redeploy failed", "Redeploying…", action = { repository.redeployService(it, serviceId, useCache) }) {
      emit("Redeployment triggered")
      refreshAfterServiceChange(serviceId)
    }

  fun pauseService(serviceId: String) =
    runAction("Pause failed", "Pausing…", action = { repository.pauseService(it, serviceId) }) {
      emit("Service paused")
      refreshAfterServiceChange(serviceId)
    }

  fun resumeService(serviceId: String) =
    runAction("Resume failed", "Resuming…", action = { repository.resumeService(it, serviceId) }) {
      emit("Service resumed")
      refreshAfterServiceChange(serviceId)
    }

  fun deleteService(serviceId: String, closeDetail: Boolean = true) =
    runAction("Delete failed", "Deleting…", action = { repository.deleteService(it, serviceId) }) {
      emit("Service deleted")
      if (closeDetail) closeServiceDetail()
      refreshDashboard()
    }

  fun updateServiceDefinition(serviceId: String, definition: ServiceDefinitionDto, onDone: (Boolean) -> Unit = {}) =
    runAction(
      "Update failed",
      "Updating configuration…",
      onFailure = { onDone(false) },
      action = { repository.updateServiceDefinition(it, serviceId, definition) },
    ) {
      emit("Service updated — new deployment started")
      refreshAfterServiceChange(serviceId)
      onDone(true)
    }

  fun cancelDeployment(serviceId: String, deploymentId: String) =
    runAction("Cancel failed", action = { repository.cancelDeployment(it, deploymentId) }) {
      emit("Deployment cancelled")
      refreshServiceDetail(serviceId)
    }

  private fun refreshAfterServiceChange(serviceId: String) {
    refreshDashboard()
    refreshServiceDetail(serviceId)
  }

  private fun <T> runAction(
    failureMessage: String,
    busyLabel: String? = null,
    onFailure: () -> Unit = {},
    action: suspend (token: String) -> Result<T>,
    onSuccess: (T) -> Unit,
  ) {
    val token = currentToken ?: return
    viewModelScope.launch {
      if (busyLabel != null) setDetailAction(busyLabel)
      action(token)
        .onSuccess(onSuccess)
        .onFailure {
          emit("$failureMessage: ${it.message}")
          onFailure()
        }
      if (busyLabel != null) setDetailAction(null)
    }
  }

  private fun setDetailAction(label: String?) {
    _uiState.update { it.copy(serviceDetail = it.serviceDetail?.copy(actionInFlight = label)) }
  }

  fun deployNewService(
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
  ) {
    val token = currentToken ?: run {
      emit("Add a Koyeb account first")
      return
    }
    if (_uiState.value.isDeploying) return
    viewModelScope.launch {
      _uiState.update { it.copy(isDeploying = true, deployProgress = "Preparing deployment…") }
      val result = runCatching {
        val cleanEnv =
          envVars.filter { it.key.isNotBlank() && (!it.value.isNullOrEmpty() || !it.secret.isNullOrEmpty()) }
            .ifEmpty { null }

        val definition =
          ServiceDefinitionDto(
            name = serviceName.trim(),
            type = serviceType,
            regions = regions.ifEmpty { listOf("fra") },
            instanceTypes = listOf(InstanceTypeScopeDto(type = instanceType.ifBlank { "nano" })),
            scalings =
              listOf(
                // Workers cannot scale to zero: nothing would ever wake them.
                (if (serviceType == "WEB") minScale.coerceAtLeast(0) else minScale.coerceAtLeast(1)).let { min ->
                  ScalingDto(min = min, max = maxScale.coerceAtLeast(min.coerceAtLeast(1))).withValidTargets()
                }
              ),
            ports = if (serviceType == "WEB") listOf(PortDto(port = port, protocol = protocol)) else null,
            routes = if (serviceType == "WEB" && protocol != "tcp") listOf(RouteDto(port = port, path = "/")) else null,
            env = cleanEnv,
            docker =
              if (sourceMode == "DOCKER") {
                // Koyeb takes the executable and its arguments as separate fields.
                val words = splitCommandLine(dockerCommand)
                DockerSourceDto(
                  image = dockerImage.trim(),
                  command = words.firstOrNull(),
                  args = words.drop(1).ifEmpty { null },
                )
              } else null,
            git =
              if (sourceMode == "GIT") {
                GitSourceDto(
                  repository = normalizeRepository(gitRepo),
                  branch = gitBranch.trim().ifEmpty { "main" },
                  buildpack =
                    if (gitBuilder == "buildpack") {
                      GitBuildpackDto(
                        buildCommand = gitBuildCmd.trim().takeIf { it.isNotEmpty() },
                        runCommand = gitRunCmd.trim().takeIf { it.isNotEmpty() },
                      )
                    } else null,
                  docker =
                    if (gitBuilder == "docker") {
                      GitDockerDto(
                        dockerfile = gitDockerfile.trim().takeIf { it.isNotEmpty() },
                      )
                    } else null,
                )
              } else null,
          ).let { options.applyTo(it) }

        // Check everything before creating the app or uploading, so a mistake leaves nothing behind.
        (options.inputError() ?: serviceRuleError(definition, _uiState.value.volumes))?.let { error(it) }


        val targetAppId =
          if (!existingAppId.isNullOrBlank()) {
            existingAppId
          } else {
            val appName = newAppName?.trim().orEmpty().ifEmpty { "$serviceName-app" }
            _uiState.update { it.copy(deployProgress = "Creating app '$appName'…") }
            repository.createApp(token, appName).getOrThrow().id
          }

        val archiveId =
          if (sourceMode == "ARCHIVE") {
            val bytes =
              archiveBytes
                ?: buildStarterArchive(starterTemplateName ?: "node-hello", port)
            _uiState.update {
              it.copy(deployProgress = "Uploading archive (${RemoteFileManager.formatFileSize(bytes.size.toLong())})…")
            }
            repository.uploadArchiveAndGetId(token, bytes).getOrThrow()
          } else null

        _uiState.update { it.copy(deployProgress = "Launching service '$serviceName'…") }
        repository.createService(
          token,
          targetAppId,
          definition.copy(archive = archiveId?.let { ArchiveSourceDto(id = it, buildpack = GitBuildpackDto()) }),
        ).getOrThrow()
      }

      result
        .onSuccess { created ->
          _uiState.update { it.copy(isDeploying = false, deployProgress = "", currentTab = RootTab.SERVICES) }
          emit("Deployed ${created.name}!")
          refreshDashboard()
        }
        .onFailure { err ->
          _uiState.update { it.copy(isDeploying = false, deployProgress = "") }
          emit("Deploy failed: ${err.message}")
        }
    }
  }

  private fun buildStarterArchive(template: String, port: Int): ByteArray {
    val files =
      when (template) {
        "python-http" ->
          mapOf(
            "main.py" to
              """
              import os
              from http.server import HTTPServer, BaseHTTPRequestHandler
              class Handler(BaseHTTPRequestHandler):
                  def do_GET(self):
                      self.send_response(200)
                      self.send_header('Content-type', 'text/plain')
                      self.end_headers()
                      self.wfile.write(b'Hello from Koyeb Python service!')
              port = int(os.environ.get('PORT', '$port'))
              HTTPServer(('0.0.0.0', port), Handler).serve_forever()
              """.trimIndent().toByteArray(),
            "Procfile" to "web: python3 main.py\n".toByteArray(),
            // The Python buildpack only detects projects that declare dependencies.
            "requirements.txt" to ByteArray(0),
          )
        else ->
          mapOf(
            "package.json" to
              """
              {"name":"koyeb-app","version":"1.0.0","scripts":{"start":"node server.js"}}
              """.trimIndent().toByteArray(),
            "server.js" to
              """
              const http = require('http');
              const port = process.env.PORT || $port;
              http.createServer((req, res) => {
                res.writeHead(200, {'Content-Type': 'text/plain'});
                res.end('Hello from Koyeb Node service!\n');
              }).listen(port, '0.0.0.0', () => console.log('Listening on ' + port));
              """.trimIndent().toByteArray(),
          )
      }
    return TarGzPackager.packSingleFiles(files)
  }

  fun createApp(name: String) =
    runDashboardAction("Create app failed", { "Created app ${it.name}" }) { repository.createApp(it, name) }

  fun deleteApp(appId: String) =
    runDashboardAction("Delete app failed", { "App deleted" }) { repository.deleteApp(it, appId) }

  fun createSecret(name: String, value: String) =
    runDashboardAction("Save secret failed", { "Secret '$name' saved" }) { repository.createSecret(it, name, value) }

  fun updateSecret(id: String, value: String) =
    runDashboardAction("Update secret failed", { "Secret updated" }) { repository.updateSecret(it, id, value) }

  fun deleteSecret(id: String) =
    runDashboardAction("Delete secret failed", { "Secret deleted" }) { repository.deleteSecret(it, id) }

  fun createRegistrySecret(name: String, provider: String, url: String, username: String, password: String) =
    runDashboardAction("Save registry secret failed", { "Registry secret '$name' saved" }) {
      repository.createRegistrySecret(it, name, provider, url, username, password)
    }

  fun pauseApp(appId: String) =
    runDashboardAction("Pause app failed", { "App is pausing" }) { repository.pauseApp(it, appId) }

  fun resumeApp(appId: String) =
    runDashboardAction("Resume app failed", { "App is resuming" }) { repository.resumeApp(it, appId) }

  fun createVolume(name: String, region: String, sizeGb: Long) =
    runDashboardAction("Create volume failed", { "Volume '$name' created" }) {
      repository.createVolume(it, name, region, sizeGb)
    }

  fun deleteVolume(id: String) =
    runDashboardAction("Delete volume failed", { "Volume deleted" }) { repository.deleteVolume(it, id) }

  private var repositoryJob: Job? = null
  private var branchJob: Job? = null

  fun searchRepositories(query: String) {
    val token = currentToken ?: return
    repositoryJob?.cancel()
    repositoryJob =
      viewModelScope.launch {
        _uiState.update { it.copy(git = it.git.copy(isLoading = true, error = null)) }
        delay(300) // wait for typing to pause
        val result = repository.searchRepositories(token, query)
        if (token != currentToken) return@launch
        _uiState.update {
          it.copy(
            git = it.git.copy(
              repositories = result.getOrDefault(emptyList()),
              isLoading = false,
              error = result.exceptionOrNull()?.message,
            )
          )
        }
      }
  }

  fun searchBranches(repositoryId: String, query: String) {
    val token = currentToken ?: return
    branchJob?.cancel()
    branchJob =
      viewModelScope.launch {
        _uiState.update { it.copy(git = it.git.copy(branches = emptyList(), isLoading = true, error = null)) }
        delay(300)
        val result = repository.searchBranches(token, repositoryId, query)
        if (token != currentToken) return@launch
        _uiState.update {
          it.copy(
            git = it.git.copy(
              branches = result.getOrDefault(emptyList()),
              isLoading = false,
              error = result.exceptionOrNull()?.message,
            )
          )
        }
      }
  }

  fun createDomain(name: String, appId: String) =
    runDashboardAction("Add domain failed", { "Domain added" }) { repository.createDomain(it, name, appId) }

  fun refreshDomain(domainId: String) =
    runDashboardAction("Refresh failed", { "Domain status refreshed" }) { repository.refreshDomain(it, domainId) }

  fun deleteDomain(domainId: String) =
    runDashboardAction("Delete domain failed", { "Domain deleted" }) { repository.deleteDomain(it, domainId) }

  private fun <T> runDashboardAction(
    failureMessage: String,
    successMessage: (T) -> String,
    action: suspend (token: String) -> Result<T>,
  ) =
    runAction(failureMessage, action = action) {
      emit(successMessage(it))
      refreshDashboard()
    }

  fun startLogStream(serviceId: String, type: String = "runtime", deploymentId: String? = null) {
    val token = currentToken ?: return
    stopLogStream()
    _logsState.value = LogsUiState(isStreaming = true, logType = type, deploymentId = deploymentId)
    logJob =
      viewModelScope.launch {
        val history = mutableSetOf<Triple<String, String, String>>()
        // Without a start time Koyeb only returns the last 15 minutes, which hides older builds.
        val deployments = _uiState.value.serviceDetail?.deployments.orEmpty()
        val shown = deploymentId?.let { id -> deployments.firstOrNull { it.id == id } }
          ?: deployments.firstOrNull()?.takeIf { type == "build" }
        val since = shown?.createdAt?.takeIf { it.isNotBlank() } ?: hoursAgoIso(24)
        repository.queryHistoricalLogs(token, serviceId, deploymentId, type, limit = 100, start = since).onSuccess { hist ->
          hist.forEach { history.add(Triple(it.timestamp, it.instanceId, it.message)) }
          _logsState.update { it.copy(lines = hist) }
        }
        KoyebLogsClient.tailLogs(token, serviceId, deploymentId, type).collect { ev ->
          when (ev) {
            LogStreamState.Connecting -> _logsState.update { it.copy(isStreaming = true, error = null) }
            LogStreamState.Connected -> _logsState.update { it.copy(isConnected = true, isStreaming = true) }
            is LogStreamState.Line -> {
              val line = ev.entry
              val replayed = line.timestamp.isNotBlank() && Triple(line.timestamp, line.instanceId, line.message) in history
              if (!replayed) {
                _logsState.update { it.copy(lines = (it.lines + line).takeLast(500)) }
              }
            }
            is LogStreamState.Error ->
              _logsState.update { it.copy(isConnected = false, isStreaming = false, error = ev.message) }
            LogStreamState.Closed -> _logsState.update { it.copy(isConnected = false, isStreaming = false) }
          }
        }
      }
  }

  fun stopLogStream() {
    logJob?.cancel()
    logJob = null
    _logsState.update { it.copy(isStreaming = false, isConnected = false) }
  }

  fun clearLogs() {
    _logsState.update { it.copy(lines = emptyList()) }
  }

  fun openConsoleFor(serviceId: String, instanceId: String) {
    selectConsoleTarget(serviceId, instanceId)
    _uiState.update { it.copy(serviceDetail = null, currentTab = RootTab.CONSOLE) }
    connectConsole()
  }

  fun selectConsoleTarget(serviceId: String, instanceId: String) {
    if (_consoleState.value.selectedInstanceId != instanceId) {
      disconnectConsole()
    }
    _consoleState.update { it.copy(selectedServiceId = serviceId, selectedInstanceId = instanceId) }
  }

  fun updateCommandDraft(draft: String) {
    _consoleState.update { it.copy(commandDraft = draft) }
  }

  fun connectConsole(shellPath: String = "/bin/sh") {
    val token = currentToken ?: run {
      emit("Connect a Koyeb account first")
      return
    }
    val instanceId = _consoleState.value.selectedInstanceId ?: run {
      emit("Select a running instance first")
      return
    }
    disconnectConsole()
    appendTerminal("Connecting to instance ${instanceId.take(8)}…", TerminalEntry.Kind.SYSTEM)
    _consoleState.update { it.copy(status = ConsoleStatus.CONNECTING, statusMessage = "Connecting…") }

    consoleJob =
      viewModelScope.launch {
        KoyebExecClient.openInteractiveSession(
          token = token,
          instanceId = instanceId,
          shellCommand = listOf(shellPath),
          onSessionReady = { activeExecSession = it },
        ).collect { ev ->
          when (ev) {
            TerminalEvent.Connecting ->
              _consoleState.update { it.copy(status = ConsoleStatus.CONNECTING, statusMessage = "Handshake…") }
            TerminalEvent.Connected -> {
              _consoleState.update { it.copy(status = ConsoleStatus.CONNECTED, statusMessage = "Live shell") }
              appendTerminal("Session connected ($shellPath).", TerminalEntry.Kind.SYSTEM)
            }
            is TerminalEvent.Stdout -> appendTerminal(ev.text, TerminalEntry.Kind.STDOUT)
            is TerminalEvent.Stderr -> appendTerminal(ev.text, TerminalEntry.Kind.STDERR)
            is TerminalEvent.Exited -> {
              _consoleState.update { it.copy(status = ConsoleStatus.CLOSED, statusMessage = "Exited (${ev.code})") }
              appendTerminal("\n[Process exited with code ${ev.code}]", TerminalEntry.Kind.SYSTEM)
            }
            is TerminalEvent.Error -> {
              _consoleState.update { it.copy(status = ConsoleStatus.ERROR, statusMessage = ev.message) }
              appendTerminal("\n[Error] ${ev.message}", TerminalEntry.Kind.ERROR)
            }
            TerminalEvent.Closed -> {
              _consoleState.update { it.copy(status = ConsoleStatus.CLOSED, statusMessage = "Closed") }
            }
          }
        }
      }
  }

  fun disconnectConsole() {
    activeExecSession?.close()
    activeExecSession = null
    consoleJob?.cancel()
    consoleJob = null
    _consoleState.update { it.copy(status = ConsoleStatus.IDLE, statusMessage = "") }
  }

  fun sendConsoleCommand(commandOverride: String? = null) {
    val cmd = (commandOverride ?: _consoleState.value.commandDraft)
    val accountId = _uiState.value.activeAccount?.id ?: -1L
    if (commandOverride == null) {
      _consoleState.update { it.copy(commandDraft = "") }
    }
    if (accountId > 0 && cmd.isNotBlank()) {
      viewModelScope.launch { repository.recordCommand(accountId, cmd) }
    }

    val session = activeExecSession
    if (session != null && _consoleState.value.status == ConsoleStatus.CONNECTED) {
      appendTerminal("$ $cmd\n", TerminalEntry.Kind.INPUT)
      session.sendInput("$cmd\n")
    } else {
      runOneShotCommand(cmd)
    }
  }

  fun sendInterrupt() {
    activeExecSession?.sendInterrupt()
    appendTerminal("^C\n", TerminalEntry.Kind.SYSTEM)
  }

  fun clearConsole() {
    _consoleState.update { it.copy(lines = emptyList()) }
  }

  fun deleteCommandHistory(id: Long) {
    viewModelScope.launch { repository.deleteCommandHistory(id) }
  }

  private fun runOneShotCommand(command: String) {
    val token = currentToken ?: return
    val instanceId = _consoleState.value.selectedInstanceId ?: run {
      emit("Select a running instance first")
      return
    }
    if (command.isBlank()) return
    appendTerminal("$ $command\n", TerminalEntry.Kind.INPUT)
    viewModelScope.launch {
      val res = KoyebExecClient.execOnce(token, instanceId, listOf("/bin/sh", "-c", command))
      if (res.stdoutText.isNotEmpty()) appendTerminal(res.stdoutText, TerminalEntry.Kind.STDOUT)
      if (res.stderrText.isNotEmpty()) appendTerminal(res.stderrText, TerminalEntry.Kind.STDERR)
      if (res.errorMessage != null) appendTerminal("[Error] ${res.errorMessage}\n", TerminalEntry.Kind.ERROR)
    }
  }

  private fun appendTerminal(text: String, kind: TerminalEntry.Kind) {
    _consoleState.update { state ->
      val next = (state.lines + TerminalEntry(++terminalSeq, text, kind)).takeLast(400)
      state.copy(lines = next)
    }
  }

  fun openFilesFor(serviceId: String, instanceId: String) {
    resetFilesTarget(serviceId, instanceId)
    _uiState.update { it.copy(serviceDetail = null, currentTab = RootTab.FILES) }
  }

  fun selectFilesTarget(serviceId: String, instanceId: String) = resetFilesTarget(serviceId, instanceId)

  private fun resetFilesTarget(serviceId: String, instanceId: String) {
    _filesState.update {
      FilesUiState(selectedServiceId = serviceId, selectedInstanceId = instanceId, sortMode = it.sortMode)
    }
    loadDirectory("/")
  }

  fun setFileSortMode(mode: FileSortMode) {
    _filesState.update { it.copy(sortMode = mode) }
  }

  fun loadDirectory(path: String = _filesState.value.currentPath) {
    val token = currentToken ?: return
    val instanceId = _filesState.value.selectedInstanceId ?: return
    val normalized = RemoteFileManager.normalizePath(path)
    directoryJob?.cancel()
    directoryJob = viewModelScope.launch {
      _filesState.update { it.copy(isLoading = true, error = null, currentPath = normalized) }
      RemoteFileManager
        .listDirectory(token, instanceId, normalized)
        .onSuccess { entries ->
          _filesState.update { it.copy(isLoading = false, entries = entries, currentPath = normalized) }
        }
        .onFailure { err ->
          _filesState.update { it.copy(isLoading = false, error = err.message ?: "Unable to list directory") }
        }
    }
  }

  fun openFile(entry: RemoteFileEntry) {
    val token = currentToken ?: return
    val instanceId = _filesState.value.selectedInstanceId ?: return
    if (entry.isDirectory) {
      loadDirectory(entry.fullPath)
      return
    }
    _filesState.update {
      it.copy(
        editor =
          OpenFileEditorState(
            path = entry.fullPath,
            name = entry.name,
            content = "",
            originalContent = "",
            isLoading = true,
          )
      )
    }
    viewModelScope.launch {
      RemoteFileManager
        .readFileBytes(token, instanceId, entry.fullPath)
        .onSuccess { bytes ->
          val text = decodeUtf8OrNull(bytes)
          updateEditor(entry.fullPath) {
            if (text == null) {
              it.copy(isLoading = false, loadFailed = true, error = "Binary file. Use Download instead.")
            } else {
              it.copy(isLoading = false, content = text, originalContent = text)
            }
          }
        }
        .onFailure { err ->
          updateEditor(entry.fullPath) {
            it.copy(isLoading = false, loadFailed = true, error = err.message ?: "Unable to open file")
          }
        }
    }
  }

  /** Applies [change] only while the editor still shows [path]. */
  private fun updateEditor(path: String, change: (OpenFileEditorState) -> OpenFileEditorState) {
    _filesState.update { state ->
      val editor = state.editor?.takeIf { it.path == path } ?: return@update state
      state.copy(editor = change(editor))
    }
  }

  private fun decodeUtf8OrNull(bytes: ByteArray): String? =
    runCatching { Charsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString() }
      .getOrNull()
      ?.takeIf { '\u0000' !in it }

  fun updateEditorContent(content: String) {
    _filesState.update { it.copy(editor = it.editor?.copy(content = content)) }
  }

  fun closeEditor() {
    _filesState.update { it.copy(editor = null) }
  }

  fun saveEditorFile() {
    val token = currentToken ?: return
    val instanceId = _filesState.value.selectedInstanceId ?: return
    val editor = _filesState.value.editor ?: return
    if (editor.isSaving || editor.isLoading || editor.loadFailed) return
    updateEditor(editor.path) { it.copy(isSaving = true, error = null) }
    viewModelScope.launch {
      RemoteFileManager
        .writeFileBytes(token, instanceId, editor.path, editor.content.toByteArray(Charsets.UTF_8))
        .onSuccess {
          updateEditor(editor.path) { it.copy(isSaving = false, originalContent = editor.content) }
          emit("Saved ${editor.name}")
          loadDirectory(_filesState.value.currentPath)
        }
        .onFailure { err ->
          updateEditor(editor.path) { it.copy(isSaving = false, error = err.message) }
        }
    }
  }

  fun createRemoteFolder(name: String) =
    performFileOp("Creating folder…") { token, instanceId, dir ->
      RemoteFileManager.createDirectory(token, instanceId, RemoteFileManager.joinPath(dir, name))
    }

  fun createRemoteFile(name: String) =
    performFileOp("Creating file…") { token, instanceId, dir ->
      RemoteFileManager.createEmptyFile(token, instanceId, RemoteFileManager.joinPath(dir, name))
    }

  fun deleteRemoteEntry(entry: RemoteFileEntry) =
    performFileOp("Deleting ${entry.name}…") { token, instanceId, _ ->
      RemoteFileManager.deletePath(token, instanceId, entry.fullPath)
    }

  fun renameRemoteEntry(entry: RemoteFileEntry, newName: String) =
    performFileOp("Renaming…") { token, instanceId, dir ->
      val target =
        if (newName.startsWith("/")) newName else RemoteFileManager.joinPath(dir, newName)
      RemoteFileManager.renamePath(token, instanceId, entry.fullPath, target)
    }

  fun chmodRemoteEntry(entry: RemoteFileEntry, octal: String) =
    performFileOp("Updating permissions…") { token, instanceId, _ ->
      RemoteFileManager.chmodPath(token, instanceId, entry.fullPath, octal)
    }

  fun inspectRemoteEntry(entry: RemoteFileEntry) {
    val token = currentToken ?: return
    val instanceId = _filesState.value.selectedInstanceId ?: return
    viewModelScope.launch {
      RemoteFileManager
        .statPath(token, instanceId, entry.fullPath)
        .onSuccess { stat -> _filesState.update { it.copy(inspectedStat = entry.name to stat) } }
        .onFailure { err -> emit("Inspect failed: ${err.message}") }
    }
  }

  fun dismissStatDialog() {
    _filesState.update { it.copy(inspectedStat = null) }
  }

  fun uploadLocalFile(context: Context, uri: android.net.Uri, targetName: String) {
    val token = currentToken ?: return
    val instanceId = _filesState.value.selectedInstanceId ?: return
    val dir = _filesState.value.currentPath
    viewModelScope.launch {
      _filesState.update { it.copy(isBusy = true, busyLabel = "Uploading $targetName…") }
      runCatching {
        val bytes =
          withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.readAtMost(MAX_TRANSFER_BYTES + 1) }
          } ?: error("Could not read selected file")
        require(bytes.size <= MAX_TRANSFER_BYTES) { "File exceeds 2 MB exec upload limit" }
        RemoteFileManager.writeFileBytes(
          token,
          instanceId,
          RemoteFileManager.joinPath(dir, targetName),
          bytes,
        ).getOrThrow()
      }
        .onSuccess {
          emit("Uploaded $targetName")
          reloadIfShowing(dir)
        }
        .onFailure { err -> emit("Upload failed: ${err.message}") }
      _filesState.update { it.copy(isBusy = false, busyLabel = "") }
    }
  }

  fun downloadRemoteFileToUri(context: Context, entry: RemoteFileEntry, destinationUri: android.net.Uri) {
    val token = currentToken ?: return
    val instanceId = _filesState.value.selectedInstanceId ?: return
    viewModelScope.launch {
      _filesState.update { it.copy(isBusy = true, busyLabel = "Downloading ${entry.name}…") }
      RemoteFileManager
        .readFileBytes(token, instanceId, entry.fullPath, maxBytes = MAX_TRANSFER_BYTES)
        .onSuccess { bytes ->
          runCatching {
            withContext(Dispatchers.IO) {
              context.contentResolver.openOutputStream(destinationUri)?.use { it.write(bytes) }
                ?: error("Unable to open destination file")
            }
          }
            .onSuccess { emit("Downloaded ${entry.name}") }
            .onFailure { emit("Save failed: ${it.message}") }
        }
        .onFailure { emit("Download failed: ${it.message}") }
      _filesState.update { it.copy(isBusy = false, busyLabel = "") }
    }
  }

  private fun performFileOp(
    label: String,
    op: suspend (token: String, instanceId: String, currentDir: String) -> Result<Unit>,
  ) {
    val token = currentToken ?: return
    val instanceId = _filesState.value.selectedInstanceId ?: return
    val dir = _filesState.value.currentPath
    viewModelScope.launch {
      _filesState.update { it.copy(isBusy = true, busyLabel = label) }
      op(token, instanceId, dir)
        .onSuccess { reloadIfShowing(dir) }
        .onFailure { err -> emit(err.message ?: "Operation failed") }
      _filesState.update { it.copy(isBusy = false, busyLabel = "") }
    }
  }

  private fun reloadIfShowing(dir: String) {
    if (_filesState.value.currentPath == dir) loadDirectory(dir)
  }

  private fun InputStream.readAtMost(limit: Int): ByteArray {
    val out = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (out.size() < limit) {
      val read = read(buffer, 0, minOf(buffer.size, limit - out.size()))
      if (read < 0) break
      out.write(buffer, 0, read)
    }
    return out.toByteArray()
  }

  private fun emit(message: String) {
    _events.tryEmit(message)
  }

  override fun onCleared() {
    super.onCleared()
    disconnectConsole()
    stopLogStream()
  }
}

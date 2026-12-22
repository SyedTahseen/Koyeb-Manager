package com.example

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.ThemeMode
import com.example.ui.KoyebViewModel
import com.example.ui.RootTab
import com.example.ui.components.AccountSwitcherChip
import com.example.ui.screens.AccountSwitcherSheet
import com.example.ui.screens.AccountsScreen
import com.example.ui.screens.AddAccountDialog
import com.example.ui.screens.ConsoleScreen
import com.example.ui.screens.DeployScreen
import com.example.ui.screens.FilesScreen
import com.example.ui.screens.OnboardingHeroScreen
import com.example.ui.screens.ServiceDetailScreen
import com.example.ui.screens.ServicesScreen
import com.example.ui.theme.KoyebDeckTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val vm: KoyebViewModel = viewModel()
      val prefs by vm.preferences.collectAsStateWithLifecycle()
      val darkTheme =
        when (prefs.themeMode) {
          ThemeMode.DARK -> true
          ThemeMode.LIGHT -> false
          ThemeMode.SYSTEM -> isSystemInDarkTheme()
        }
      KoyebDeckTheme(darkTheme = darkTheme) {
        KoyebDeckApp(vm = vm, darkTheme = darkTheme)
      }
    }
  }
}

private data class NavItem(
  val tab: RootTab,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val navItems =
  listOf(
    NavItem(RootTab.SERVICES, R.string.nav_services, Icons.Rounded.CloudQueue, Icons.Outlined.CloudQueue, "nav_services"),
    NavItem(RootTab.DEPLOY, R.string.nav_deploy, Icons.Rounded.RocketLaunch, Icons.Outlined.RocketLaunch, "nav_deploy"),
    NavItem(RootTab.CONSOLE, R.string.nav_console, Icons.Rounded.Terminal, Icons.Outlined.Terminal, "nav_console"),
    NavItem(RootTab.FILES, R.string.nav_files, Icons.Rounded.Folder, Icons.Outlined.Folder, "nav_files"),
    NavItem(RootTab.ACCOUNTS, R.string.nav_accounts, Icons.Rounded.ManageAccounts, Icons.Outlined.ManageAccounts, "nav_accounts"),
  )

private val bottomItems = navItems.filter { it.tab != RootTab.DEPLOY }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KoyebDeckApp(
  vm: KoyebViewModel,
  darkTheme: Boolean,
) {
  val uiState by vm.uiState.collectAsStateWithLifecycle()
  val logsState by vm.logsState.collectAsStateWithLifecycle()
  val consoleState by vm.consoleState.collectAsStateWithLifecycle()
  val filesState by vm.filesState.collectAsStateWithLifecycle()
  val prefs by vm.preferences.collectAsStateWithLifecycle()
  val history by vm.commandHistory.collectAsStateWithLifecycle()
  val context = LocalContext.current

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(Unit) {
    vm.events.collect { msg -> snackbarHostState.showSnackbar(msg) }
  }

  if (uiState.isLoadingAccounts) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      CircularProgressIndicator()
    }
    return
  }

  if (uiState.activeAccount == null) {
    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
      OnboardingHeroScreen(
        onAddAccount = { vm.showAddAccountDialog(true) },
        modifier = Modifier.padding(innerPadding),
      )
    }
    if (uiState.showAddAccountDialog) {
      AddAccountDialog(
        isLoading = uiState.isAddingAccount,
        errorMessage = uiState.addAccountError,
        onDismiss = { vm.showAddAccountDialog(false) },
        onConfirm = { label, token -> vm.addAccount(label, token) },
      )
    }
    return
  }

  // Full-screen Service Detail destination
  uiState.serviceDetail?.let { detail ->
    ServiceDetailScreen(
      detail = detail,
      logsState = logsState,
      secrets = uiState.secrets,
      onBack = vm::closeServiceDetail,
      onRefresh = { vm.refreshServiceDetail(detail.service.service.id) },
      onRedeploy = { useCache -> vm.redeployService(detail.service.service.id, useCache) },
      onPause = { vm.pauseService(detail.service.service.id) },
      onResume = { vm.resumeService(detail.service.service.id) },
      onDelete = { vm.deleteService(detail.service.service.id) },
      onUpdateDefinition = { def, onDone -> vm.updateServiceDefinition(detail.service.service.id, def, onDone) },
      onCancelDeployment = { depId -> vm.cancelDeployment(detail.service.service.id, depId) },
      onStartLogs = { type, depId -> vm.startLogStream(detail.service.service.id, type, depId) },
      onStopLogs = vm::stopLogStream,
      onClearLogs = vm::clearLogs,
      onOpenConsole = vm::openConsoleFor,
      onOpenFiles = vm::openFilesFor,
    )
    return
  }

  BackHandler(enabled = uiState.currentTab == RootTab.DEPLOY) { vm.selectTab(RootTab.SERVICES) }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 720.dp

    Row(modifier = Modifier.fillMaxSize()) {
      if (useRail) {
        NavigationRail(
          containerColor = MaterialTheme.colorScheme.surface,
          header = {
            Image(
              painter = painterResource(R.drawable.ic_koyebdeck_mark),
              contentDescription = stringResource(R.string.cd_brand_logo),
              modifier =
                Modifier
                  .padding(vertical = 8.dp)
                  .size(36.dp)
                  .clip(RoundedCornerShape(10.dp)),
            )
          },
        ) {
          bottomItems.forEach { item ->
            val selected = uiState.currentTab == item.tab
            NavigationRailItem(
              selected = selected,
              onClick = { vm.selectTab(item.tab) },
              icon = {
                Icon(
                  if (selected) item.selectedIcon else item.unselectedIcon,
                  contentDescription = stringResource(item.labelRes),
                )
              },
              label = { Text(stringResource(item.labelRes)) },
              modifier = Modifier.testTag(item.testTag),
            )
          }
        }
      }

      Scaffold(
        modifier = Modifier.weight(1f).imePadding(),
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
          Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (uiState.currentTab == RootTab.DEPLOY) {
              IconButton(onClick = { vm.selectTab(RootTab.SERVICES) }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.cd_back))
              }
            }
            Text(
              text =
                when (uiState.currentTab) {
                  RootTab.SERVICES -> "Services"
                  RootTab.DEPLOY -> "New service"
                  RootTab.CONSOLE -> "Console"
                  RootTab.FILES -> "Files"
                  RootTab.ACCOUNTS -> "Accounts"
                },
              style = MaterialTheme.typography.headlineSmall,
              modifier = Modifier.weight(1f),
            )
            IconButton(onClick = vm::refreshDashboard, modifier = Modifier.testTag("top_refresh_button")) {
              Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.cd_refresh))
            }
            AccountSwitcherChip(
              label = uiState.activeAccount?.label ?: "Koyeb",
              plan = "",
              onClick = { vm.showAccountSwitcher(true) },
              modifier = Modifier.testTag("top_account_switcher"),
            )
          }
        },
        bottomBar = {
          if (!useRail) BottomNav(current = uiState.currentTab, onSelect = vm::selectTab)
        },
      ) { innerPadding ->
        AnimatedContent(
          targetState = uiState.currentTab,
          transitionSpec = { fadeIn() togetherWith fadeOut() },
          modifier = Modifier.fillMaxSize().padding(innerPadding),
          label = "root_tab_transition",
        ) { tab ->
          when (tab) {
            RootTab.SERVICES ->
              ServicesScreen(
                state = uiState,
                onSearchChange = vm::setSearchQuery,
                onFilterChange = vm::setFilter,
                onRefresh = vm::refreshDashboard,
                onOpenDetail = vm::openServiceDetail,
                onDeployClick = { vm.selectTab(RootTab.DEPLOY) },
                onRedeploy = { id -> vm.redeployService(id) },
                onPause = vm::pauseService,
                onResume = vm::resumeService,
                onDelete = { id -> vm.deleteService(id, closeDetail = false) },
                onOpenConsole = vm::openConsoleFor,
                onOpenFiles = vm::openFilesFor,
              )
            RootTab.DEPLOY ->
              DeployScreen(
                state = uiState,
                defaultRegion = prefs.defaultRegion,
                onDeploy = vm::deployNewService,
              )
            RootTab.CONSOLE ->
              ConsoleScreen(
                services = uiState.services,
                state = consoleState,
                history = history,
                fontSizeSp = prefs.terminalFontSizeSp,
                onSelectTarget = vm::selectConsoleTarget,
                onConnect = vm::connectConsole,
                onDisconnect = vm::disconnectConsole,
                onDraftChange = vm::updateCommandDraft,
                onSendCommand = vm::sendConsoleCommand,
                onSendInterrupt = vm::sendInterrupt,
                onClear = vm::clearConsole,
                onFontSizeChange = vm::setTerminalFontSize,
              )
            RootTab.FILES ->
              FilesScreen(
                services = uiState.services,
                state = filesState,
                showHidden = prefs.showHiddenFiles,
                onToggleHidden = vm::setShowHiddenFiles,
                onSelectTarget = vm::selectFilesTarget,
                onNavigate = vm::loadDirectory,
                onRefresh = { vm.loadDirectory(filesState.currentPath) },
                onSortChange = vm::setFileSortMode,
                onOpenFile = vm::openFile,
                onCreateFolder = vm::createRemoteFolder,
                onCreateFile = vm::createRemoteFile,
                onDelete = vm::deleteRemoteEntry,
                onRename = vm::renameRemoteEntry,
                onChmod = vm::chmodRemoteEntry,
                onInspect = vm::inspectRemoteEntry,
                onDismissStat = vm::dismissStatDialog,
                onUploadUri = { uri, name -> vm.uploadLocalFile(context, uri, name) },
                onDownloadToUri = { entry, uri -> vm.downloadRemoteFileToUri(context, entry, uri) },
                onEditorChange = vm::updateEditorContent,
                onEditorSave = vm::saveEditorFile,
                onEditorClose = vm::closeEditor,
              )
            RootTab.ACCOUNTS ->
              AccountsScreen(
                state = uiState,
                prefs = prefs,
                onAddAccount = { vm.showAddAccountDialog(true) },
                onSwitchAccount = vm::switchAccount,
                onRenameAccount = vm::renameAccount,
                onVerifyAccount = vm::reverifyAccount,
                onDeleteAccount = vm::deleteAccount,
                onCreateApp = vm::createApp,
                onDeleteApp = vm::deleteApp,
                onCreateSecret = vm::createSecret,
                onUpdateSecret = vm::updateSecret,
                onDeleteSecret = vm::deleteSecret,
                onCreateDomain = vm::createDomain,
                onRefreshDomain = vm::refreshDomain,
                onDeleteDomain = vm::deleteDomain,
                onSetThemeMode = vm::setThemeMode,
                onSetTerminalFontSize = vm::setTerminalFontSize,
                onSetShowHiddenFiles = vm::setShowHiddenFiles,
              )
          }
        }
      }
    }
  }

  if (uiState.showAccountSwitcherSheet) {
    AccountSwitcherSheet(
      accounts = uiState.accounts,
      activeAccountId = uiState.activeAccount?.id,
      onSelect = vm::switchAccount,
      onAddAccount = { vm.showAddAccountDialog(true) },
      onDismiss = { vm.showAccountSwitcher(false) },
    )
  }

  if (uiState.showAddAccountDialog) {
    AddAccountDialog(
      isLoading = uiState.isAddingAccount,
      errorMessage = uiState.addAccountError,
      onDismiss = { vm.showAddAccountDialog(false) },
      onConfirm = { label, token -> vm.addAccount(label, token) },
    )
  }
}

@Composable
private fun BottomNav(current: RootTab, onSelect: (RootTab) -> Unit) {
  Column {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    NavigationBar(containerColor = MaterialTheme.colorScheme.background, tonalElevation = 0.dp) {
      bottomItems.forEach { item ->
        val selected = current == item.tab
        NavigationBarItem(
          selected = selected,
          onClick = { onSelect(item.tab) },
          icon = {
            Icon(
              if (selected) item.selectedIcon else item.unselectedIcon,
              contentDescription = stringResource(item.labelRes),
            )
          },
          label = { Text(stringResource(item.labelRes), maxLines = 1) },
          modifier = Modifier.testTag(item.testTag),
          colors =
            NavigationBarItemDefaults.colors(
              indicatorColor = MaterialTheme.colorScheme.surfaceContainerHigh,
              selectedIconColor = MaterialTheme.colorScheme.onSurface,
              selectedTextColor = MaterialTheme.colorScheme.onSurface,
              unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
              unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
      }
    }
  }
}

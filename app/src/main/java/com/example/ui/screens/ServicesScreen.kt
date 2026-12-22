package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.EnrichedService
import com.example.ui.MainUiState
import com.example.ui.components.ConsoleCard
import com.example.ui.components.MonoBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.openUrlInBrowser
import com.example.ui.theme.KoyebThemeExtras
import com.example.ui.theme.SpaceGroteskFontFamily

@Composable
fun ServicesScreen(
  state: MainUiState,
  onSearchChange: (String) -> Unit,
  onFilterChange: (String) -> Unit,
  onRefresh: () -> Unit,
  onOpenDetail: (EnrichedService) -> Unit,
  onDeployClick: () -> Unit,
  onRedeploy: (String) -> Unit,
  onPause: (String) -> Unit,
  onResume: (String) -> Unit,
  onDelete: (String) -> Unit,
  onOpenConsole: (String, String) -> Unit,
  onOpenFiles: (String, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var confirmDeleteService by remember { mutableStateOf<EnrichedService?>(null) }

  val healthyCount = state.services.count { it.service.status.equals("HEALTHY", true) }
  val deployingCount =
    state.services.count { s ->
      val st = s.service.status.uppercase()
      st.contains("STARTING") || st.contains("DEPLOY") || st.contains("RESUM") || st.contains("BUILD")
    }
  val attentionCount =
    state.services.count { s ->
      val st = s.service.status.uppercase()
      st.contains("PAUS") || st.contains("ERROR") || st.contains("DEGRADED") || st.contains("UNHEALTHY")
    }
  val activeRegionsCount = state.services.flatMap { it.regions }.distinct().size

  val filteredServices =
    remember(state.services, state.searchQuery, state.selectedFilter) {
      val q = state.searchQuery.trim().lowercase()
      state.services.filter { item ->
        val matchesQuery =
          q.isEmpty() ||
            item.service.name.lowercase().contains(q) ||
            item.appName.lowercase().contains(q) ||
            item.primaryDomain.lowercase().contains(q) ||
            item.sourceLabel.lowercase().contains(q)
        val st = item.service.status.uppercase()
        val matchesFilter =
          when (state.selectedFilter) {
            "HEALTHY" -> st == "HEALTHY"
            "DEPLOYING" -> st.contains("STARTING") || st.contains("BUILD") || st.contains("DEPLOY") || st.contains("RESUM")
            "PAUSED" -> st.contains("PAUS")
            "ERROR" -> st.contains("ERROR") || st.contains("DEGRADED") || st.contains("UNHEALTHY")
            "WEB" -> item.service.type.equals("WEB", true)
            "WORKER" -> item.service.type.equals("WORKER", true)
            else -> true
          }
        matchesQuery && matchesFilter
      }
    }

  val statusColors = KoyebThemeExtras.status

  LazyColumn(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 104.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    if (state.isRefreshing) {
      item {
        LinearProgressIndicator(
          modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
          color = MaterialTheme.colorScheme.primary,
          trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        )
      }
    }

    // Metrics Strip
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MetricTile("Healthy", healthyCount.toString(), statusColors.healthy, Modifier.weight(1f))
        MetricTile("Deploying", deployingCount.toString(), statusColors.warning, Modifier.weight(1f))
        MetricTile("Paused/Err", attentionCount.toString(), statusColors.error, Modifier.weight(1f))
        MetricTile("Regions", activeRegionsCount.toString(), statusColors.info, Modifier.weight(1f))
      }
    }

    if (!state.dashboardError.isNullOrBlank()) {
      item {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = statusColors.errorContainer,
          border = BorderStroke(1.dp, statusColors.error.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = statusColors.error)
            Text(
              text = state.dashboardError,
              style = MaterialTheme.typography.bodySmall,
              color = statusColors.error,
              modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onRefresh) { Text("Retry") }
          }
        }
      }
    }

    // Search Bar
    item {
      OutlinedTextField(
        value = state.searchQuery,
        onValueChange = onSearchChange,
        placeholder = { Text("Search services, apps, domains, images…") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(20.dp)) },
        trailingIcon = {
          if (state.searchQuery.isNotEmpty()) {
            IconButton(onClick = { onSearchChange("") }) {
              Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear_search))
            }
          }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().testTag("services_search_input"),
      )
    }

    // Filter Chips
    item {
      val filters =
        listOf(
          "ALL" to "All (${state.services.size})",
          "HEALTHY" to "Healthy",
          "DEPLOYING" to "Deploying",
          "PAUSED" to "Paused",
          "ERROR" to "Error",
          "WEB" to "Web",
          "WORKER" to "Worker",
        )
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(filters, key = { it.first }) { (key, label) ->
          FilterChip(
            selected = state.selectedFilter == key,
            onClick = { onFilterChange(key) },
            label = { Text(label) },
          )
        }
      }
    }

    if (filteredServices.isEmpty() && !state.isRefreshing) {
      item {
        ConsoleCard(modifier = Modifier.padding(top = 8.dp)) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Image(
              painter = painterResource(R.drawable.img_empty_services),
              contentDescription = stringResource(R.string.cd_empty_services),
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(160.dp).clip(MaterialTheme.shapes.large),
            )
            Text(
              text = if (state.services.isEmpty()) "No services deployed yet" else "No matching services",
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              text =
                if (state.services.isEmpty()) {
                  "Deploy a Docker container, Git repository, or source archive to any global Koyeb region."
                } else {
                  "Try clearing your search or switching the status filter."
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              if (state.services.isEmpty()) {
                Button(onClick = onDeployClick, modifier = Modifier.testTag("empty_deploy_button")) {
                  Icon(Icons.Rounded.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Deploy First Service")
                }
              } else {
                TextButton(onClick = {
                  onSearchChange("")
                  onFilterChange("ALL")
                }) { Text("Reset Filters") }
              }
            }
          }
        }
      }
    } else {
      items(filteredServices, key = { it.service.id }) { item ->
        ServiceCard(
          item = item,
          onClick = { onOpenDetail(item) },
          onOpenUrl = { item.publicUrl?.let { openUrlInBrowser(context, it) } },
          onRedeploy = { onRedeploy(item.service.id) },
          onPause = { onPause(item.service.id) },
          onResume = { onResume(item.service.id) },
          onDelete = { confirmDeleteService = item },
          onConsole = {
            val inst = item.instances.firstOrNull { it.status.equals("HEALTHY", true) }
              ?: item.instances.firstOrNull()
            if (inst != null) onOpenConsole(item.service.id, inst.id) else onOpenDetail(item)
          },
          onFiles = {
            val inst = item.instances.firstOrNull { it.status.equals("HEALTHY", true) }
              ?: item.instances.firstOrNull()
            if (inst != null) onOpenFiles(item.service.id, inst.id) else onOpenDetail(item)
          },
        )
      }
    }
  }

  confirmDeleteService?.let { svc ->
    AlertDialog(
      onDismissRequest = { confirmDeleteService = null },
      title = { Text("Delete ${svc.service.name}?") },
      text = {
        Text("This permanently deletes the service and stops all running instances in ${svc.appName}.")
      },
      confirmButton = {
        Button(
          onClick = {
            onDelete(svc.service.id)
            confirmDeleteService = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) { Text("Delete") }
      },
      dismissButton = {
        TextButton(onClick = { confirmDeleteService = null }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun MetricTile(
  label: String,
  value: String,
  accent: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, KoyebThemeExtras.status.border.copy(alpha = 0.8f)),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
          modifier = Modifier.size(6.dp).clip(RoundedCornerShape(99.dp)).background(accent),
        )
        Text(
          text = label,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = value,
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun ServiceCard(
  item: EnrichedService,
  onClick: () -> Unit,
  onOpenUrl: () -> Unit,
  onRedeploy: () -> Unit,
  onPause: () -> Unit,
  onResume: () -> Unit,
  onDelete: () -> Unit,
  onConsole: () -> Unit,
  onFiles: () -> Unit,
) {
  var menuExpanded by remember { mutableStateOf(false) }
  val isPaused = item.service.status.uppercase().contains("PAUS")
  val hasInstance = item.instances.isNotEmpty()

  ConsoleCard(
    onClick = onClick,
    modifier = Modifier.testTag("service_card_${item.service.name}"),
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = item.service.name,
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            MonoBadge(
              text = item.service.type.ifBlank { "WEB" },
              containerColor = MaterialTheme.colorScheme.secondaryContainer,
              contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
          Text(
            text = "${item.appName} • ${item.sourceLabel}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Box {
          IconButton(onClick = { menuExpanded = true }) {
            Icon(
              Icons.Rounded.MoreVert,
              contentDescription = stringResource(R.string.cd_more_options),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            DropdownMenuItem(
              text = { Text("Redeploy") },
              leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
              onClick = {
                menuExpanded = false
                onRedeploy()
              },
            )
            if (isPaused) {
              DropdownMenuItem(
                text = { Text("Resume") },
                leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  onResume()
                },
              )
            } else {
              DropdownMenuItem(
                text = { Text("Pause") },
                leadingIcon = { Icon(Icons.Rounded.Pause, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  onPause()
                },
              )
            }
            if (hasInstance) {
              DropdownMenuItem(
                text = { Text("Open Console") },
                leadingIcon = { Icon(Icons.Rounded.Terminal, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  onConsole()
                },
              )
              DropdownMenuItem(
                text = { Text("Manage Files") },
                leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                onClick = {
                  menuExpanded = false
                  onFiles()
                },
              )
            }
            DropdownMenuItem(
              text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
              leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
              onClick = {
                menuExpanded = false
                onDelete()
              },
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        StatusPill(item.service.status)
        Text(
          text = "Updated ${formatRelativeTime(item.service.updatedAt)}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      // Regions, Instance Type, and Public URL bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          MonoBadge(item.instanceType)
          item.regions.take(3).forEach { reg ->
            MonoBadge(reg.uppercase())
          }
          if (item.instances.isNotEmpty()) {
            MonoBadge("${item.instances.size} inst")
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
          if (hasInstance) {
            IconButton(onClick = onConsole) {
              Icon(
                Icons.Rounded.Terminal,
                contentDescription = "Open console",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp),
              )
            }
            IconButton(onClick = onFiles) {
              Icon(
                Icons.Rounded.FolderOpen,
                contentDescription = "Browse files",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(19.dp),
              )
            }
          }
          if (item.publicUrl != null) {
            IconButton(onClick = onOpenUrl) {
              Icon(
                Icons.Rounded.OpenInNew,
                contentDescription = stringResource(R.string.cd_open_url),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      if (item.primaryDomain.isNotBlank()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .background(MaterialTheme.colorScheme.surfaceContainer)
              .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
          Icon(Icons.Rounded.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
          Text(
            text = item.primaryDomain,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

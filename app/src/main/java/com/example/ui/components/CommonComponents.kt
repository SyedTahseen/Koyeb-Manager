package com.example.ui.components

import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import com.example.R
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KoyebThemeExtras
import java.time.Instant
import java.time.Duration

@Composable
fun StatusPill(
  rawStatus: String,
  modifier: Modifier = Modifier,
) {
  val statusColors = KoyebThemeExtras.status
  val normalized = rawStatus.uppercase().ifBlank { "UNKNOWN" }
  val color =
    when {
      normalized.contains("HEALTHY") && !normalized.contains("UNHEALTHY") || normalized == "ACTIVE" || normalized == "COMPLETED" -> statusColors.healthy
      normalized.contains("STARTING") || normalized.contains("BUILDING") || normalized.contains("PROVISIONING") ||
        normalized.contains("DEPLOYING") || normalized.contains("PENDING") || normalized.contains("RESUMING") ||
        normalized.contains("REVALIDATING") -> statusColors.warning
      normalized.contains("ERROR") || normalized.contains("FAIL") || normalized.contains("DEGRADED") ||
        normalized.contains("UNHEALTHY") -> statusColors.error
      else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
  val label = normalized.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }

  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
    Text(
      text = label,
      color = MaterialTheme.colorScheme.onSurface,
      style = MaterialTheme.typography.bodySmall,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun MonoBadge(
  text: String,
  modifier: Modifier = Modifier,
  containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
  contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
  Box(
    modifier =
      modifier
        .clip(RoundedCornerShape(6.dp))
        .background(containerColor)
        .border(1.dp, KoyebThemeExtras.status.border.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
        .padding(horizontal = 7.dp, vertical = 3.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = text,
      color = contentColor,
      style = MaterialTheme.typography.labelSmall,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}

@Composable
fun ConsoleCard(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  content: @Composable () -> Unit,
) {
  val border = BorderStroke(1.dp, KoyebThemeExtras.status.border.copy(alpha = 0.85f))
  val shape = MaterialTheme.shapes.large
  if (onClick != null) {
    Surface(
      onClick = onClick,
      modifier = modifier.fillMaxWidth(),
      shape = shape,
      color = MaterialTheme.colorScheme.surface,
      border = border,
      tonalElevation = 0.dp,
    ) {
      content()
    }
  } else {
    Surface(
      modifier = modifier.fillMaxWidth(),
      shape = shape,
      color = MaterialTheme.colorScheme.surface,
      border = border,
      tonalElevation = 0.dp,
    ) {
      content()
    }
  }
}

@Composable
fun AccountSwitcherChip(
  label: String,
  plan: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    onClick = onClick,
    modifier = modifier,
    shape = RoundedCornerShape(999.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
  ) {
    Row(
      modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = 110.dp),
      )
      Icon(
        imageVector = Icons.Rounded.ExpandMore,
        contentDescription = stringResource(R.string.cd_account_switcher),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@Composable
fun SectionHeader(
  title: String,
  subtitle: String? = null,
  modifier: Modifier = Modifier,
  trailing: @Composable (() -> Unit)? = null,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
      )
      if (!subtitle.isNullOrBlank()) {
        Spacer(Modifier.height(2.dp))
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    if (trailing != null) {
      Spacer(Modifier.width(8.dp))
      trailing()
    }
  }
}

fun copyToClipboard(context: Context, label: String, text: String) {
  val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
  cb.setPrimaryClip(ClipData.newPlainText(label, text))
  Toast.makeText(context, "Copied $label", Toast.LENGTH_SHORT).show()
}

fun openUrlInBrowser(context: Context, url: String) {
  runCatching {
    val uri = Uri.parse(url)
    if (uri.scheme == "https" || uri.scheme == "http") {
      context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    }
  }.onFailure {
    Toast.makeText(context, "Cannot open URL", Toast.LENGTH_SHORT).show()
  }
}

fun formatRelativeTime(isoTimestamp: String): String {
  if (isoTimestamp.isBlank()) return "—"
  return runCatching {
    val instant = Instant.parse(isoTimestamp)
    val duration = Duration.between(instant, Instant.now())
    val secs = duration.seconds.coerceAtLeast(0)
    when {
      secs < 60 -> "${secs}s ago"
      secs < 3600 -> "${secs / 60}m ago"
      secs < 86400 -> "${secs / 3600}h ago"
      else -> "${secs / 86400}d ago"
    }
  }.getOrDefault(isoTimestamp.take(10))
}

fun formatShortId(id: String): String = if (id.length > 8) id.take(8) else id

@Composable
fun UsageRow(label: String, value: String, fraction: Float?, modifier: Modifier = Modifier) {
  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
      Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
    LinearProgressIndicator(
      progress = { (fraction ?: 0f).coerceIn(0f, 1f) },
      modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
      color = MaterialTheme.colorScheme.onSurface,
      trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
      gapSize = 0.dp,
      drawStopIndicator = {},
    )
  }
}

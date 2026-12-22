package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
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
  val (fg, bg, shouldPulse) =
    when {
      normalized.contains("HEALTHY") || normalized == "ACTIVE" || normalized == "COMPLETED" ->
        Triple(statusColors.healthy, statusColors.healthyContainer, normalized == "HEALTHY")
      normalized.contains("STARTING") || normalized.contains("BUILDING") ||
        normalized.contains("PROVISIONING") || normalized.contains("DEPLOYING") ||
        normalized.contains("PENDING") || normalized.contains("RESUMING") ||
        normalized.contains("REVALIDATING") ->
        Triple(statusColors.warning, statusColors.warningContainer, true)
      normalized.contains("PAUS") || normalized.contains("SLEEP") || normalized.contains("CANCEL") ->
        Triple(statusColors.info, statusColors.infoContainer, false)
      normalized.contains("ERROR") || normalized.contains("FAIL") ||
        normalized.contains("DEGRADED") || normalized.contains("UNHEALTHY") ->
        Triple(statusColors.error, statusColors.errorContainer, false)
      else -> Triple(MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceContainerHigh, false)
    }

  val animatedBg by animateColorAsState(bg, label = "status_bg")
  val pulseAlpha =
    if (shouldPulse) {
      val transition = rememberInfiniteTransition(label = "pulse")
      transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulse_alpha",
      ).value
    } else 1f

  val displayLabel = normalized.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }

  Row(
    modifier =
      modifier
        .clip(RoundedCornerShape(999.dp))
        .background(animatedBg)
        .border(1.dp, fg.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
        .padding(horizontal = 9.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(6.dp)
          .alpha(pulseAlpha)
          .clip(CircleShape)
          .background(fg),
    )
    Text(
      text = displayLabel,
      color = fg,
      fontSize = 11.sp,
      fontWeight = FontWeight.SemiBold,
      fontFamily = JetBrainsMonoFontFamily,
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
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    border = BorderStroke(1.dp, KoyebThemeExtras.status.border),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.AccountCircle,
        contentDescription = stringResource(R.string.cd_account_switcher),
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
      )
      Column(modifier = Modifier.weight(1f, fill = false)) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (plan.isNotBlank()) {
        MonoBadge(
          text = plan.uppercase().take(8),
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        )
      }
      Icon(
        imageVector = Icons.Rounded.ExpandMore,
        contentDescription = null,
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
fun UsageStat(label: String, value: String, sub: String, dot: Color, modifier: Modifier = Modifier) {
  Column(modifier = modifier) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Box(Modifier.size(8.dp).background(dot, CircleShape))
      Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(value, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
fun ResourceRing(fraction: Float?, label: String, modifier: Modifier = Modifier) {
  val track = MaterialTheme.colorScheme.surfaceContainerHigh
  val a = MaterialTheme.colorScheme.primary
  val b = MaterialTheme.colorScheme.secondary
  Box(modifier = modifier.size(190.dp), contentAlignment = Alignment.Center) {
    Canvas(Modifier.fillMaxSize().padding(12.dp)) {
      val stroke = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Round)
      drawArc(track, 0f, 360f, false, style = stroke)
      if (fraction != null) {
        drawArc(Brush.linearGradient(listOf(a, b), Offset(size.width, 0f), Offset(0f, size.height)), -90f, 360f * fraction.coerceIn(0f, 1f), false, style = stroke)
      }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(if (fraction != null) "${(fraction * 100).toInt()}%" else "—", fontSize = 36.sp, fontWeight = FontWeight.Bold)
      Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

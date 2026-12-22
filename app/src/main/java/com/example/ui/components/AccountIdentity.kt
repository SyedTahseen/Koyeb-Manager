package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.AccountEntity
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun RowScope.AccountIdentity(account: AccountEntity, active: Boolean, avatarSize: Dp) {
  Box(
    modifier =
      Modifier
        .size(avatarSize)
        .clip(CircleShape)
        .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = account.label.take(2).uppercase(),
      fontWeight = FontWeight.Bold,
      fontFamily = JetBrainsMonoFontFamily,
      color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
    )
  }
  Column(modifier = Modifier.weight(1f)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      Text(account.label, style = MaterialTheme.typography.titleMedium)
      if (account.orgPlan.isNotBlank()) MonoBadge(account.orgPlan.uppercase())
    }
    Text(
      text = listOf(account.orgName, account.tokenHint).filter { it.isNotBlank() }.joinToString(" • "),
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
  if (active) {
    Icon(Icons.Rounded.CheckCircle, contentDescription = "Active account", tint = MaterialTheme.colorScheme.primary)
  }
}

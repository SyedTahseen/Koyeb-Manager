package com.example.ui.screens

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AccountEntity
import com.example.ui.components.MonoBadge
import com.example.ui.components.openUrlInBrowser
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KoyebThemeExtras

@Composable
fun OnboardingHeroScreen(
  onAddAccount: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  Column(
    modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal = 28.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier = Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh),
      contentAlignment = Alignment.Center,
    ) {
      Icon(Icons.Rounded.CloudDone, contentDescription = stringResource(R.string.cd_brand_logo), tint = MaterialTheme.colorScheme.onSurface)
    }
    Spacer(Modifier.height(24.dp))
    Text("KoyebDeck", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onBackground)
    Spacer(Modifier.height(8.dp))
    Text(
      text = stringResource(R.string.empty_accounts_subtitle),
      style = MaterialTheme.typography.bodyLarge,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(32.dp))
    Button(
      onClick = onAddAccount,
      modifier = Modifier.fillMaxWidth().height(52.dp).testTag("onboarding_add_account_button"),
    ) { Text("Connect API token", style = MaterialTheme.typography.titleMedium) }
    TextButton(onClick = { openUrlInBrowser(context, "https://app.koyeb.com/account/api") }) { Text("Get a token from Koyeb") }
    Spacer(Modifier.height(16.dp))
    Text(
      text = stringResource(R.string.security_note),
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}

fun OnboardingHeroScreen(
  onAddAccount: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  Column(
    modifier =
      modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .verticalScroll(rememberScrollState()),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .height(270.dp),
    ) {
      Image(
        painter = painterResource(R.drawable.img_cloud_hero),
        contentDescription = stringResource(R.string.cd_hero_banner),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                0f to Color.Transparent,
                0.55f to MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
                1f to MaterialTheme.colorScheme.background,
              )
            ),
      )
      Row(
        modifier =
          Modifier
            .align(Alignment.BottomStart)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Image(
          painter = painterResource(R.drawable.ic_koyebdeck_mark),
          contentDescription = stringResource(R.string.cd_brand_logo),
          modifier =
            Modifier
              .size(52.dp)
              .clip(RoundedCornerShape(14.dp))
              .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
        )
        Column {
          Text(
            text = "KoyebDeck",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = "Cloud Control Console",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = stringResource(R.string.empty_accounts_title),
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = stringResource(R.string.empty_accounts_subtitle),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FeatureHighlightRow(
          icon = Icons.Rounded.CloudDone,
          title = "Multi-Account Fleet Control",
          description = "Switch organizations instantly, pause, resume, scale, and redeploy.",
        )
        FeatureHighlightRow(
          icon = Icons.Rounded.RocketLaunch,
          title = "Deploy Docker, Git & Archives",
          description = "Ship services across global edge regions with env vars & secrets.",
        )
        FeatureHighlightRow(
          icon = Icons.Rounded.Terminal,
          title = "Live Console & Streaming Logs",
          description = "Run commands via WebSocket exec and tail build/runtime logs.",
        )
        FeatureHighlightRow(
          icon = Icons.Rounded.FolderOpen,
          title = "Full Remote File Manager",
          description = "Browse, edit, upload, download, rename, chmod, and delete files.",
        )
      }

      Spacer(Modifier.height(4.dp))

      Button(
        onClick = onAddAccount,
        modifier =
          Modifier
            .fillMaxWidth()
            .height(54.dp)
            .testTag("onboarding_add_account_button"),
        shape = MaterialTheme.shapes.medium,
      ) {
        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Connect Koyeb API Token", style = MaterialTheme.typography.titleMedium)
      }

      OutlinedButton(
        onClick = { openUrlInBrowser(context, "https://app.koyeb.com/account/api") },
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = MaterialTheme.shapes.medium,
      ) {
        Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text("Open Koyeb API Settings")
      }

      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, KoyebThemeExtras.status.border),
      ) {
        Row(
          modifier = Modifier.padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            Icons.Rounded.Lock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = stringResource(R.string.security_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      Spacer(Modifier.height(24.dp))
    }
  }
}

@Composable
private fun FeatureHighlightRow(
  icon: ImageVector,
  title: String,
  description: String,
) {
  Row(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(MaterialTheme.shapes.medium)
        .background(MaterialTheme.colorScheme.surface)
        .border(1.dp, KoyebThemeExtras.status.border.copy(alpha = 0.7f), MaterialTheme.shapes.medium)
        .padding(12.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Box(
      modifier =
        Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(MaterialTheme.colorScheme.primaryContainer),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp),
      )
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
      Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
fun AddAccountDialog(
  isLoading: Boolean,
  errorMessage: String?,
  onDismiss: () -> Unit,
  onConfirm: (label: String, token: String) -> Unit,
) {
  var label by remember { mutableStateOf("") }
  var token by remember { mutableStateOf("") }
  var showToken by remember { mutableStateOf(false) }
  val clipboard = LocalClipboardManager.current
  val context = LocalContext.current

  AlertDialog(
    onDismissRequest = { if (!isLoading) onDismiss() },
    title = {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.Key, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text("Add Koyeb Account")
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          "Your token is verified against Koyeb's API and encrypted locally with Android Keystore.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = label,
          onValueChange = { label = it },
          label = { Text("Account label (optional)") },
          placeholder = { Text("Production, Personal, Staging…") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("account_label_input"),
        )
        OutlinedTextField(
          value = token,
          onValueChange = { token = it },
          label = { Text("Koyeb API Token") },
          placeholder = { Text("Paste bearer token…") },
          singleLine = true,
          visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            Row {
              IconButton(
                onClick = {
                  clipboard.getText()?.text?.let { token = it.trim() }
                },
              ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste token", modifier = Modifier.size(18.dp))
              }
              IconButton(onClick = { showToken = !showToken }) {
                Icon(
                  if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                  contentDescription = stringResource(R.string.cd_toggle_visibility),
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          },
          modifier = Modifier.fillMaxWidth().testTag("account_token_input"),
        )
        TextButton(
          onClick = { openUrlInBrowser(context, "https://app.koyeb.com/account/api") },
          modifier = Modifier.align(Alignment.Start),
        ) {
          Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
          Spacer(Modifier.width(6.dp))
          Text("Create token on Koyeb")
        }
        if (!errorMessage.isNullOrBlank()) {
          Surface(
            color = KoyebThemeExtras.status.errorContainer,
            shape = MaterialTheme.shapes.small,
          ) {
            Text(
              text = errorMessage,
              style = MaterialTheme.typography.bodySmall,
              color = KoyebThemeExtras.status.error,
              modifier = Modifier.padding(10.dp),
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(label, token) },
        enabled = !isLoading && token.trim().length >= 10,
        modifier = Modifier.testTag("verify_add_account_button"),
      ) {
        if (isLoading) {
          CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
          Spacer(Modifier.width(8.dp))
        }
        Text(if (isLoading) "Verifying…" else "Connect")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, enabled = !isLoading) { Text("Cancel") }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSwitcherSheet(
  accounts: List<AccountEntity>,
  activeAccountId: Long?,
  onSelect: (Long) -> Unit,
  onAddAccount: () -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text("Switch Koyeb Account", style = MaterialTheme.typography.titleLarge)
      Text(
        "${accounts.size} saved workspace${if (accounts.size == 1) "" else "s"}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(4.dp))
      accounts.forEach { acc ->
        val selected = acc.id == activeAccountId
        Surface(
          onClick = { onSelect(acc.id) },
          modifier = Modifier.fillMaxWidth(),
          shape = MaterialTheme.shapes.medium,
          color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surfaceContainer,
          border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else KoyebThemeExtras.status.border),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier =
                Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = acc.label.take(2).uppercase(),
                fontWeight = FontWeight.Bold,
                fontFamily = JetBrainsMonoFontFamily,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(acc.label, style = MaterialTheme.typography.titleMedium)
                if (acc.orgPlan.isNotBlank()) MonoBadge(acc.orgPlan.uppercase())
              }
              Text(
                text = listOf(acc.orgName, acc.tokenHint).filter { it.isNotBlank() }.joinToString(" • "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (selected) {
              Icon(Icons.Rounded.CheckCircle, contentDescription = "Active", tint = MaterialTheme.colorScheme.primary)
            }
          }
        }
      }
      Spacer(Modifier.height(4.dp))
      Button(
        onClick = {
          onDismiss()
          onAddAccount()
        },
        modifier = Modifier.fillMaxWidth().height(50.dp),
        shape = MaterialTheme.shapes.medium,
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("Add Another Koyeb Account")
      }
    }
  }
}

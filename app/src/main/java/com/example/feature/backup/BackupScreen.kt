package com.example.feature.backup

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.component.OceanCard
import com.example.core.designsystem.component.OceanSectionHeader
import com.example.core.designsystem.component.SkyplusInlineMessage
import com.example.core.designsystem.component.SkyplusMessageTone
import com.example.core.designsystem.component.SkyplusPrimaryButton
import com.example.core.designsystem.motion.skyplusEnter
import com.example.core.designsystem.theme.OceanSpacing
import com.example.core.designsystem.theme.OceanTheme

/**
 * Backup and restore.
 *
 * The passphrase is the point of this screen. It is the only part of the backup that can leave the
 * phone, so the screen says plainly: write it down, because the app cannot recover it for you if
 * this phone is lost. Everything else here is a timestamp and a button.
 */
@Composable
fun BackupScreen(
  viewModel: BackupViewModel,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  BackHandler(onBack = onNavigateBack)

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("backup_screen")
        .verticalScroll(rememberScrollState())
        .padding(horizontal = OceanSpacing.md, vertical = OceanSpacing.sm)
        .widthIn(max = 720.dp),
    verticalArrangement = Arrangement.spacedBy(OceanSpacing.sm),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(
        onClick = onNavigateBack,
        modifier = Modifier.testTag("backup_back_button"),
      ) {
        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
      }
      OceanSectionHeader(
        title = "Backup",
        subtitle = "Encrypted, and written once a day without asking.",
        modifier = Modifier.weight(1f),
      )
    }

    state.message?.let { message ->
      SkyplusInlineMessage(
        text = message,
        tone = SkyplusMessageTone.INFO,
        action = { SkyplusPrimaryButton(text = "Dismiss", onClick = viewModel::dismissMessage) },
      )
    }

    OceanCard(modifier = Modifier.skyplusEnter(0)) {
      Column {
        Text(
          text = "Your backup passphrase",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(OceanSpacing.xs))
        Text(
          text = state.passphrase,
          style = MaterialTheme.typography.titleMedium,
          fontFamily = FontFamily.Monospace,
          fontWeight = FontWeight.Bold,
          color = OceanTheme.colors.info,
          modifier = Modifier.testTag("backup_passphrase"),
        )
        Spacer(modifier = Modifier.height(OceanSpacing.xs))
        Text(
          text =
            "Write this down and keep it somewhere other than this phone. The backup file is " +
              "useless without it, and if this phone is lost the app cannot recover it for you — " +
              "the key that protects it stays on the device by design.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(OceanSpacing.xs))
        if (!state.confirmedSaved) {
          SkyplusPrimaryButton(
            text = "I have saved it",
            onClick = viewModel::confirmSaved,
            modifier = Modifier.testTag("backup_confirm_saved"),
          )
        } else {
          Text(
            text = "Saved — thank you.",
            style = MaterialTheme.typography.bodySmall,
            color = OceanTheme.colors.positive,
          )
        }
      }
    }

    OceanCard(modifier = Modifier.skyplusEnter(1)) {
      Column {
        Text(
          text = "Last backup",
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(OceanSpacing.xxs))
        Text(
          text = state.lastBackupText ?: "Not yet — the first one runs within a day",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.testTag("backup_last_time"),
        )
        state.lastBackupSizeText?.let { size ->
          Text(
            text = size,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(modifier = Modifier.height(OceanSpacing.xs))
        SkyplusPrimaryButton(
          text = "Back up now",
          onClick = viewModel::backUpNow,
          modifier = Modifier.testTag("backup_now_button"),
        )
        Spacer(modifier = Modifier.height(OceanSpacing.xxs))
        Text(
          text =
            "The daily backup runs by itself and writes nothing on a day you did not use the app.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    Spacer(modifier = Modifier.height(OceanSpacing.lg))
  }
}

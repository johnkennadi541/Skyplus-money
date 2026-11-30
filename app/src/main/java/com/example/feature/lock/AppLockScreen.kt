package com.example.feature.lock

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.theme.OceanSpacing

/**
 * Shown instead of the app when a signed-in session is locked behind the device biometric.
 *
 * It offers one action on purpose. There is no "skip" and no PIN field: the only way in is the
 * system prompt, and the only other option is to leave the app.
 */
@Composable
fun AppLockScreen(
  onUnlock: () -> Unit,
  errorMessage: String? = null,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.fillMaxSize().testTag("app_lock_screen"),
    color = MaterialTheme.colorScheme.background,
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(OceanSpacing.lg).widthIn(max = 480.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Image(
        painter = painterResource(id = R.drawable.skyplus_money_icon_1795025038411),
        contentDescription = stringResource(R.string.cd_brand_emblem),
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)),
      )
      Spacer(modifier = Modifier.height(OceanSpacing.md))
      Text(
        text = stringResource(R.string.app_name),
        style = MaterialTheme.typography.headlineSmall,
        color = MaterialTheme.colorScheme.onBackground,
        textAlign = TextAlign.Center,
      )
      Spacer(modifier = Modifier.height(OceanSpacing.xs))
      Text(
        text = "Locked. Unlock to continue.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (errorMessage != null) {
        Spacer(modifier = Modifier.height(OceanSpacing.sm))
        Text(
          text = errorMessage,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("app_lock_error"),
        )
      }
      Spacer(modifier = Modifier.height(OceanSpacing.lg))
      Button(
        onClick = onUnlock,
        modifier =
          Modifier.fillMaxWidth().height(52.dp).minimumInteractiveComponentSize().testTag("app_lock_unlock_button"),
      ) {
        Text("Unlock")
      }
    }
  }
}

package com.example.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.core.designsystem.theme.OceanNumericStyle
import com.example.core.designsystem.theme.OceanSpacing
import com.example.core.designsystem.theme.OceanTheme
import com.example.core.designsystem.theme.SkyplusOceanTheme
import com.example.domain.model.ThemePreference

/**
 * Compose previews for the design system itself.
 *
 * These exist so a component can be looked at without building and installing an APK. The project
 * had zero previews, which meant every visual change needed a device. Keep them free of domain
 * models and ViewModels so they render instantly and never break when a screen changes.
 *
 * Add a preview when you add a component. A component with no preview is a component nobody can
 * review in isolation.
 */

@Composable
private fun DesignSystemGallery() {
  Column(
    modifier = Modifier.fillMaxWidth().padding(OceanSpacing.md),
    verticalArrangement = Arrangement.spacedBy(OceanSpacing.md),
  ) {
    OceanSectionHeader(title = "Overview", subtitle = "This month · INR")

    OceanCard {
      Text(
        text = "Total balance",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(text = "₹1,42,300.00", style = OceanNumericStyle)
      Spacer(modifier = Modifier.height(OceanSpacing.xs))
      Text(
        text = "+₹42,000.00 this month",
        style = MaterialTheme.typography.bodySmall,
        color = OceanTheme.colors.positive,
      )
    }

    OceanCard {
      Text(
        text = "Status badges",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(OceanSpacing.xs))
      Row(horizontalArrangement = Arrangement.spacedBy(OceanSpacing.xs)) {
        OceanStatusBadge(text = "Completed", tone = BadgeTone.POSITIVE)
        OceanStatusBadge(text = "Pending", tone = BadgeTone.WARNING)
        OceanStatusBadge(text = "Failed", tone = BadgeTone.NEGATIVE)
        OceanStatusBadge(text = "Info", tone = BadgeTone.INFO)
        OceanStatusBadge(text = "Accent", tone = BadgeTone.GOLD)
      }
    }

    OceanCard {
      Text(
        text = "Buttons",
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Spacer(modifier = Modifier.height(OceanSpacing.xs))
      SkyplusPrimaryButton(text = "Primary action", onClick = {})
      Spacer(modifier = Modifier.height(OceanSpacing.xs))
      SkyplusDestructiveButton(text = "Delete", onClick = {})
    }
  }
}

@Preview(name = "Design system — light", showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun DesignSystemLightPreview() {
  SkyplusOceanTheme(themePreference = ThemePreference.LIGHT) { DesignSystemGallery() }
}

@Preview(name = "Design system — dark", showBackground = true, widthDp = 360, heightDp = 720)
@Composable
private fun DesignSystemDarkPreview() {
  SkyplusOceanTheme(themePreference = ThemePreference.DARK) { DesignSystemGallery() }
}

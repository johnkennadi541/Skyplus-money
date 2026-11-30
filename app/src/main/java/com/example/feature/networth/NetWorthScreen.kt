package com.example.feature.networth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.component.OceanCard
import com.example.core.designsystem.component.OceanSectionHeader
import com.example.core.designsystem.component.SkyplusInlineMessage
import com.example.core.designsystem.component.SkyplusMessageTone
import com.example.core.designsystem.component.SkyplusSkeletonCard
import com.example.core.designsystem.motion.skyplusEnter
import com.example.core.designsystem.theme.OceanSpacing
import com.example.core.designsystem.theme.OceanTheme
import com.example.domain.model.Money
import com.example.domain.model.NetWorthSnapshot
import com.example.domain.usecase.FormatMoneyUseCase

/**
 * The net worth line.
 *
 * One point per month, drawn from stored snapshots. There is no interpolation and no projection:
 * the line shows what was recorded and stops, because a trend that invents its own future is a
 * sales chart, not a financial one.
 */
@Composable
fun NetWorthScreen(
  viewModel: NetWorthViewModel,
  onNavigateBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val state by viewModel.uiState.collectAsStateWithLifecycle()
  BackHandler(onBack = onNavigateBack)

  val formatter = remember { FormatMoneyUseCase() }
  fun money(minor: Long) =
    runCatching { formatter.format(Money.fromMinorUnits(minor, state.currencyCode)) }.getOrDefault("—")

  Column(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("net_worth_screen")
        .verticalScroll(rememberScrollState())
        .padding(horizontal = OceanSpacing.md, vertical = OceanSpacing.sm)
        .widthIn(max = 720.dp),
    verticalArrangement = Arrangement.spacedBy(OceanSpacing.sm),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(
        onClick = onNavigateBack,
        modifier = Modifier.testTag("net_worth_back_button"),
      ) {
        Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
      }
      OceanSectionHeader(
        title = "Net worth",
        subtitle = "What you own minus what you owe, month by month.",
        modifier = Modifier.weight(1f),
      )
    }

    state.message?.let { message ->
      SkyplusInlineMessage(
        text = message,
        tone = SkyplusMessageTone.WARNING,
        action = {
          com.example.core.designsystem.component.SkyplusPrimaryButton(
            text = "Dismiss",
            onClick = viewModel::dismissMessage,
          )
        },
      )
    }

    when {
      state.isLoading -> SkyplusSkeletonCard()
      state.snapshots.isEmpty() -> {
        OceanCard(modifier = Modifier.skyplusEnter(0)) {
          Text(
            text = "Your first point is being recorded",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.height(OceanSpacing.xxs))
          Text(
            text =
              "The line starts from this month. A month is only recorded once, so the past stays " +
                "what it was — no rewriting history when an account is closed.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      else -> {
        val latest = state.latest
        val change = state.changeMinor

        OceanCard(modifier = Modifier.skyplusEnter(0)) {
          Column {
            Text(
              text = "Today",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = money(latest?.netWorthMinor ?: 0L),
              style = MaterialTheme.typography.headlineSmall,
              color =
                if ((latest?.netWorthMinor ?: 0L) >= 0L) OceanTheme.colors.positive
                else OceanTheme.colors.negative,
              modifier = Modifier.testTag("net_worth_current_value"),
            )
            if (change != null) {
              Spacer(modifier = Modifier.height(OceanSpacing.xxs))
              val up = change >= 0L
              Text(
                text =
                  "${if (up) "Up" else "Down"} ${money(kotlin.math.abs(change))} since " +
                    (state.previous?.monthKey ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = if (up) OceanTheme.colors.positive else OceanTheme.colors.negative,
                modifier = Modifier.testTag("net_worth_change"),
              )
            }
            Spacer(modifier = Modifier.height(OceanSpacing.xs))
            Text(
              text =
                "Assets ${money(latest?.assetsMinor ?: 0L)} · " +
                  "Liabilities ${money(latest?.liabilitiesMinor ?: 0L)}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (state.snapshots.size >= 2) {
          OceanCard(modifier = Modifier.skyplusEnter(1)) {
            Column {
              Text(
                text = "History",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Spacer(modifier = Modifier.height(OceanSpacing.xs))
              NetWorthLine(
                snapshots = state.snapshots,
                lineColor = OceanTheme.colors.positive,
                gridColor = OceanTheme.colors.cardBorder,
                modifier = Modifier.fillMaxWidth().height(160.dp).testTag("net_worth_chart"),
              )
              Spacer(modifier = Modifier.height(OceanSpacing.xxs))
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = state.snapshots.first().monthKey,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                  text = state.snapshots.last().monthKey,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(OceanSpacing.lg))
  }
}

/**
 * Draws the line.
 *
 * A single point is drawn as a dot rather than a line, because a one-point line is a lie about
 * having a trend. Values are scaled between the minimum and maximum recorded, with a floor of 1 so
 * a flat line does not divide by zero.
 */
@Composable
private fun NetWorthLine(
  snapshots: List<NetWorthSnapshot>,
  lineColor: androidx.compose.ui.graphics.Color,
  gridColor: androidx.compose.ui.graphics.Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    if (snapshots.isEmpty()) return@Canvas

    val values = snapshots.map { it.netWorthMinor.toFloat() }
    val minValue = values.min()
    val maxValue = values.max()
    val span = (maxValue - minValue).takeIf { it > 0f } ?: 1f
    val padX = 8.dp.toPx()
    val padY = 12.dp.toPx()
    val plotW = (size.width - padX * 2f).coerceAtLeast(1f)
    val plotH = (size.height - padY * 2f).coerceAtLeast(1f)

    // Three faint grid lines, so the eye has something to measure against.
    for (i in 0..2) {
      val y = padY + plotH * (i / 2f)
      drawLine(
        color = gridColor.copy(alpha = 0.4f),
        start = Offset(padX, y),
        end = Offset(padX + plotW, y),
        strokeWidth = 1.dp.toPx(),
      )
    }

    fun pointFor(index: Int): Offset {
      val x =
        if (snapshots.size == 1) padX + plotW / 2f
        else padX + plotW * (index.toFloat() / (snapshots.size - 1).toFloat())
      val normalised = (values[index] - minValue) / span
      // Higher value means a higher point, so y is inverted.
      val y = padY + plotH * (1f - normalised)
      return Offset(x, y)
    }

    if (snapshots.size == 1) {
      drawCircle(color = lineColor, radius = 4.dp.toPx(), center = pointFor(0))
    } else {
      val path = Path()
      val first = pointFor(0)
      path.moveTo(first.x, first.y)
      for (i in 1 until snapshots.size) {
        val p = pointFor(i)
        path.lineTo(p.x, p.y)
      }
      drawPath(path = path, color = lineColor, style = Stroke(width = 2.dp.toPx()))
      // A dot on every point: with monthly data the dots are the data.
      for (i in snapshots.indices) {
        drawCircle(color = lineColor, radius = 2.5.dp.toPx(), center = pointFor(i))
      }
    }
  }
}

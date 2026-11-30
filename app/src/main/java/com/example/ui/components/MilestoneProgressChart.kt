package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.FitnessMilestone
import com.example.data.model.MilestoneMetric
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private fun formatMetricValue(value: Double): String {
  val rounded = (value * 10.0).roundToInt() / 10.0
  return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
}

private fun formatShortDate(millis: Long): String {
  if (millis <= 0L) return "Today"
  return SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(millis))
}

@Composable
fun MilestoneProgressSection(
  milestones: List<FitnessMilestone>,
  onLogMilestone: (MilestoneMetric, String, Double, Double, String, Long) -> Unit,
  onDeleteMilestone: (String) -> Unit,
  modifier: Modifier = Modifier,
  readOnly: Boolean = false,
  headerTitle: String = "Fitness Milestones",
  headerSubtitle: String = "Track PRs, weight, pace & weekly volume in Firestore",
) {
  var selectedMetric by rememberSaveable { mutableStateOf(MilestoneMetric.STRENGTH_PR) }
  var showLogDialog by rememberSaveable { mutableStateOf(false) }

  val countsByMetric =
    remember(milestones) { milestones.groupingBy { it.metricEnum }.eachCount() }
  val series =
    remember(milestones, selectedMetric) {
      milestones.filter { it.metricEnum == selectedMetric }
    }

  var inspectedIndex by remember(selectedMetric, series.size) {
    mutableIntStateOf((series.size - 1).coerceAtLeast(0))
  }
  val activeEntry = series.getOrNull(inspectedIndex.coerceIn(0, (series.size - 1).coerceAtLeast(0)))

  Card(
    shape = MaterialTheme.shapes.large,
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth().testTag("milestone_progress_card"),
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Header + CTA
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ShowChart,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = headerTitle,
              style = MaterialTheme.typography.titleLarge,
            )
          }
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = headerSubtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (!readOnly) {
          Button(
            onClick = { showLogDialog = true },
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier.height(48.dp).testTag("log_milestone_btn"),
          ) {
            Icon(
              imageVector = Icons.Filled.Add,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Log")
          }
        }
      }

      // Metric Selector Chips
      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().testTag("milestone_metric_chips"),
      ) {
        items(MilestoneMetric.entries) { metric ->
          val count = countsByMetric[metric] ?: 0
          FilterChip(
            selected = selectedMetric == metric,
            onClick = { selectedMetric = metric },
            label = {
              Text(if (count > 0) "${metric.label} ($count)" else metric.label)
            },
            modifier = Modifier.testTag("milestone_chip_${metric.wireValue}"),
          )
        }
      }

      if (series.isEmpty()) {
        // Friendly Empty State
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth().testTag("milestone_empty_state"),
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Flag,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(32.dp),
            )
            Text(
              text = "No ${selectedMetric.label} entries yet",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text =
                if (readOnly)
                  "This client has not recorded ${selectedMetric.label} entries yet."
                else
                  "Log your current ${selectedMetric.defaultTitle} (${selectedMetric.defaultUnit}) to start charting progress toward your target milestone.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!readOnly) {
              Spacer(modifier = Modifier.height(4.dp))
              Button(
                onClick = { showLogDialog = true },
                shape = CircleShape,
                modifier = Modifier.height(48.dp).testTag("empty_log_milestone_btn"),
              ) {
                Text("Log First ${selectedMetric.label}")
              }
            }
          }
        }
      } else {
        val latest = series.last()
        val baseline = series.first()
        val delta = latest.value - baseline.value
        val isPositiveProgress =
          if (selectedMetric.lowerIsBetter) delta <= 0.0 else delta >= 0.0

        // KPI Summary Row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          MilestoneKpiPill(
            label = "Latest",
            value = "${formatMetricValue(latest.value)} ${latest.unit}",
            modifier = Modifier.weight(1f),
          )
          MilestoneKpiPill(
            label = "Change",
            value =
              if (series.size < 2) "Start"
              else "${if (delta >= 0) "+" else "-"}${formatMetricValue(abs(delta))} ${latest.unit}",
            highlightColor =
              if (series.size < 2) MaterialTheme.colorScheme.onSurface
              else if (isPositiveProgress) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.weight(1f),
          )
          MilestoneKpiPill(
            label = "Target",
            value = "${formatMetricValue(latest.targetValue)} ${latest.unit}",
            modifier = Modifier.weight(1f),
          )
        }

        // Interactive Area / Line Chart Canvas
        InteractiveMilestoneAreaChart(
          series = series,
          selectedIndex = inspectedIndex.coerceIn(0, series.lastIndex),
          onSelectIndex = { inspectedIndex = it },
          modifier = Modifier.fillMaxWidth().testTag("milestone_area_chart"),
        )

        // Selected Point Inspector Strip
        activeEntry?.let { entry ->
          val progressPct =
            if (entry.targetValue <= 0.0) 0
            else if (selectedMetric.lowerIsBetter) {
              ((entry.targetValue / entry.value.coerceAtLeast(0.1)) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
            } else {
              ((entry.value / entry.targetValue) * 100.0).roundToInt().coerceIn(0, 100)
            }

          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth().testTag("milestone_inspector_strip"),
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "${entry.metricLabel} • ${formatShortDate(entry.recordedDateMillis)}",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Text(
                  text =
                    if (entry.note.isNotBlank()) entry.note
                    else "Tap or drag across points to inspect timeline",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(modifier = Modifier.width(10.dp))
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "${formatMetricValue(entry.value)} ${entry.unit}",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "$progressPct% of goal",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }
        }

        // Recent Entries for Selected Metric
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "RECENT ${selectedMetric.label.uppercase()} LOGS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          series.asReversed().take(3).forEach { entry ->
            Surface(
              shape = MaterialTheme.shapes.small,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector =
                    if (selectedMetric.lowerIsBetter) Icons.AutoMirrored.Filled.TrendingDown
                    else Icons.AutoMirrored.Filled.TrendingUp,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "${formatMetricValue(entry.value)} ${entry.unit} • ${entry.metricLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                  )
                  Text(
                    text =
                      listOfNotNull(
                          formatShortDate(entry.recordedDateMillis),
                          entry.note.takeIf { it.isNotBlank() },
                        )
                        .joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                if (!readOnly) {
                  IconButton(
                    onClick = { onDeleteMilestone(entry.id) },
                    modifier = Modifier.size(48.dp).testTag("delete_milestone_${entry.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.DeleteOutline,
                      contentDescription = "Delete milestone ${entry.metricLabel}",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showLogDialog) {
    MilestoneLogDialog(
      initialMetric = selectedMetric,
      onDismiss = { showLogDialog = false },
      onSave = { metric, label, value, target, note, dateMillis ->
        selectedMetric = metric
        onLogMilestone(metric, label, value, target, note, dateMillis)
        showLogDialog = false
      },
    )
  }
}

@Composable
private fun InteractiveMilestoneAreaChart(
  series: List<FitnessMilestone>,
  selectedIndex: Int,
  onSelectIndex: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val lineColor = MaterialTheme.colorScheme.primary
  val targetColor = MaterialTheme.colorScheme.tertiary
  val gridColor = MaterialTheme.colorScheme.outlineVariant
  val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLowest
  val labelStyle =
    MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
  val targetLabelStyle = MaterialTheme.typography.labelSmall.copy(color = targetColor)
  val textMeasurer = rememberTextMeasurer()

  val revealProgress by animateFloatAsState(
    targetValue = 1f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
    label = "chart_reveal",
  )

  val values = remember(series) { series.map { it.value } }
  val targetVal = remember(series) { series.lastOrNull()?.targetValue ?: 0.0 }
  val rawMin = remember(values, targetVal) {
    val minCandidate =
      if (targetVal > 0.0) minOf(values.minOrNull() ?: 0.0, targetVal)
      else (values.minOrNull() ?: 0.0)
    minCandidate
  }
  val rawMax = remember(values, targetVal) {
    val maxCandidate =
      if (targetVal > 0.0) maxOf(values.maxOrNull() ?: 10.0, targetVal)
      else (values.maxOrNull() ?: 10.0)
    maxCandidate
  }
  val span = (rawMax - rawMin).let { if (it < 1.0) 10.0 else it }
  val minBound = (rawMin - span * 0.15).coerceAtLeast(0.0)
  val maxBound = rawMax + span * 0.15
  val effectiveRange = (maxBound - minBound).coerceAtLeast(1.0)

  Column(modifier = modifier) {
    Canvas(
      modifier =
        Modifier.fillMaxWidth()
          .height(210.dp)
          .pointerInput(series.size) {
            if (series.isEmpty()) return@pointerInput
            val pickClosest: (Float) -> Unit = { tapX ->
              val leftPad = 48.dp.toPx()
              val rightPad = 14.dp.toPx()
              val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
              val idx =
                if (series.size == 1) 0
                else {
                  val ratio = ((tapX - leftPad) / chartWidth).coerceIn(0f, 1f)
                  (ratio * (series.size - 1)).roundToInt().coerceIn(0, series.lastIndex)
                }
              onSelectIndex(idx)
            }
            detectTapGestures { offset -> pickClosest(offset.x) }
          }
          .pointerInput(series.size) {
            if (series.size <= 1) return@pointerInput
            detectHorizontalDragGestures { change, _ ->
              change.consume()
              val leftPad = 48.dp.toPx()
              val rightPad = 14.dp.toPx()
              val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
              val ratio = ((change.position.x - leftPad) / chartWidth).coerceIn(0f, 1f)
              val idx = (ratio * (series.size - 1)).roundToInt().coerceIn(0, series.lastIndex)
              onSelectIndex(idx)
            }
          }
    ) {
      val leftPad = 48.dp.toPx()
      val rightPad = 14.dp.toPx()
      val topPad = 14.dp.toPx()
      val bottomPad = 24.dp.toPx()
      val chartWidth = (size.width - leftPad - rightPad).coerceAtLeast(1f)
      val chartHeight = (size.height - topPad - bottomPad).coerceAtLeast(1f)

      fun yFor(value: Double): Float {
        val norm = ((value - minBound) / effectiveRange).toFloat().coerceIn(0f, 1f)
        return topPad + chartHeight * (1f - norm)
      }

      fun xFor(index: Int): Float {
        if (series.size <= 1) return leftPad + chartWidth / 2f
        return leftPad + (index.toFloat() / (series.size - 1)) * chartWidth
      }

      // 4 Horizontal Gridlines + Y-axis labels
      val gridSteps = 3
      val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
      for (step in 0..gridSteps) {
        val fraction = step.toFloat() / gridSteps
        val y = topPad + chartHeight * fraction
        val tickVal = maxBound - (effectiveRange * fraction)
        drawLine(
          color = gridColor.copy(alpha = 0.65f),
          start = Offset(leftPad, y),
          end = Offset(leftPad + chartWidth, y),
          strokeWidth = 1.dp.toPx(),
          pathEffect = dashEffect,
        )
        val tickText = textMeasurer.measure(formatMetricValue(tickVal), style = labelStyle)
        drawText(
          textLayoutResult = tickText,
          topLeft =
            Offset(
              x = (leftPad - tickText.size.width - 6.dp.toPx()).coerceAtLeast(0f),
              y = (y - tickText.size.height / 2f).coerceIn(0f, size.height - tickText.size.height),
            ),
        )
      }

      // Target reference dashed line
      if (targetVal > 0.0) {
        val targetY = yFor(targetVal)
        drawLine(
          color = targetColor,
          start = Offset(leftPad, targetY),
          end = Offset(leftPad + chartWidth, targetY),
          strokeWidth = 1.5.dp.toPx(),
          pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
        )
        val goalLabel =
          textMeasurer.measure("Goal ${formatMetricValue(targetVal)}", style = targetLabelStyle)
        drawText(
          textLayoutResult = goalLabel,
          topLeft =
            Offset(
              x = (leftPad + chartWidth - goalLabel.size.width).coerceAtLeast(leftPad),
              y = (targetY - goalLabel.size.height - 2.dp.toPx()).coerceAtLeast(0f),
            ),
        )
      }

      val points =
        series.mapIndexed { idx, item ->
          Offset(x = xFor(idx), y = yFor(item.value))
        }

      // Smooth cubic Bezier curve + area fill
      if (points.size >= 2) {
        val strokePath = Path().apply {
          moveTo(points.first().x, points.first().y)
          for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            val midX = (prev.x + curr.x) / 2f
            cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
          }
        }
        val areaPath = Path().apply {
          addPath(strokePath)
          lineTo(points.last().x, topPad + chartHeight)
          lineTo(points.first().x, topPad + chartHeight)
          close()
        }
        clipRect(right = leftPad + chartWidth * revealProgress) {
          drawPath(
            path = areaPath,
            brush =
              Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.28f), Color.Transparent),
                startY = topPad,
                endY = topPad + chartHeight,
              ),
          )
          drawPath(
            path = strokePath,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
          )
        }
      }

      // Vertical crosshair for selected point
      val selectedPt = points.getOrNull(selectedIndex)
      if (selectedPt != null) {
        drawLine(
          color = lineColor.copy(alpha = 0.35f),
          start = Offset(selectedPt.x, topPad),
          end = Offset(selectedPt.x, topPad + chartHeight),
          strokeWidth = 1.5.dp.toPx(),
        )
      }

      // Data point nodes
      points.forEachIndexed { idx, pt ->
        val isSelected = idx == selectedIndex
        if (isSelected) {
          drawCircle(
            color = lineColor.copy(alpha = 0.22f),
            radius = 11.dp.toPx(),
            center = pt,
          )
        }
        drawCircle(
          color = surfaceColor,
          radius = if (isSelected) 6.dp.toPx() else 4.5.dp.toPx(),
          center = pt,
        )
        drawCircle(
          color = lineColor,
          radius = if (isSelected) 6.dp.toPx() else 4.5.dp.toPx(),
          center = pt,
          style = Stroke(width = if (isSelected) 3.dp.toPx() else 2.2.dp.toPx()),
        )
      }

      // X-axis first & last dates
      if (series.isNotEmpty()) {
        val firstLabel =
          textMeasurer.measure(formatShortDate(series.first().recordedDateMillis), style = labelStyle)
        drawText(
          textLayoutResult = firstLabel,
          topLeft =
            Offset(
              x = leftPad,
              y = topPad + chartHeight + 6.dp.toPx(),
            ),
        )
        if (series.size >= 2) {
          val lastLabel =
            textMeasurer.measure(formatShortDate(series.last().recordedDateMillis), style = labelStyle)
          drawText(
            textLayoutResult = lastLabel,
            topLeft =
              Offset(
                x = (leftPad + chartWidth - lastLabel.size.width).coerceAtLeast(leftPad),
                y = topPad + chartHeight + 6.dp.toPx(),
              ),
          )
        }
      }
    }
  }
}

@Composable
private fun MilestoneKpiPill(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
  highlightColor: Color = MaterialTheme.colorScheme.onSurface,
) {
  Surface(
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = value,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = highlightColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

private enum class MilestoneDatePreset(val label: String, val daysAgo: Long) {
  TODAY("Today", 0L),
  THREE_DAYS("3d ago", 3L),
  ONE_WEEK("1w ago", 7L),
  TWO_WEEKS("2w ago", 14L),
}

@Composable
private fun MilestoneLogDialog(
  initialMetric: MilestoneMetric,
  onDismiss: () -> Unit,
  onSave: (MilestoneMetric, String, Double, Double, String, Long) -> Unit,
) {
  var metric by rememberSaveable { mutableStateOf(initialMetric) }
  var label by rememberSaveable(metric) { mutableStateOf(metric.defaultTitle) }
  var valueText by rememberSaveable(metric) {
    mutableStateOf(
      when (metric) {
        MilestoneMetric.STRENGTH_PR -> "80"
        MilestoneMetric.BODY_WEIGHT -> "78.5"
        MilestoneMetric.CARDIO_TIME -> "26"
        MilestoneMetric.WEEKLY_VOLUME -> "150"
      }
    )
  }
  var targetText by rememberSaveable(metric) {
    mutableStateOf(formatMetricValue(metric.defaultTarget))
  }
  var datePreset by rememberSaveable { mutableStateOf(MilestoneDatePreset.TODAY) }
  var note by rememberSaveable { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Log Fitness Milestone") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(MilestoneMetric.entries) { candidate ->
            FilterChip(
              selected = metric == candidate,
              onClick = { metric = candidate },
              label = { Text(candidate.label) },
            )
          }
        }

        OutlinedTextField(
          value = label,
          onValueChange = { label = it },
          label = { Text("Milestone Name") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("milestone_label_input"),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = valueText,
            onValueChange = { s ->
              valueText = s.filter { it.isDigit() || it == '.' }.take(8)
            },
            label = { Text("Value (${metric.defaultUnit})") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("milestone_value_input"),
          )
          OutlinedTextField(
            value = targetText,
            onValueChange = { s ->
              targetText = s.filter { it.isDigit() || it == '.' }.take(8)
            },
            label = { Text("Target (${metric.defaultUnit})") },
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("milestone_target_input"),
          )
        }

        Text(
          text = "Record Date",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(MilestoneDatePreset.entries) { preset ->
            FilterChip(
              selected = datePreset == preset,
              onClick = { datePreset = preset },
              label = { Text(preset.label) },
            )
          }
        }

        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Note (optional)") },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth().testTag("milestone_note_input"),
        )
      }
    },
    confirmButton = {
      val parsedVal = valueText.toDoubleOrNull()
      val parsedTarget = targetText.toDoubleOrNull() ?: metric.defaultTarget
      Button(
        onClick = {
          if (parsedVal != null) {
            val dateMillis =
              System.currentTimeMillis() - (datePreset.daysAgo * 24L * 60L * 60L * 1000L)
            onSave(metric, label, parsedVal, parsedTarget, note, dateMillis)
          }
        },
        enabled = parsedVal != null && label.isNotBlank(),
        modifier = Modifier.testTag("save_milestone_btn"),
      ) {
        Text("Save Milestone")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

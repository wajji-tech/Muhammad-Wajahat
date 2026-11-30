package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClientPerformanceSummary
import com.example.data.model.CoachingPlan
import com.example.data.model.FitnessMilestone
import com.example.data.model.MilestoneMetric
import com.example.data.model.ProgressReport
import com.example.data.model.UserProfile
import com.example.data.model.WorkoutLog
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private fun formatProgressNumber(value: Double): String {
  val rounded = (value * 10.0).roundToInt() / 10.0
  return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
}

private fun formatLogTimestamp(log: WorkoutLog): String {
  val date = log.createdAt?.toDate() ?: return "Recently"
  return SimpleDateFormat("MMM d • h:mm a", Locale.getDefault()).format(date)
}

@Composable
fun CoachClientProgressCard(
  client: UserProfile,
  summary: ClientPerformanceSummary,
  clientPlans: List<CoachingPlan>,
  latestReport: ProgressReport?,
  onInspectDetails: () -> Unit,
  onSendReport: () -> Unit,
  onOpenChat: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val activePlansCount = clientPlans.count { it.status == "active" }
  val completedPlansCount = clientPlans.count { it.status == "completed" }
  val initials =
    remember(client.displayName) {
      client.displayName
        .trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "CL" }
    }

  Card(
    shape = MaterialTheme.shapes.large,
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth().testTag("coach_client_progress_card_${client.userId}"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Client Identity + Status Pill
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(44.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Text(
              text = initials,
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = client.displayName.ifBlank { "Athlete" },
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "Goal: ${client.fitnessGoal.ifBlank { "General Fitness" }}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
          shape = CircleShape,
          color =
            if (summary.totalSessions > 0 || summary.milestones.isNotEmpty())
              MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Text(
            text =
              when {
                latestReport?.acknowledgedByClient == true -> "REPORT VIEWED"
                latestReport != null -> "REPORT SENT"
                summary.totalSessions > 0 -> "ACTIVE"
                else -> "AWAITING LOGS"
              },
            style = MaterialTheme.typography.labelSmall,
            color =
              if (summary.totalSessions > 0 || summary.milestones.isNotEmpty())
                MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      // 4 Live Performance Metric Tiles
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ClientMetricTile("Sessions", summary.totalSessions.toString(), Modifier.weight(1f))
        ClientMetricTile("Minutes", "${summary.totalMinutes}m", Modifier.weight(1f))
        ClientMetricTile("Milestones", summary.milestones.size.toString(), Modifier.weight(1f))
        ClientMetricTile("Plans", "$activePlansCount/$completedPlansCount", Modifier.weight(1f))
      }

      // Milestone Progress Bars per Tracked Metric
      val metricSeries = summary.milestoneSeriesByMetric
      if (metricSeries.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "MILESTONE PROGRESS UPDATES",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          metricSeries.forEach { (metric, entries) ->
            MilestoneTrendRow(metric = metric, entries = entries)
          }
        }
      }

      // Latest Workout Log Snippet
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        val latest = summary.latestWorkout
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector =
              if (latest != null) Icons.Filled.CheckCircle else Icons.Filled.FitnessCenter,
            contentDescription = null,
            tint =
              if (latest != null) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
          Column(modifier = Modifier.weight(1f)) {
            if (latest != null) {
              Text(
                text = "Latest Session: ${latest.workoutTitle}",
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text =
                  "${latest.durationMinutes} min • ${latest.exercisesCompleted} exercises • ${formatLogTimestamp(latest)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              if (latest.note.isNotBlank()) {
                Text(
                  text = "\"${latest.note}\"",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.secondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            } else {
              Text(
                text = "No workout sessions logged yet",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Action Buttons
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilledTonalButton(
          onClick = onInspectDetails,
          shape = CircleShape,
          modifier =
            Modifier.weight(1f).heightIn(min = 48.dp).testTag("inspect_metrics_btn_${client.userId}"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.ShowChart,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Inspect Charts", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Button(
          onClick = onSendReport,
          shape = CircleShape,
          modifier =
            Modifier.weight(1f).heightIn(min = 48.dp).testTag("progress_send_report_btn_${client.userId}"),
        ) {
          Icon(
            imageVector = Icons.Filled.Assessment,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Send Report", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
          onClick = onOpenChat,
          shape = CircleShape,
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Chat,
            contentDescription = "Chat with ${client.displayName}",
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun MilestoneTrendRow(
  metric: MilestoneMetric,
  entries: List<FitnessMilestone>,
) {
  val baseline = entries.firstOrNull() ?: return
  val latest = entries.lastOrNull() ?: return
  val delta = latest.value - baseline.value
  val hasMultiple = entries.size > 1
  val improving = if (metric.lowerIsBetter) delta <= 0.0 else delta >= 0.0
  val progressFraction =
    if (latest.targetValue <= 0.0) 0f
    else if (metric.lowerIsBetter) {
      (latest.targetValue / latest.value.coerceAtLeast(0.1)).toFloat().coerceIn(0f, 1f)
    } else {
      (latest.value / latest.targetValue).toFloat().coerceIn(0f, 1f)
    }

  Surface(
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector =
              if (metric.lowerIsBetter) Icons.AutoMirrored.Filled.TrendingDown
              else Icons.AutoMirrored.Filled.TrendingUp,
            contentDescription = null,
            tint =
              if (improving) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "${latest.metricLabel} (${metric.label})",
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Text(
          text =
            "${formatProgressNumber(latest.value)} / ${formatProgressNumber(latest.targetValue)} ${latest.unit}",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      LinearProgressIndicator(
        progress = { progressFraction },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "${(progressFraction * 100).roundToInt()}% toward target • ${entries.size} log(s)",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (hasMultiple) {
          Text(
            text = "${if (delta >= 0) "+" else "-"}${formatProgressNumber(abs(delta))} ${latest.unit}",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color =
              if (improving) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.tertiary,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientPerformanceDetailSheet(
  summary: ClientPerformanceSummary,
  clientPlans: List<CoachingPlan>,
  clientReports: List<ProgressReport>,
  onOpenChat: () -> Unit,
  onSendReport: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val client = summary.client

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.background,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 18.dp)
          .padding(bottom = 26.dp)
          .testTag("client_performance_detail_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "CLIENT PERFORMANCE SUMMARY",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
          )
          Text(
            text = client.displayName.ifBlank { "Athlete" },
            style = MaterialTheme.typography.headlineMedium,
          )
          Text(
            text = "Goal: ${client.fitnessGoal.ifBlank { "General Fitness" }}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
          Icon(imageVector = Icons.Filled.Close, contentDescription = "Close summary")
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ClientMetricTile("Sessions", summary.totalSessions.toString(), Modifier.weight(1f))
        ClientMetricTile("Minutes", "${summary.totalMinutes}m", Modifier.weight(1f))
        ClientMetricTile(
          "Active Plans",
          clientPlans.count { it.status == "active" }.toString(),
          Modifier.weight(1f),
        )
        ClientMetricTile("Reports", clientReports.size.toString(), Modifier.weight(1f))
      }

      // Interactive Read-Only Milestone Chart for This Client
      MilestoneProgressSection(
        milestones = summary.milestones,
        onLogMilestone = { _, _, _, _, _, _ -> },
        onDeleteMilestone = {},
        readOnly = true,
        headerTitle = "${client.displayName.ifBlank { "Client" }}'s Milestones",
        headerSubtitle = "Tap or drag chart points to inspect client progress vs targets",
      )

      // Recent Workout Logs
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      Text(
        text = "Recent Logged Workouts (${summary.workoutLogs.size})",
        style = MaterialTheme.typography.titleMedium,
      )
      if (summary.workoutLogs.isEmpty()) {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "No workouts logged by ${client.displayName} yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(14.dp),
          )
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          summary.workoutLogs.take(5).forEach { log ->
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surfaceContainerLowest,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Filled.Timer,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(text = log.workoutTitle, style = MaterialTheme.typography.titleSmall)
                  Text(
                    text =
                      listOfNotNull(
                          formatLogTimestamp(log),
                          log.note.takeIf { it.isNotBlank() },
                        )
                        .joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Text(
                  text = "${log.durationMinutes}m • ${log.exercisesCompleted} ex",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.secondary,
                )
              }
            }
          }
        }
      }

      // Coach Action Footer
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = {
            onDismiss()
            onOpenChat()
          },
          shape = CircleShape,
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Chat,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Message")
        }
        Button(
          onClick = {
            onDismiss()
            onSendReport()
          },
          shape = CircleShape,
          modifier = Modifier.weight(1f).height(48.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Assessment,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Send Report")
        }
      }
    }
  }
}

@Composable
private fun ClientMetricTile(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

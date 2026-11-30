package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ProgressReport
import com.example.util.ProgressReportPdfGenerator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun GenerateProgressReportDialog(
  clientName: String,
  fitnessGoal: String,
  onDismiss: () -> Unit,
  onSend: (title: String, recommendation: String) -> Unit,
) {
  var title by rememberSaveable(clientName) { mutableStateOf("Weekly Progress Summary") }
  var recommendation by rememberSaveable(clientName) {
    mutableStateOf(
      "Keep your progressive overload steady on core lifts and target 3 logged training sessions this week."
    )
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Send Progress Report") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text =
            "Formevia will automatically aggregate $clientName's logged workouts, training minutes, coaching plan counts, and milestone trends toward \"$fitnessGoal\".",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = title,
          onValueChange = { title = it.take(80) },
          label = { Text("Report Title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("report_title_input"),
        )
        OutlinedTextField(
          value = recommendation,
          onValueChange = { recommendation = it.take(400) },
          label = { Text("Coach Recommendation & Focus") },
          maxLines = 4,
          modifier = Modifier.fillMaxWidth().testTag("report_recommendation_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSend(title, recommendation) },
        enabled = title.isNotBlank(),
        modifier = Modifier.testTag("confirm_send_report_btn"),
      ) {
        Text("Generate & Send")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
fun ClientProgressReportsSection(
  reports: List<ProgressReport>,
  isCoachView: Boolean,
  onAcknowledgeReport: (String) -> Unit,
  onExportMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedReport by remember { mutableStateOf<ProgressReport?>(null) }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = if (isCoachView) "Sent Progress Reports" else "Coach Progress Reports",
        style = MaterialTheme.typography.headlineMedium,
      )
      if (!isCoachView) {
        val unreadCount = reports.count { !it.acknowledgedByClient }
        if (unreadCount > 0) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
          ) {
            Text(
              text = "$unreadCount New",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
      }
    }

    if (reports.isEmpty()) {
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("progress_reports_empty_state"),
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Filled.Assessment,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
          )
          Spacer(modifier = Modifier.width(12.dp))
          Text(
            text =
              if (isCoachView)
                "No progress reports sent yet. Tap \"Report\" on any client card above to generate & deliver a PDF summary."
              else
                "Progress summaries and exportable PDF reports from your Coach will appear here.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      reports.take(5).forEach { report ->
        ProgressReportSummaryCard(
          report = report,
          isCoachView = isCoachView,
          onOpenDetail = {
            if (!isCoachView && !report.acknowledgedByClient && report.id.isNotBlank()) {
              onAcknowledgeReport(report.id)
            }
            selectedReport = report
          },
        )
      }
    }
  }

  selectedReport?.let { report ->
    ProgressReportDetailSheet(
      report = report,
      isCoachView = isCoachView,
      onAcknowledge = {
        if (!isCoachView && !report.acknowledgedByClient && report.id.isNotBlank()) {
          onAcknowledgeReport(report.id)
        }
      },
      onExportMessage = onExportMessage,
      onDismiss = { selectedReport = null },
    )
  }
}

@Composable
private fun ProgressReportSummaryCard(
  report: ProgressReport,
  isCoachView: Boolean,
  onOpenDetail: () -> Unit,
) {
  val dateLabel =
    remember(report.createdAt) {
      SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        .format(report.createdAt?.toDate() ?: Date())
    }
  Card(
    shape = MaterialTheme.shapes.large,
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border =
      BorderStroke(
        1.dp,
        if (!isCoachView && !report.acknowledgedByClient) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.outlineVariant,
      ),
    modifier = Modifier.fillMaxWidth().testTag("progress_report_card_${report.id}"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = report.title.ifBlank { "Progress Report" },
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text =
              if (isCoachView) "To: ${report.clientName} • $dateLabel"
              else "From Coach ${report.coachName} • $dateLabel",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary,
          )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
          shape = CircleShape,
          color =
            if (!report.acknowledgedByClient && !isCoachView)
              MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Text(
            text =
              when {
                !isCoachView && !report.acknowledgedByClient -> "NEW"
                report.acknowledgedByClient -> "REVIEWED"
                else -> "SENT"
              },
            style = MaterialTheme.typography.labelSmall,
            color =
              if (!report.acknowledgedByClient && !isCoachView)
                MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ReportMiniKpi("Workouts", report.workoutsLoggedCount.toString(), Modifier.weight(1f))
        ReportMiniKpi("Minutes", "${report.totalMinutesTrained}m", Modifier.weight(1f))
        ReportMiniKpi(
          "Plans",
          "${report.activePlansCount}/${report.activePlansCount + report.completedPlansCount}",
          Modifier.weight(1f),
        )
      }

      Text(
        text = report.summaryText,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )

      FilledTonalButton(
        onClick = onOpenDetail,
        shape = CircleShape,
        modifier =
          Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_report_pdf_btn_${report.id}"),
      ) {
        Icon(
          imageVector = Icons.Filled.PictureAsPdf,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("View Full Summary & Export PDF")
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressReportDetailSheet(
  report: ProgressReport,
  isCoachView: Boolean,
  onAcknowledge: () -> Unit,
  onExportMessage: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val dateLabel =
    remember(report.createdAt) {
      SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        .format(report.createdAt?.toDate() ?: Date())
    }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = report.title.ifBlank { "Client Progress Report" },
            style = MaterialTheme.typography.headlineSmall,
          )
          Text(
            text = "Client: ${report.clientName} • Coach: ${report.coachName} • $dateLabel",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.secondary,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        ReportMiniKpi("Workouts", report.workoutsLoggedCount.toString(), Modifier.weight(1f))
        ReportMiniKpi("Minutes", "${report.totalMinutesTrained}m", Modifier.weight(1f))
        ReportMiniKpi("Active Plans", report.activePlansCount.toString(), Modifier.weight(1f))
        ReportMiniKpi("Completed", report.completedPlansCount.toString(), Modifier.weight(1f))
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = "Executive Summary", style = MaterialTheme.typography.titleMedium)
        Text(
          text = report.summaryText,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      if (report.coachRecommendation.isNotBlank()) {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = "Coach Recommendation",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
              text = report.coachRecommendation,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(text = "Milestone Highlights", style = MaterialTheme.typography.titleMedium)
        if (report.milestoneHighlights.isEmpty()) {
          Text(
            text = "No milestone entries were recorded prior to this report.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          report.milestoneHighlights.forEach { highlight ->
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(text = highlight, style = MaterialTheme.typography.bodySmall)
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      Button(
        onClick = {
          onAcknowledge()
          val result = ProgressReportPdfGenerator.exportAndShareReport(context, report)
          if (result.isFailure) {
            onExportMessage(
              result.exceptionOrNull()?.localizedMessage ?: "Unable to export PDF report"
            )
          }
        },
        shape = CircleShape,
        modifier =
          Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("export_pdf_report_btn"),
      ) {
        Icon(
          imageVector = Icons.Filled.PictureAsPdf,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Export / Share PDF Report")
      }

      if (!isCoachView && !report.acknowledgedByClient) {
        OutlinedButton(
          onClick = {
            onAcknowledge()
            onDismiss()
          },
          shape = CircleShape,
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
          Text("Mark as Reviewed")
        }
      }
    }
  }
}

@Composable
private fun ReportMiniKpi(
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
      Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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

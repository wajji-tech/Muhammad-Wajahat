package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ClientPerformanceSummary
import com.example.data.model.CoachingMessage
import com.example.data.model.CoachingPlan
import com.example.data.model.UserProfile
import com.example.ui.FormeviaFitnessData
import com.example.ui.components.ClientProgressReportsSection
import com.example.ui.components.CoachClientProgressCard

private enum class ClientFilter(val label: String, val tag: String) {
  ALL("All Clients", "all"),
  ACTIVE_PLAN("Active Plan", "active"),
  NEEDS_PLAN("Needs Plan", "needs_plan"),
}

private enum class CoachStudioTab(val label: String, val tag: String) {
  ROSTER("Roster & Plans", "roster"),
  PROGRESS("Progress & Metrics", "progress"),
}

@Composable
fun CoachDashboard(
  data: FormeviaFitnessData,
  onAssignPlanClick: (UserProfile) -> Unit,
  onOpenChat: (UserProfile) -> Unit,
  onGenerateReportClick: (UserProfile) -> Unit,
  onInspectClientProgress: (UserProfile) -> Unit,
  onStartWorkout: (String, List<String>) -> Unit,
  onTogglePlanStatus: (CoachingPlan) -> Unit,
  onExportMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var selectedTab by rememberSaveable { mutableStateOf(CoachStudioTab.PROGRESS) }
  var searchQuery by rememberSaveable { mutableStateOf("") }
  var selectedFilter by rememberSaveable { mutableStateOf(ClientFilter.ALL) }
  var expandedClientIds by rememberSaveable { mutableStateOf(setOf<String>()) }

  val plansByClient =
    remember(data.coachingPlans) { data.coachingPlans.groupBy { it.clientId } }
  val messagesByClient =
    remember(data.coachingMessages) { data.coachingMessages.groupBy { it.clientId } }
  val reportsByClient =
    remember(data.progressReports) { data.progressReports.groupBy { it.clientId } }

  val activePlansCount =
    remember(data.coachingPlans) { data.coachingPlans.count { it.status == "active" } }
  val completedPlansCount =
    remember(data.coachingPlans) { data.coachingPlans.count { it.status == "completed" } }
  val totalClientWorkouts =
    remember(data.clientPerformanceSummaries) {
      data.clientPerformanceSummaries.values.sumOf { it.totalSessions }
    }
  val totalClientMinutes =
    remember(data.clientPerformanceSummaries) {
      data.clientPerformanceSummaries.values.sumOf { it.totalMinutes }
    }
  val totalClientMilestones =
    remember(data.clientPerformanceSummaries) {
      data.clientPerformanceSummaries.values.sumOf { it.milestones.size }
    }

  val filteredClients =
    remember(data.assignedClients, plansByClient, searchQuery, selectedFilter) {
      val q = searchQuery.trim()
      data.assignedClients.filter { client ->
        val clientPlans = plansByClient[client.userId].orEmpty()
        val hasActivePlan = clientPlans.any { it.status == "active" }
        val matchesFilter =
          when (selectedFilter) {
            ClientFilter.ALL -> true
            ClientFilter.ACTIVE_PLAN -> hasActivePlan
            ClientFilter.NEEDS_PLAN -> !hasActivePlan
          }
        val matchesQuery =
          q.isEmpty() ||
            client.displayName.contains(q, ignoreCase = true) ||
            client.fitnessGoal.contains(q, ignoreCase = true) ||
            client.email.contains(q, ignoreCase = true)
        matchesFilter && matchesQuery
      }
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 760.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Coach Studio Header Card
      item {
        val headerBrush =
          Brush.linearGradient(
            colors =
              listOf(
                MaterialTheme.colorScheme.primaryContainer,
                MaterialTheme.colorScheme.secondaryContainer,
              )
          )
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .clip(MaterialTheme.shapes.large)
              .background(headerBrush)
              .padding(18.dp)
              .testTag("coach_dashboard_header")
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = "COACH STUDIO • ACTIVE LICENSE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
            Text(
              text = "Coach Dashboard",
              style = MaterialTheme.typography.displayMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
              text =
                "Manage your assigned clients, check training goals, and build custom weekly plans.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
            )
          }
        }
      }

      // KPI Summary Strip
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          CoachKpiTile(
            icon = Icons.Filled.Groups,
            label = "Clients",
            value = data.assignedClients.size.toString(),
            modifier = Modifier.weight(1f).testTag("coach_kpi_clients"),
          )
          CoachKpiTile(
            icon = Icons.Filled.FitnessCenter,
            label = "Client Logs",
            value = totalClientWorkouts.toString(),
            modifier = Modifier.weight(1f).testTag("coach_kpi_client_logs"),
          )
          CoachKpiTile(
            icon = Icons.Filled.Timer,
            label = "Client Mins",
            value = "${totalClientMinutes}m",
            modifier = Modifier.weight(1f).testTag("coach_kpi_client_mins"),
          )
          CoachKpiTile(
            icon = Icons.Filled.CheckCircle,
            label = "Milestones",
            value = totalClientMilestones.toString(),
            modifier = Modifier.weight(1f).testTag("coach_kpi_milestones"),
          )
        }
      }

      // Coach Studio View Mode Switcher
      item {
        SingleChoiceSegmentedButtonRow(
          modifier = Modifier.fillMaxWidth().testTag("coach_studio_tab_row")
        ) {
          CoachStudioTab.entries.forEachIndexed { idx, tab ->
            SegmentedButton(
              selected = selectedTab == tab,
              onClick = { selectedTab = tab },
              shape =
                SegmentedButtonDefaults.itemShape(
                  index = idx,
                  count = CoachStudioTab.entries.size,
                ),
              modifier = Modifier.testTag("coach_tab_${tab.tag}"),
            ) {
              Text(tab.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }
        }
      }

      // Client Roster Heading + Search & Filter Controls
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(text = "Assigned Clients", style = MaterialTheme.typography.headlineMedium)
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
              Text(
                text = "${filteredClients.size} shown",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
          }

          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search clients by name, goal, or email…") },
            leadingIcon = { Icon(imageVector = Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            shape = CircleShape,
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
              ),
            modifier = Modifier.fillMaxWidth().testTag("coach_client_search_input"),
          )

          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(ClientFilter.entries) { filter ->
              FilterChip(
                selected = selectedFilter == filter,
                onClick = { selectedFilter = filter },
                label = { Text(filter.label) },
                shape = CircleShape,
                modifier = Modifier.testTag("coach_filter_${filter.tag}"),
              )
            }
          }
        }
      }

      if (selectedTab == CoachStudioTab.PROGRESS) {
        // Specialized Client Performance & Progress Overview
        if (filteredClients.isEmpty()) {
          item {
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth().testTag("coach_progress_empty_state"),
            ) {
              Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ShowChart,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(36.dp),
                )
                Text(
                  text =
                    if (data.assignedClients.isEmpty()) "No assigned clients yet"
                    else "No clients match your search",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text =
                    if (data.assignedClients.isEmpty())
                      "Once clients choose you as their Coach, their live workouts, milestones, and progress updates will appear here."
                    else "Try adjusting your search or filter.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(filteredClients, key = { "progress_${it.userId}" }) { client ->
            val summary =
              data.clientPerformanceSummaries[client.userId]
                ?: ClientPerformanceSummary(client = client)
            CoachClientProgressCard(
              client = client,
              summary = summary,
              clientPlans = plansByClient[client.userId].orEmpty(),
              latestReport = reportsByClient[client.userId]?.firstOrNull(),
              onInspectDetails = { onInspectClientProgress(client) },
              onSendReport = { onGenerateReportClick(client) },
              onOpenChat = { onOpenChat(client) },
            )
          }
        }

        // Sent Progress Reports Overview
        item {
          ClientProgressReportsSection(
            reports = data.progressReports,
            isCoachView = true,
            onAcknowledgeReport = {},
            onExportMessage = onExportMessage,
          )
        }
      } else {
        // Roster & Plans View
        if (filteredClients.isEmpty()) {
          item {
            Surface(
              shape = MaterialTheme.shapes.large,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth().testTag("coach_clients_empty_state"),
            ) {
              Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Groups,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                  modifier = Modifier.size(36.dp),
                )
                Text(
                  text =
                    if (data.assignedClients.isEmpty()) "No assigned clients yet"
                    else "No clients match your filter",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text =
                    if (data.assignedClients.isEmpty())
                      "Clients can select you from the Coaching Hub directory, or the Admin can assign athletes to your roster."
                    else "Try clearing your search query or switching back to All Clients.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(filteredClients, key = { it.userId }) { client ->
            val clientPlans = plansByClient[client.userId].orEmpty()
            val clientMessages = messagesByClient[client.userId].orEmpty()
            val summary = data.clientPerformanceSummaries[client.userId]
            val isExpanded = expandedClientIds.contains(client.userId)
            AssignedClientCard(
              client = client,
              summary = summary,
              clientPlans = clientPlans,
              clientMessages = clientMessages,
              isExpanded = isExpanded,
              onToggleExpand = {
                expandedClientIds =
                  if (isExpanded) expandedClientIds - client.userId
                  else expandedClientIds + client.userId
              },
              onAssignPlan = { onAssignPlanClick(client) },
              onOpenChat = { onOpenChat(client) },
              onGenerateReport = { onGenerateReportClick(client) },
              onInspectMetrics = { onInspectClientProgress(client) },
              onStartWorkout = onStartWorkout,
              onTogglePlanStatus = onTogglePlanStatus,
            )
          }
        }

        // Recent Assigned Plans Overview
        item {
          Text(
            text = "All Assigned Training Plans ($activePlansCount Active • $completedPlansCount Done)",
            style = MaterialTheme.typography.headlineMedium,
          )
        }

        if (data.coachingPlans.isEmpty()) {
          item {
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "No training plans created yet. Tap \"Assign Plan\" on any client card above to build their first program.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(data.coachingPlans, key = { it.id }) { plan ->
            CoachingPlanCard(
              plan = plan,
              onStartWorkout = { onStartWorkout(plan.title, plan.exercises) },
              onToggleStatus = { onTogglePlanStatus(plan) },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CoachKpiTile(
  icon: ImageVector,
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.size(18.dp),
      )
      Text(
        text = value,
        style = MaterialTheme.typography.headlineMedium,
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

@Composable
private fun AssignedClientCard(
  client: UserProfile,
  summary: ClientPerformanceSummary?,
  clientPlans: List<CoachingPlan>,
  clientMessages: List<CoachingMessage>,
  isExpanded: Boolean,
  onToggleExpand: () -> Unit,
  onAssignPlan: () -> Unit,
  onOpenChat: () -> Unit,
  onGenerateReport: () -> Unit,
  onInspectMetrics: () -> Unit,
  onStartWorkout: (String, List<String>) -> Unit,
  onTogglePlanStatus: (CoachingPlan) -> Unit,
) {
  val activeCount = clientPlans.count { it.status == "active" }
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
    modifier = Modifier.fillMaxWidth().testTag("assigned_client_card_${client.userId}"),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(46.dp),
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
          if (summary != null) {
            Text(
              text =
                "${summary.totalSessions} workouts • ${summary.totalMinutes}m • ${summary.milestones.size} milestones",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
          shape = CircleShape,
          color =
            if (activeCount > 0) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.tertiaryContainer,
        ) {
          Text(
            text = if (activeCount > 0) "$activeCount Active" else "Needs Plan",
            style = MaterialTheme.typography.labelSmall,
            color =
              if (activeCount > 0) MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }

      val latestMessage = clientMessages.lastOrNull()
      if (latestMessage != null) {
        Spacer(modifier = Modifier.height(10.dp))
        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Chat,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(14.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "${latestMessage.senderName}: ${latestMessage.body}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onAssignPlan,
            shape = CircleShape,
            modifier =
              Modifier.weight(1f).heightIn(min = 48.dp).testTag("assign_plan_btn_${client.userId}"),
          ) {
            Icon(
              imageVector = Icons.Filled.Add,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Assign Plan", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }

          FilledTonalButton(
            onClick = onGenerateReport,
            shape = CircleShape,
            modifier =
              Modifier.weight(1f).heightIn(min = 48.dp).testTag("send_report_btn_${client.userId}"),
          ) {
            Icon(
              imageVector = Icons.Filled.Assessment,
              contentDescription = "Generate progress report for ${client.displayName}",
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Report", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = onInspectMetrics,
            shape = CircleShape,
            modifier =
              Modifier.weight(1f).heightIn(min = 48.dp).testTag("roster_metrics_btn_${client.userId}"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ShowChart,
              contentDescription = "View metrics for ${client.displayName}",
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Metrics", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }

          OutlinedButton(
            onClick = onOpenChat,
            shape = CircleShape,
            modifier =
              Modifier.weight(1f).heightIn(min = 48.dp).testTag("chat_client_btn_${client.userId}"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Chat,
              contentDescription = "Message ${client.displayName}",
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              if (clientMessages.isNotEmpty()) "Chat (${clientMessages.size})" else "Chat",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          OutlinedButton(
            onClick = onToggleExpand,
            shape = CircleShape,
            modifier =
              Modifier.weight(1f).heightIn(min = 48.dp).testTag("toggle_client_plans_${client.userId}"),
          ) {
            Text(
              "Plans (${clientPlans.size})",
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
              imageVector = if (isExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
              contentDescription = if (isExpanded) "Collapse client plans" else "Expand client plans",
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }

      AnimatedVisibility(
        visible = isExpanded,
        enter =
          expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
            fadeIn(),
        exit = shrinkVertically() + fadeOut(),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          if (clientPlans.isEmpty()) {
            Text(
              text = "No plans assigned to ${client.displayName} yet.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(top = 4.dp),
            )
          } else {
            clientPlans.forEach { plan ->
              Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(text = plan.title, style = MaterialTheme.typography.titleSmall)
                    Text(
                      text = "${plan.scheduleLabel} • ${plan.exercises.size} exercises • ${plan.status.uppercase()}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  OutlinedButton(
                    onClick = { onTogglePlanStatus(plan) },
                    shape = CircleShape,
                    modifier = Modifier.heightIn(min = 48.dp),
                  ) {
                    Text(if (plan.status == "active") "Done" else "Reopen")
                  }
                  Spacer(modifier = Modifier.width(6.dp))
                  Button(
                    onClick = { onStartWorkout(plan.title, plan.exercises) },
                    shape = CircleShape,
                    modifier = Modifier.heightIn(min = 48.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.PlayArrow,
                      contentDescription = "Preview workout",
                      modifier = Modifier.size(16.dp),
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
}

@Composable
fun CoachingPlanCard(
  plan: CoachingPlan,
  onStartWorkout: () -> Unit,
  onToggleStatus: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = plan.title,
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.weight(1f),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
          shape = CircleShape,
          color =
            if (plan.status == "completed") MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.secondaryContainer,
        ) {
          Text(
            text = plan.status.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = "Client: ${plan.clientName} • Coach: ${plan.coachName} • ${plan.scheduleLabel}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.secondary,
      )
      if (plan.notes.isNotBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = plan.notes,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (plan.exercises.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        plan.exercises.forEach { ex ->
          Text(text = "• $ex", style = MaterialTheme.typography.bodySmall)
        }
      }
      Spacer(modifier = Modifier.height(12.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(
          onClick = onStartWorkout,
          shape = CircleShape,
          modifier = Modifier.weight(1f).heightIn(min = 48.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Start Plan")
        }
        OutlinedButton(
          onClick = onToggleStatus,
          shape = CircleShape,
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(if (plan.status == "active") "Done" else "Reopen")
        }
      }
    }
  }
}

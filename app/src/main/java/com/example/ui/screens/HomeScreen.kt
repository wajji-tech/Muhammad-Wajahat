package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CoachingPlan
import com.example.data.model.MilestoneMetric
import com.example.data.model.UserRole
import com.example.notifications.FormeviaNotificationManager
import com.example.ui.FormeviaFitnessData
import com.example.ui.components.ClientCoachChatCard
import com.example.ui.components.ClientProgressReportsSection
import com.example.ui.components.DirectChatSheet
import com.example.ui.components.DirectChatTarget
import com.example.ui.components.MilestoneProgressSection
import com.example.ui.components.formatUsd

@Composable
fun HomeScreen(
  data: FormeviaFitnessData,
  notificationsEnabled: Boolean,
  onNavigateToWorkouts: () -> Unit,
  onNavigateToCoaching: () -> Unit,
  onNavigateToAdmin: () -> Unit,
  onStartWorkout: (String, List<String>) -> Unit,
  onLogQuickWorkout: (String, Long, Long, String) -> Unit,
  onLogMilestone: (MilestoneMetric, String, Double, Double, String, Long) -> Unit,
  onDeleteMilestone: (String) -> Unit,
  onSendDirectMessage: (String, String, String) -> Unit,
  onAcknowledgeReport: (String) -> Unit,
  onShowMessage: (String) -> Unit,
  onOpenAiAssistant: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showLogDialog by rememberSaveable { mutableStateOf(false) }
  var chatTarget by remember { mutableStateOf<DirectChatTarget?>(null) }
  var hasNotifPermission by remember {
    mutableStateOf(FormeviaNotificationManager.hasNotificationPermission(context))
  }
  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasNotifPermission = granted
      if (granted) {
        onShowMessage("Coaching alerts enabled!")
      }
    }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // Dynamic Admin Announcement Strip
      if (data.storeSettings.announcement.isNotBlank()) {
        item {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.fillMaxWidth().testTag("admin_announcement_banner"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.Campaign,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = data.storeSettings.announcement,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
          }
        }
      }

      // Runtime Notification Permission Prompt for Clients on Android 13+
      if (
        data.effectiveRole == UserRole.CLIENT &&
          notificationsEnabled &&
          Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
          !hasNotifPermission
      ) {
        item {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("enable_notifications_banner"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = "Turn on alerts for new Coach workout plans, reports & messages.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Button(
                onClick = { permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                shape = CircleShape,
                modifier = Modifier.testTag("enable_notifications_btn"),
              ) {
                Text("Allow")
              }
            }
          }
        }
      }

      // Hero Card
      item {
        Box(
          modifier = Modifier.fillMaxWidth().height(210.dp).clip(MaterialTheme.shapes.large)
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_fitness_hero),
            contentDescription = stringResource(R.string.cd_fitness_hero),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.14f), Color.Black.copy(alpha = 0.78f))
                  )
                )
          )
          Column(modifier = Modifier.align(Alignment.BottomStart).padding(18.dp)) {
            Text(
              text = "Welcome back, ${data.profile.displayName}",
              style = MaterialTheme.typography.labelMedium,
              color = Color.White.copy(alpha = 0.85f),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text = data.storeSettings.appTagline,
              style = MaterialTheme.typography.headlineLarge,
              color = Color.White,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = onNavigateToWorkouts,
                shape = CircleShape,
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                  ),
                modifier = Modifier.height(42.dp).testTag("home_explore_workouts_btn"),
              ) {
                Text("Explore Packs", style = MaterialTheme.typography.labelLarge)
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                  imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              }
              if (data.effectiveRole == UserRole.ADMIN) {
                FilledTonalButton(
                  onClick = onNavigateToAdmin,
                  shape = CircleShape,
                  modifier = Modifier.height(42.dp).testTag("home_open_admin_btn"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.AdminPanelSettings,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Admin Panel")
                }
              } else if (data.effectiveRole == UserRole.COACH) {
                FilledTonalButton(
                  onClick = onNavigateToCoaching,
                  shape = CircleShape,
                  modifier = Modifier.height(42.dp).testTag("home_open_coach_dashboard_btn"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Groups,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Coach Studio")
                }
              }
            }
          }
        }
      }

      // Quick Overview Metrics
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          if (data.effectiveRole == UserRole.COACH) {
            MetricTile(
              label = "Assigned Clients",
              value = data.assignedClients.size.toString(),
              modifier = Modifier.weight(1f),
            )
            MetricTile(
              label = "Active Plans",
              value = data.coachingPlans.count { it.status == "active" }.toString(),
              modifier = Modifier.weight(1f),
            )
            MetricTile(
              label = "Sessions",
              value = data.workoutLogs.size.toString(),
              modifier = Modifier.weight(1f),
            )
          } else {
            MetricTile(
              label = "Store Tier",
              value = formatUsd(data.storeSettings.downloadPriceCents),
              modifier = Modifier.weight(1f),
            )
            MetricTile(
              label = "Coach Tier",
              value = formatUsd(data.storeSettings.coachUpgradePriceCents),
              modifier = Modifier.weight(1f),
            )
            MetricTile(
              label = "Sessions",
              value = data.workoutLogs.size.toString(),
              modifier = Modifier.weight(1f),
            )
          }
        }
      }

      // Gemini AI Coach Feature Card
      item {
        Card(
          onClick = onOpenAiAssistant,
          shape = MaterialTheme.shapes.large,
          colors =
            CardDefaults.cardColors(
              containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            ),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth().testTag("home_ai_assistant_card"),
        ) {
          Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              shape = CircleShape,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(44.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = "Formevia AI Coach",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(10.dp),
              )
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Formevia AI Coach",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Text(
                text = "Ask Gemini for form cues, recovery tips, or build a custom workout now.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowForward,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }

      // Coach Quick Roster Preview
      if (data.effectiveRole == UserRole.COACH) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(text = "Your Assigned Clients", style = MaterialTheme.typography.headlineMedium)
            TextButton(onClick = onNavigateToCoaching) { Text("Dashboard") }
          }
        }
        if (data.assignedClients.isEmpty()) {
          item {
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Filled.Groups,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.secondary,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                  text = "No clients assigned yet. Open Coach Studio to view your roster.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(data.assignedClients.take(3), key = { "home_client_${it.userId}" }) { client ->
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surfaceContainerLowest,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Filled.Groups,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(text = client.displayName, style = MaterialTheme.typography.titleSmall)
                  Text(
                    text = "Goal: ${client.fitnessGoal}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                TextButton(
                  onClick = {
                    chatTarget =
                      DirectChatTarget(
                        coachId = data.profile.userId,
                        clientId = client.userId,
                        partnerName = client.displayName.ifBlank { "Client" },
                        partnerSubtitle = "Goal: ${client.fitnessGoal.ifBlank { "General Fitness" }}",
                        partnerRoleLabel = "Client",
                      )
                  },
                  modifier = Modifier.testTag("home_chat_client_${client.userId}"),
                ) {
                  Text("Chat")
                }
                TextButton(onClick = onNavigateToCoaching) { Text("Manage") }
              }
            }
          }
        }
      }

      // Direct Coach Chat Card for Clients on Home Dashboard
      if (data.effectiveRole == UserRole.CLIENT) {
        item {
          val coachListing =
            data.coaches.firstOrNull { it.coachId == data.profile.assignedCoachId }
          val threadMessages =
            data.coachingMessages.filter {
              it.coachId == data.profile.assignedCoachId && it.clientId == data.profile.userId
            }
          ClientCoachChatCard(
            assignedCoachId = data.profile.assignedCoachId,
            assignedCoachName = data.profile.assignedCoachName.ifBlank { "Coach" },
            coachSpecialty = coachListing?.specialty ?: "",
            threadMessages = threadMessages,
            onOpenChat = {
              chatTarget =
                DirectChatTarget(
                  coachId = data.profile.assignedCoachId,
                  clientId = data.profile.userId,
                  partnerName = data.profile.assignedCoachName.ifBlank { "Coach" },
                  partnerSubtitle = coachListing?.specialty ?: "Personal Coach",
                  partnerRoleLabel = "Coach",
                )
            },
            onSelectCoachClick = onNavigateToCoaching,
          )
        }
      }

      // Assigned Coaching Plans Preview
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text =
              if (data.effectiveRole == UserRole.COACH) "Plans You Assigned"
              else "Your Coaching Plans",
            style = MaterialTheme.typography.headlineMedium,
          )
          TextButton(onClick = onNavigateToCoaching) { Text("Open Hub") }
        }
      }

      if (data.coachingPlans.isEmpty()) {
        item {
          Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Text(
                text =
                  if (data.effectiveRole == UserRole.COACH)
                    "No client plans assigned yet"
                  else "Connect with a Coach or unlock a Workout Pack",
                style = MaterialTheme.typography.titleMedium,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text =
                  if (data.effectiveRole == UserRole.COACH)
                    "Open Coaching Hub to build custom weekly programs for your clients."
                  else
                    "Pick a personal coach or upgrade to a Coach Account (${formatUsd(data.storeSettings.coachUpgradePriceCents)}).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(data.coachingPlans.take(3), key = { it.id }) { plan ->
          AssignedPlanRow(
            plan = plan,
            onStart = { onStartWorkout(plan.title, plan.exercises) },
          )
        }
      }

      // Client Fitness Milestones & Progress Chart (Firestore-backed)
      item {
        MilestoneProgressSection(
          milestones = data.fitnessMilestones,
          onLogMilestone = onLogMilestone,
          onDeleteMilestone = onDeleteMilestone,
        )
      }

      // Coach Progress Reports & PDF Summaries
      if (data.effectiveRole == UserRole.CLIENT || data.progressReports.isNotEmpty()) {
        item {
          ClientProgressReportsSection(
            reports = data.progressReports,
            isCoachView = data.effectiveRole == UserRole.COACH,
            onAcknowledgeReport = onAcknowledgeReport,
            onExportMessage = onShowMessage,
          )
        }
      }

      // Workout History + Quick Log
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(text = "Recent Training Logs", style = MaterialTheme.typography.headlineMedium)
          FilledTonalButton(
            onClick = { showLogDialog = true },
            shape = CircleShape,
            modifier = Modifier.testTag("home_log_workout_btn"),
          ) {
            Icon(
              imageVector = Icons.Filled.Add,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text("Log Session")
          }
        }
      }

      if (data.workoutLogs.isEmpty()) {
        item {
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(16.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.FitnessCenter,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
              )
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = "Log your first workout session to build momentum.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(data.workoutLogs.take(5), key = { it.id }) { log ->
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(12.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(text = log.workoutTitle, style = MaterialTheme.typography.titleSmall)
                if (log.note.isNotBlank()) {
                  Text(
                    text = log.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Text(
                text = "${log.durationMinutes}m • ${log.exercisesCompleted} ex",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    }
  }

  if (showLogDialog) {
    QuickLogDialog(
      onDismiss = { showLogDialog = false },
      onSave = { title, mins, exercises, note ->
        onLogQuickWorkout(title, mins, exercises, note)
        showLogDialog = false
      },
    )
  }

  chatTarget?.let { target ->
    DirectChatSheet(
      target = target,
      currentUserId = data.profile.userId,
      messages = data.coachingMessages,
      onSendMessage = { body ->
        onSendDirectMessage(target.coachId, target.clientId, body)
      },
      onDismiss = { chatTarget = null },
      isCoachView = data.effectiveRole == UserRole.COACH,
    )
  }
}

@Composable
private fun MetricTile(label: String, value: String, modifier: Modifier = Modifier) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerLowest,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = modifier,
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(text = value, style = MaterialTheme.typography.headlineMedium)
    }
  }
}

@Composable
private fun AssignedPlanRow(plan: CoachingPlan, onStart: () -> Unit) {
  Card(
    shape = MaterialTheme.shapes.medium,
    colors =
      CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(text = plan.title, style = MaterialTheme.typography.titleMedium)
        Text(
          text = "${plan.scheduleLabel} • Coach: ${plan.coachName}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      FilledTonalButton(onClick = onStart, shape = CircleShape) {
        Icon(
          imageVector = Icons.Filled.PlayArrow,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text("Start")
      }
    }
  }
}

@Composable
private fun QuickLogDialog(
  onDismiss: () -> Unit,
  onSave: (String, Long, Long, String) -> Unit,
) {
  var title by rememberSaveable { mutableStateOf("Full Body Strength") }
  var minsText by rememberSaveable { mutableStateOf("40") }
  var exText by rememberSaveable { mutableStateOf("6") }
  var note by rememberSaveable { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Log Workout Session") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Workout title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = minsText,
            onValueChange = { s -> minsText = s.filter { it.isDigit() }.take(3) },
            label = { Text("Minutes") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = exText,
            onValueChange = { s -> exText = s.filter { it.isDigit() }.take(2) },
            label = { Text("Exercises") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text("Notes (optional)") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            title,
            (minsText.toLongOrNull() ?: 30L).coerceIn(1L, 360L),
            (exText.toLongOrNull() ?: 5L).coerceIn(1L, 100L),
            note,
          )
        },
        enabled = title.isNotBlank(),
      ) {
        Text("Save Log")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

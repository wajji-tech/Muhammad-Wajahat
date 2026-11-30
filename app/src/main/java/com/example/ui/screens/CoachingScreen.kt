package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.ClientPerformanceSummary
import com.example.data.model.CoachListing
import com.example.data.model.CoachingPlan
import com.example.data.model.ProgressReport
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.FormeviaFitnessData
import com.example.ui.components.ClientCoachChatCard
import com.example.ui.components.ClientPerformanceDetailSheet
import com.example.ui.components.DirectChatSheet
import com.example.ui.components.DirectChatTarget
import com.example.ui.components.GenerateProgressReportDialog
import com.example.ui.components.ProgressReportDetailSheet
import com.example.ui.components.formatUsd

@Composable
fun CoachingScreen(
  data: FormeviaFitnessData,
  onUpgradeToCoach: (String, String) -> Unit,
  onSelectCoach: (CoachListing) -> Unit,
  onCreatePlan: (UserProfile, String, String, String, String) -> Unit,
  onSendDirectMessage: (String, String, String) -> Unit,
  onGenerateProgressReport: (UserProfile, String, String, (ProgressReport) -> Unit) -> Unit,
  onStartWorkout: (String, List<String>) -> Unit,
  onTogglePlanStatus: (CoachingPlan) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
  showCoachActivationNotice: Boolean = false,
  onDismissCoachNotice: () -> Unit = {},
) {
  var showCoachUpgradeDialog by rememberSaveable { mutableStateOf(false) }
  var planTargetClient by remember { mutableStateOf<UserProfile?>(null) }
  var reportTargetClient by remember { mutableStateOf<UserProfile?>(null) }
  var generatedReportPreview by remember { mutableStateOf<ProgressReport?>(null) }
  var inspectedClientId by remember { mutableStateOf<String?>(null) }
  var chatTarget by remember { mutableStateOf<DirectChatTarget?>(null) }

  val isCoachOrAdmin =
    data.effectiveRole == UserRole.COACH || data.effectiveRole == UserRole.ADMIN
  val coachFeeText = formatUsd(data.storeSettings.coachUpgradePriceCents)

  if (data.effectiveRole == UserRole.COACH) {
    CoachDashboard(
      data = data,
      onAssignPlanClick = { client -> planTargetClient = client },
      onOpenChat = { client ->
        chatTarget =
          DirectChatTarget(
            coachId = data.profile.userId,
            clientId = client.userId,
            partnerName = client.displayName.ifBlank { "Client" },
            partnerSubtitle = "Goal: ${client.fitnessGoal.ifBlank { "General Fitness" }}",
            partnerRoleLabel = "Client",
          )
      },
      onGenerateReportClick = { client -> reportTargetClient = client },
      onInspectClientProgress = { client -> inspectedClientId = client.userId },
      onStartWorkout = onStartWorkout,
      onTogglePlanStatus = onTogglePlanStatus,
      onExportMessage = onShowMessage,
      modifier = modifier,
    )
  } else {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
      LazyColumn(
        modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item {
          Column {
            Text(
              text = if (isCoachOrAdmin) "Coach Studio" else "Coaching Hub",
              style = MaterialTheme.typography.displayMedium,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
              text =
                if (isCoachOrAdmin)
                  "Build custom client programs and track athlete progress."
                else
                  "Train 1-on-1 with a certified Formevia coach or unlock your own Coach Account.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        if (showCoachActivationNotice && data.effectiveRole == UserRole.CLIENT) {
          item {
            Card(
              shape = MaterialTheme.shapes.large,
              colors =
                CardDefaults.cardColors(
                  containerColor = MaterialTheme.colorScheme.secondaryContainer
                ),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
              modifier = Modifier.fillMaxWidth().testTag("coach_verification_notice_card"),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "Coach Portal Verification",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                  )
                }
                Text(
                  text =
                    "Signed in as ${data.profile.email.ifBlank { data.profile.displayName }}. Your Firebase role is verified as Client — unlock the $coachFeeText Coach Account below or request Admin approval.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.End,
                ) {
                  TextButton(
                    onClick = onDismissCoachNotice,
                    modifier = Modifier.testTag("dismiss_coach_notice_btn"),
                  ) {
                    Text("Continue as Client")
                  }
                }
              }
            }
          }
        }

        // Client Upgrade Banner (only shown for Clients)
        if (data.effectiveRole == UserRole.CLIENT) {
          item {
            Card(
              shape = MaterialTheme.shapes.large,
              colors =
                CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
              modifier = Modifier.fillMaxWidth().testTag("coach_upgrade_card"),
            ) {
              Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(
                    imageVector = Icons.Filled.WorkspacePremium,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = "Become a Formevia Coach • $coachFeeText",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                  )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                  text =
                    "Separate Coaching Account unlocks Coach Studio, client roster management, and custom training plan creation.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                  onClick = { showCoachUpgradeDialog = true },
                  shape = CircleShape,
                  modifier = Modifier.fillMaxWidth().height(48.dp).testTag("upgrade_to_coach_btn"),
                ) {
                  Text("Unlock Coach Account • $coachFeeText")
                }
              }
            }
          }

          // Direct Coach Chat for Clients with an Assigned Coach
          if (data.profile.assignedCoachId.isNotBlank()) {
            item {
              val coachListing =
                data.coaches.firstOrNull { it.coachId == data.profile.assignedCoachId }
              val threadMessages =
                data.coachingMessages.filter {
                  it.coachId == data.profile.assignedCoachId &&
                    it.clientId == data.profile.userId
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
                onSelectCoachClick = {},
              )
            }
          }

          // Assigned Coach & Directory
          item {
            Text(text = "Select Your Coach", style = MaterialTheme.typography.headlineMedium)
          }
          if (data.coaches.isEmpty()) {
            item {
              Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "No active coaches listed yet. Coaches appear here once upgraded or approved by Admin.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(16.dp),
                )
              }
            }
          } else {
            items(data.coaches, key = { it.coachId }) { coach ->
              val isMine = data.profile.assignedCoachId == coach.coachId
              Card(
                shape = MaterialTheme.shapes.medium,
                colors =
                  CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                  ),
                border =
                  BorderStroke(
                    1.dp,
                    if (isMine) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outlineVariant,
                  ),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(text = coach.displayName, style = MaterialTheme.typography.titleMedium)
                    Text(
                      text = coach.specialty,
                      style = MaterialTheme.typography.labelMedium,
                      color = MaterialTheme.colorScheme.secondary,
                    )
                    if (coach.bio.isNotBlank()) {
                      Text(
                        text = coach.bio,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  if (isMine) {
                    Surface(
                      shape = CircleShape,
                      color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                      Text(
                        text = "YOUR COACH",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                      )
                    }
                  } else {
                    FilledTonalButton(
                      onClick = { onSelectCoach(coach) },
                      shape = CircleShape,
                    ) {
                      Text("Choose")
                    }
                  }
                }
              }
            }
          }
        }

        // Coaching Plans List
        item {
          Text(
            text = if (isCoachOrAdmin) "Assigned Training Plans" else "Plans From Your Coach",
            style = MaterialTheme.typography.headlineMedium,
          )
        }

        if (data.coachingPlans.isEmpty()) {
          item {
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "No coaching plans yet.",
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

  if (showCoachUpgradeDialog) {
    CoachUpgradeDialog(
      feeText = coachFeeText,
      onDismiss = { showCoachUpgradeDialog = false },
      onConfirm = { specialty, bio ->
        onUpgradeToCoach(specialty, bio)
        showCoachUpgradeDialog = false
      },
    )
  }

  planTargetClient?.let { client ->
    CreatePlanDialog(
      clientName = client.displayName,
      onDismiss = { planTargetClient = null },
      onSave = { title, notes, exercises, schedule ->
        onCreatePlan(client, title, notes, exercises, schedule)
        planTargetClient = null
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

  reportTargetClient?.let { client ->
    GenerateProgressReportDialog(
      clientName = client.displayName.ifBlank { "Client" },
      fitnessGoal = client.fitnessGoal.ifBlank { "General Fitness" },
      onDismiss = { reportTargetClient = null },
      onSend = { title, recommendation ->
        onGenerateProgressReport(client, title, recommendation) { created ->
          generatedReportPreview = created
        }
        reportTargetClient = null
      },
    )
  }

  generatedReportPreview?.let { report ->
    ProgressReportDetailSheet(
      report = report,
      isCoachView = true,
      onAcknowledge = {},
      onExportMessage = onShowMessage,
      onDismiss = { generatedReportPreview = null },
    )
  }

  inspectedClientId?.let { targetClientId ->
    val client = data.assignedClients.firstOrNull { it.userId == targetClientId }
    if (client != null) {
      val summary =
        data.clientPerformanceSummaries[targetClientId]
          ?: ClientPerformanceSummary(client = client)
      ClientPerformanceDetailSheet(
        summary = summary,
        clientPlans = data.coachingPlans.filter { it.clientId == targetClientId },
        clientReports = data.progressReports.filter { it.clientId == targetClientId },
        onOpenChat = {
          chatTarget =
            DirectChatTarget(
              coachId = data.profile.userId,
              clientId = client.userId,
              partnerName = client.displayName.ifBlank { "Client" },
              partnerSubtitle = "Goal: ${client.fitnessGoal.ifBlank { "General Fitness" }}",
              partnerRoleLabel = "Client",
            )
        },
        onSendReport = { reportTargetClient = client },
        onDismiss = { inspectedClientId = null },
      )
    }
  }
}

@Composable
private fun CoachUpgradeDialog(
  feeText: String,
  onDismiss: () -> Unit,
  onConfirm: (String, String) -> Unit,
) {
  var specialty by rememberSaveable { mutableStateOf("Strength & Hypertrophy") }
  var bio by rememberSaveable { mutableStateOf("Helping Formevia athletes build lasting strength.") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Coach Account Upgrade • $feeText") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Unlock your separate Formevia Coach account and public directory listing via Stripe Checkout.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
          value = specialty,
          onValueChange = { specialty = it },
          label = { Text("Coaching Specialty") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = bio,
          onValueChange = { bio = it },
          label = { Text("Short Coach Bio") },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(specialty, bio) },
        modifier = Modifier.testTag("confirm_coach_upgrade_btn"),
      ) {
        Text("Checkout • $feeText")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun CreatePlanDialog(
  clientName: String,
  onDismiss: () -> Unit,
  onSave: (String, String, String, String) -> Unit,
) {
  var title by rememberSaveable { mutableStateOf("") }
  var schedule by rememberSaveable { mutableStateOf("Mon / Wed / Fri") }
  var notes by rememberSaveable { mutableStateOf("") }
  var exercises by rememberSaveable {
    mutableStateOf("Goblet Squat • 4x10\nPush-Up Tempo • 3x12\nPlank Hold • 3x45s")
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Assign Plan to $clientName") },
    text = {
      Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Plan Title") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = schedule,
          onValueChange = { schedule = it },
          label = { Text("Schedule") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = exercises,
          onValueChange = { exercises = it },
          label = { Text("Exercises (one per line)") },
          maxLines = 4,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("Coach Notes") },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(title, notes, exercises, schedule) },
        enabled = title.isNotBlank(),
      ) {
        Text("Assign")
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

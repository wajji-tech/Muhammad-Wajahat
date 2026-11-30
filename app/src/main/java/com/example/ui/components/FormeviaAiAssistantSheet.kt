package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ai.AiChatUiState
import com.example.ai.AiWorkoutPlanUiState
import com.example.data.model.UserRole

private enum class AiSheetTab(val label: String) {
  CHAT("Ask AI Coach"),
  BUILDER("Workout Builder"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FormeviaAiAssistantSheet(
  userRole: UserRole,
  fitnessGoal: String,
  chatState: AiChatUiState,
  workoutPlanState: AiWorkoutPlanUiState,
  onAskQuestion: (String) -> Unit,
  onGenerateWorkoutPlan: (goal: String, focus: String, durationMinutes: Int, equipment: String) -> Unit,
  onStartGeneratedWorkout: (title: String, exercises: List<String>) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var selectedTab by rememberSaveable { mutableStateOf(AiSheetTab.CHAT) }
  var promptInput by rememberSaveable { mutableStateOf("") }
  var lastPromptSent by rememberSaveable { mutableStateOf("") }

  var selectedFocus by rememberSaveable { mutableStateOf("Strength & Hypertrophy") }
  var selectedDuration by rememberSaveable { mutableIntStateOf(30) }
  var selectedEquipment by rememberSaveable { mutableStateOf("Dumbbells") }

  val quickPrompts =
    if (userRole == UserRole.COACH) {
      listOf(
        "How should I structure a deload week for strength clients?",
        "Give me 3 cues to fix squat depth & bracing",
        "Suggest progression milestones for my athletes",
      )
    } else {
      listOf(
        "Analyze my current progress & suggest my next focus",
        "Give me a 5-minute dynamic warm-up before lifting",
        "How can I improve recovery between hard sessions?",
      )
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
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
        Row(verticalAlignment = Alignment.CenterVertically) {
          Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(40.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.AutoAwesome,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.padding(9.dp),
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column {
            Text(text = "Formevia AI Coach", style = MaterialTheme.typography.titleLarge)
            Text(
              text = "Powered by Gemini • Personalized to your training",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("ai_sheet_close_btn"),
        ) {
          Icon(imageVector = Icons.Filled.Close, contentDescription = "Close AI Assistant")
        }
      }

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        AiSheetTab.entries.forEachIndexed { index, tab ->
          SegmentedButton(
            selected = selectedTab == tab,
            onClick = { selectedTab = tab },
            shape = SegmentedButtonDefaults.itemShape(index = index, count = AiSheetTab.entries.size),
            modifier = Modifier.testTag("ai_tab_${tab.name.lowercase()}"),
          ) {
            Text(tab.label)
          }
        }
      }

      if (selectedTab == AiSheetTab.CHAT) {
        Text(
          text = "Quick Prompts",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          quickPrompts.forEachIndexed { index, suggestion ->
            AssistChip(
              onClick = {
                promptInput = suggestion
                lastPromptSent = suggestion
                onAskQuestion(suggestion)
              },
              label = { Text(suggestion, maxLines = 1) },
              modifier = Modifier.testTag("ai_quick_prompt_$index"),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = promptInput,
            onValueChange = { promptInput = it },
            label = { Text("Ask about workouts, form, or recovery") },
            maxLines = 3,
            modifier = Modifier.weight(1f).testTag("ai_prompt_input"),
          )
          FilledIconButton(
            onClick = {
              val trimmed = promptInput.trim()
              if (trimmed.isNotEmpty()) {
                lastPromptSent = trimmed
                onAskQuestion(trimmed)
              }
            },
            enabled = promptInput.isNotBlank() && chatState !is AiChatUiState.Loading,
            modifier = Modifier.size(48.dp).testTag("ai_send_prompt_btn"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.Send,
              contentDescription = "Send prompt to Gemini AI",
            )
          }
        }

        when (chatState) {
          is AiChatUiState.Idle -> {
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text =
                  "Ask anything about your workouts, milestones, or coaching goals — Gemini streams tailored guidance using your Formevia activity.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(14.dp),
              )
            }
          }
          is AiChatUiState.Loading -> {
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                  text = "Formevia AI is thinking...",
                  style = MaterialTheme.typography.bodyMedium,
                )
              }
            }
          }
          is AiChatUiState.Streaming -> {
            AiResponseCard(
              text = chatState.text,
              isStreaming = true,
            )
          }
          is AiChatUiState.Success -> {
            AiResponseCard(
              text = chatState.text,
              isStreaming = false,
            )
          }
          is AiChatUiState.Error -> {
            AiErrorBanner(
              message = chatState.message,
              onRetry = {
                if (lastPromptSent.isNotBlank()) {
                  onAskQuestion(lastPromptSent)
                }
              },
            )
          }
        }
      } else {
        Text(
          text = "Focus Area",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf("Strength & Hypertrophy", "Metabolic HIIT", "Core & Mobility", "Full Body")
            .forEach { focus ->
              FilterChip(
                selected = selectedFocus == focus,
                onClick = { selectedFocus = focus },
                label = { Text(focus) },
              )
            }
        }

        Text(
          text = "Duration",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(20, 30, 45).forEach { mins ->
            FilterChip(
              selected = selectedDuration == mins,
              onClick = { selectedDuration = mins },
              leadingIcon = {
                Icon(
                  imageVector = Icons.Filled.Schedule,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
              },
              label = { Text("$mins min") },
            )
          }
        }

        Text(
          text = "Equipment",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf("Bodyweight", "Dumbbells", "Full Gym").forEach { eq ->
            FilterChip(
              selected = selectedEquipment == eq,
              onClick = { selectedEquipment = eq },
              label = { Text(eq) },
            )
          }
        }

        Button(
          onClick = {
            onGenerateWorkoutPlan(
              fitnessGoal.ifBlank { "Build Lean Strength" },
              selectedFocus,
              selectedDuration,
              selectedEquipment,
            )
          },
          enabled = workoutPlanState !is AiWorkoutPlanUiState.Loading,
          shape = CircleShape,
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("ai_generate_workout_btn"),
        ) {
          if (workoutPlanState is AiWorkoutPlanUiState.Loading) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Building Custom Workout...")
          } else {
            Icon(
              imageVector = Icons.Filled.AutoAwesome,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Generate AI Workout")
          }
        }

        when (workoutPlanState) {
          is AiWorkoutPlanUiState.Idle -> Unit
          is AiWorkoutPlanUiState.Loading -> Unit
          is AiWorkoutPlanUiState.Success -> {
            val plan = workoutPlanState.plan
            Card(
              shape = MaterialTheme.shapes.large,
              colors =
                CardDefaults.cardColors(
                  containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                ),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
              modifier = Modifier.fillMaxWidth().testTag("ai_generated_plan_card"),
            ) {
              Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(text = plan.title, style = MaterialTheme.typography.titleLarge)
                Text(
                  text = "${plan.focusArea} • ${plan.durationMinutes} min",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
                if (plan.coachingCue.isNotBlank()) {
                  Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text(
                      text = "Coach Cue: ${plan.coachingCue}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSecondaryContainer,
                      modifier = Modifier.padding(10.dp),
                    )
                  }
                }
                plan.exercises.forEachIndexed { idx, exercise ->
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                      imageVector = Icons.Filled.FitnessCenter,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                      text = "${idx + 1}. $exercise",
                      style = MaterialTheme.typography.bodyMedium,
                    )
                  }
                }
                Button(
                  onClick = { onStartGeneratedWorkout(plan.title, plan.exercises) },
                  shape = CircleShape,
                  modifier =
                    Modifier.fillMaxWidth()
                      .height(48.dp)
                      .testTag("ai_start_generated_workout_btn"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Start Workout Now")
                }
              }
            }
          }
          is AiWorkoutPlanUiState.Error -> {
            AiErrorBanner(
              message = workoutPlanState.message,
              onRetry = {
                onGenerateWorkoutPlan(
                  fitnessGoal.ifBlank { "Build Lean Strength" },
                  selectedFocus,
                  selectedDuration,
                  selectedEquipment,
                )
              },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun AiResponseCard(text: String, isStreaming: Boolean) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp).testTag("ai_response_card"),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.AutoAwesome,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = if (isStreaming) "Formevia AI (streaming...)" else "Formevia AI",
          style = MaterialTheme.typography.labelMedium,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun AiErrorBanner(message: String, onRetry: () -> Unit) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.errorContainer,
    modifier = Modifier.fillMaxWidth().testTag("ai_error_banner"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Filled.ErrorOutline,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onErrorContainer,
          modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = message,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onErrorContainer,
        )
      }
      OutlinedButton(
        onClick = onRetry,
        shape = CircleShape,
        modifier = Modifier.height(40.dp).testTag("ai_retry_btn"),
      ) {
        Icon(
          imageVector = Icons.Filled.Refresh,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Retry")
      }
    }
  }
}

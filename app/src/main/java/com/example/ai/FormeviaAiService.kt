package com.example.ai

import android.util.Log
import com.example.data.model.UserRole
import com.example.ui.FormeviaFitnessData
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "FormeviaAiService"
private const val MODEL_ID = "gemini-3.8-flash"
private const val AI_TIMEOUT_MS = 60_000L

sealed interface AiChatUiState {
  data object Idle : AiChatUiState
  data object Loading : AiChatUiState
  data class Streaming(val text: String) : AiChatUiState
  data class Success(val text: String) : AiChatUiState
  data class Error(val message: String) : AiChatUiState
}

data class AiGeneratedWorkoutPlan(
  val title: String,
  val focusArea: String,
  val durationMinutes: Int,
  val coachingCue: String,
  val exercises: List<String>,
)

sealed interface AiWorkoutPlanUiState {
  data object Idle : AiWorkoutPlanUiState
  data object Loading : AiWorkoutPlanUiState
  data class Success(val plan: AiGeneratedWorkoutPlan) : AiWorkoutPlanUiState
  data class Error(val message: String) : AiWorkoutPlanUiState
}

class FormeviaAiService {

  private val chatModel by lazy {
    Firebase.ai.generativeModel(
      modelName = MODEL_ID,
      systemInstruction =
        content {
          text(
            "You are Formevia AI, a supportive, concise fitness and strength coaching assistant inside the Formevia app. " +
              "Give safe, practical, evidence-based workout, recovery, and nutrition guidance tailored to the user's profile, " +
              "logged workouts, and milestones. Keep formatting clean with short bullet points. Never diagnose medical conditions."
          )
        },
    )
  }

  private val workoutPlanSchema =
    Schema.obj(
      properties =
        mapOf(
          "title" to Schema.string(description = "Short motivating title for the workout session"),
          "focusArea" to
            Schema.string(description = "Primary training focus, e.g. Upper Body Strength or HIIT"),
          "durationMinutes" to Schema.integer(description = "Estimated workout duration in minutes"),
          "coachingCue" to
            Schema.string(description = "One practical form or pacing tip for the session"),
          "exercises" to
            Schema.array(
              items =
                Schema.string(
                  description = "Exercise line formatted like 'Goblet Squat • 4 sets x 10 reps'"
                ),
              description = "4 to 6 sequential exercises with sets and reps or duration",
            ),
        )
    )

  private val workoutPlanModel by lazy {
    Firebase.ai.generativeModel(
      modelName = MODEL_ID,
      generationConfig =
        generationConfig {
          responseMimeType = "application/json"
          responseSchema = workoutPlanSchema
        },
    )
  }

  fun buildUserContextSummary(data: FormeviaFitnessData): String {
    val latestMilestones =
      data.fitnessMilestones
        .groupBy { it.metricKey }
        .values
        .mapNotNull { group -> group.maxByOrNull { it.recordedDateMillis } }
        .joinToString("; ") { "${it.metricLabel}: ${it.value} ${it.unit}" }
    val recentLogs =
      data.workoutLogs.take(5).joinToString("; ") {
        "${it.workoutTitle} (${it.durationMinutes} min)"
      }
    val unlockedTitles =
      data.workoutPacks
        .filter { it.id in data.unlockedPackIds }
        .joinToString(", ") { it.title }
    val roleLine =
      if (data.effectiveRole == UserRole.COACH) {
        "Role: Coach managing ${data.assignedClients.size} assigned client(s)"
      } else {
        "Role: ${data.effectiveRole.label}"
      }
    return buildString {
      appendLine("User: ${data.profile.displayName.ifBlank { "Athlete" }} ($roleLine)")
      appendLine("Fitness Goal: ${data.profile.fitnessGoal.ifBlank { "General Fitness" }}")
      if (data.profile.assignedCoachName.isNotBlank()) {
        appendLine("Assigned Coach: ${data.profile.assignedCoachName}")
      }
      if (unlockedTitles.isNotBlank()) {
        appendLine("Unlocked Packs: $unlockedTitles")
      }
      if (recentLogs.isNotBlank()) {
        appendLine("Recent Workouts: $recentLogs")
      }
      if (latestMilestones.isNotBlank()) {
        appendLine("Latest Milestones: $latestMilestones")
      }
    }.trim()
  }

  fun streamCoachingAnswer(userPrompt: String, contextSummary: String): Flow<AiChatUiState> = flow {
    emit(AiChatUiState.Loading)
    val fullPrompt =
      buildString {
        if (contextSummary.isNotBlank()) {
          appendLine("Athlete Context:")
          appendLine(contextSummary)
          appendLine()
        }
        append("Question: ")
        append(userPrompt.trim())
      }
    val accumulated = StringBuilder()
    try {
      withTimeout(AI_TIMEOUT_MS) {
        chatModel.generateContentStream(fullPrompt).collect { chunk ->
          val chunkText = chunk.text.orEmpty()
          if (chunkText.isNotEmpty()) {
            accumulated.append(chunkText)
            emit(AiChatUiState.Streaming(accumulated.toString()))
          }
        }
      }
      val finalText = accumulated.toString().trim()
      if (finalText.isNotBlank()) {
        emit(AiChatUiState.Success(finalText))
      } else {
        emit(AiChatUiState.Error("Gemini returned an empty response. Please try again."))
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Streaming AI response timed out", e)
      emit(AiChatUiState.Error("Request timed out after 60 seconds. Please try again."))
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Firebase AI streaming failed", e)
      emit(AiChatUiState.Error(e.localizedMessage ?: "Failed to get response from Gemini."))
    }
  }

  suspend fun generateStructuredWorkoutPlan(
    goal: String,
    focus: String,
    durationMinutes: Int,
    equipment: String,
    contextSummary: String,
  ): Result<AiGeneratedWorkoutPlan> {
    return try {
      val prompt =
        buildString {
          appendLine("Create a tailored workout session as JSON.")
          appendLine("Goal: $goal")
          appendLine("Focus Area: $focus")
          appendLine("Target Duration: $durationMinutes minutes")
          appendLine("Available Equipment: $equipment")
          if (contextSummary.isNotBlank()) {
            appendLine("Athlete Context: $contextSummary")
          }
          appendLine(
            "Return 4 to 6 clear exercises formatted as 'Exercise Name • sets x reps' or duration."
          )
        }
      val response = withTimeout(AI_TIMEOUT_MS) { workoutPlanModel.generateContent(prompt) }
      val jsonText =
        response.text?.takeIf { it.isNotBlank() }
          ?: return Result.failure(IllegalStateException("Gemini returned an empty workout plan."))
      val json = JSONObject(jsonText)
      val title = json.optString("title", "$focus Session").ifBlank { "$focus Session" }
      val focusArea = json.optString("focusArea", focus).ifBlank { focus }
      val mins = json.optInt("durationMinutes", durationMinutes).coerceIn(10, 120)
      val cue =
        json.optString("coachingCue", "Control the eccentric phase and rest 60–90 seconds.")
      val exercisesArray = json.getJSONArray("exercises")
      val exercises =
        (0 until exercisesArray.length())
          .mapNotNull { idx -> exercisesArray.optString(idx).trim().takeIf { it.isNotEmpty() } }
      if (exercises.isEmpty()) {
        return Result.failure(IllegalStateException("Generated plan contained no exercises."))
      }
      Result.success(
        AiGeneratedWorkoutPlan(
          title = title,
          focusArea = focusArea,
          durationMinutes = mins,
          coachingCue = cue,
          exercises = exercises,
        )
      )
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Structured workout plan timed out", e)
      Result.failure(
        IllegalStateException("Workout generation timed out after 60 seconds. Please try again.", e)
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Structured workout generation failed", e)
      Result.failure(e)
    }
  }
}

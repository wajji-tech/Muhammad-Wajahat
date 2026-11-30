package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val wireValue: String, val label: String) {
  CLIENT("client", "Client"),
  COACH("coach", "Coach"),
  ADMIN("admin", "Admin");

  companion object {
    fun fromWire(raw: String?): UserRole =
      entries.firstOrNull { it.wireValue == raw } ?: CLIENT
  }
}

@Keep
@IgnoreExtraProperties
data class StoreSettings(
  @DocumentId val id: String = "store_settings",
  val appTagline: String = "Formevia • Train With Purpose",
  val announcement: String = "Play & App Store ($2.00) • Coach Tier ($5.99) • In-App Workout Packs",
  val downloadPriceCents: Long = 200L,
  val coachUpgradePriceCents: Long = 599L,
  val updatedBy: String = "",
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val email: String = "",
  val role: String = UserRole.CLIENT.wireValue,
  val coachFeePaid: Boolean = false,
  val assignedCoachId: String = "",
  val assignedCoachName: String = "",
  val fitnessGoal: String = "Build Lean Strength",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val roleEnum: UserRole
    get() = UserRole.fromWire(role)
}

@Keep
@IgnoreExtraProperties
data class CoachListing(
  @DocumentId val id: String = "",
  val coachId: String = "",
  val displayName: String = "",
  val specialty: String = "Strength & Conditioning",
  val bio: String = "",
  val active: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WorkoutPack(
  @DocumentId val id: String = "",
  val title: String = "",
  val subtitle: String = "",
  val category: String = "Strength",
  val difficulty: String = "Intermediate",
  val durationWeeks: Long = 6L,
  val priceCents: Long = 999L,
  val exercises: List<String> = emptyList(),
  val imageKey: String = "strength",
  val published: Boolean = true,
  val createdBy: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PurchaseRecord(
  @DocumentId val id: String = "",
  val userId: String = "",
  val userEmail: String = "",
  val userName: String = "",
  val purchaseType: String = "workout_pack", // "coach_upgrade" or "workout_pack"
  val itemId: String = "",
  val itemTitle: String = "",
  val amountCents: Long = 0L,
  val status: String = "completed",
  val paymentProvider: String = "in_app", // "stripe", "free", "admin_grant", "in_app"
  val paymentIntentId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CoachingPlan(
  @DocumentId val id: String = "",
  val coachId: String = "",
  val coachName: String = "",
  val clientId: String = "",
  val clientName: String = "",
  val title: String = "",
  val notes: String = "",
  val exercises: List<String> = emptyList(),
  val scheduleLabel: String = "Mon / Wed / Fri",
  val status: String = "active",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WorkoutLog(
  @DocumentId val id: String = "",
  val userId: String = "",
  val workoutTitle: String = "",
  val durationMinutes: Long = 30L,
  val exercisesCompleted: Long = 4L,
  val note: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

enum class MilestoneMetric(
  val wireValue: String,
  val label: String,
  val defaultTitle: String,
  val defaultUnit: String,
  val defaultTarget: Double,
  val lowerIsBetter: Boolean = false,
) {
  STRENGTH_PR("strength_pr", "Strength PR", "Bench Press 1RM", "kg", 100.0, false),
  BODY_WEIGHT("body_weight", "Body Weight", "Body Weight", "kg", 75.0, true),
  CARDIO_TIME("cardio_time", "Cardio Pace", "5K Run Time", "min", 24.0, true),
  WEEKLY_VOLUME("weekly_volume", "Weekly Volume", "Weekly Training", "min", 180.0, false);

  companion object {
    fun fromWire(raw: String?): MilestoneMetric =
      entries.firstOrNull { it.wireValue == raw } ?: STRENGTH_PR
  }
}

@Keep
@IgnoreExtraProperties
data class FitnessMilestone(
  @DocumentId val id: String = "",
  val userId: String = "",
  val metricKey: String = MilestoneMetric.STRENGTH_PR.wireValue,
  val metricLabel: String = MilestoneMetric.STRENGTH_PR.defaultTitle,
  val unit: String = MilestoneMetric.STRENGTH_PR.defaultUnit,
  val value: Double = 0.0,
  val targetValue: Double = MilestoneMetric.STRENGTH_PR.defaultTarget,
  val note: String = "",
  val recordedDateMillis: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
) {
  val metricEnum: MilestoneMetric
    get() = MilestoneMetric.fromWire(metricKey)
}

@Keep
@IgnoreExtraProperties
data class CoachingMessage(
  @DocumentId val id: String = "",
  val threadId: String = "",
  val coachId: String = "",
  val clientId: String = "",
  val senderId: String = "",
  val senderName: String = "",
  val senderRole: String = UserRole.CLIENT.wireValue,
  val participantUids: List<String> = emptyList(),
  val body: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ProgressReport(
  @DocumentId val id: String = "",
  val coachId: String = "",
  val coachName: String = "",
  val clientId: String = "",
  val clientName: String = "",
  val title: String = "",
  val summaryText: String = "",
  val coachRecommendation: String = "",
  val workoutsLoggedCount: Long = 0L,
  val totalMinutesTrained: Long = 0L,
  val activePlansCount: Long = 0L,
  val completedPlansCount: Long = 0L,
  val milestoneHighlights: List<String> = emptyList(),
  val acknowledgedByClient: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

data class ClientPerformanceSummary(
  val client: UserProfile,
  val workoutLogs: List<WorkoutLog> = emptyList(),
  val milestones: List<FitnessMilestone> = emptyList(),
) {
  val totalSessions: Int
    get() = workoutLogs.size

  val totalMinutes: Long
    get() = workoutLogs.sumOf { it.durationMinutes }

  val latestWorkout: WorkoutLog?
    get() = workoutLogs.firstOrNull()

  val milestoneSeriesByMetric: Map<MilestoneMetric, List<FitnessMilestone>>
    get() =
      milestones
        .groupBy { it.metricEnum }
        .mapValues { (_, list) -> list.sortedBy { it.recordedDateMillis } }
}

object FormeviaConstants {
  const val OWNER_ADMIN_EMAIL = "bugxprof@gmail.com"
}

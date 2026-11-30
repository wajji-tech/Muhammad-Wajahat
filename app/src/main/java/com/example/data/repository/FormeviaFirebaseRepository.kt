package com.example.data.repository

import com.example.data.model.CoachListing
import com.example.data.model.CoachingMessage
import com.example.data.model.CoachingPlan
import com.example.data.model.FitnessMilestone
import com.example.data.model.FormeviaConstants
import com.example.data.model.MilestoneMetric
import com.example.data.model.ProgressReport
import com.example.data.model.PurchaseRecord
import com.example.data.model.StoreSettings
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.model.WorkoutLog
import com.example.data.model.WorkoutPack
import java.util.Locale
import kotlin.math.abs
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import com.example.data.model.ClientPerformanceSummary

class FormeviaFirebaseRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {

  private fun requireUser(): FirebaseUser {
    return auth.currentUser
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  private fun requireUserId(): String = requireUser().uid

  fun isBootstrappedOwner(email: String?, emailVerified: Boolean): Boolean =
    emailVerified && email.equals(FormeviaConstants.OWNER_ADMIN_EMAIL, ignoreCase = true)

  suspend fun ensureUserAndBootstrapIfOwner(): Result<UserProfile> {
    val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
    val uid = user.uid
    val userPath = "users/$uid"
    return try {
      val docRef = db.collection("users").document(uid)
      val existingSnap = docRef.get().await()
      val isOwnerEmail = isBootstrappedOwner(user.email, user.isEmailVerified)

      val profile =
        if (!existingSnap.exists()) {
          val initialRole =
            if (isOwnerEmail) UserRole.ADMIN.wireValue else UserRole.CLIENT.wireValue
          val displayName =
            (user.displayName?.takeIf { it.isNotBlank() }
                ?: user.email?.substringBefore("@")
                ?: "Athlete")
              .take(60)
          val email = (user.email ?: "athlete@formevia.app").take(120)
          val payload =
            mapOf(
              "userId" to uid,
              "displayName" to displayName,
              "email" to email,
              "role" to initialRole,
              "coachFeePaid" to false,
              "assignedCoachId" to "",
              "assignedCoachName" to "",
              "fitnessGoal" to "Build Lean Strength",
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          docRef.set(payload).await()
          UserProfile(
            id = uid,
            userId = uid,
            displayName = displayName,
            email = email,
            role = initialRole,
          )
        } else {
          existingSnap.toObject(
            UserProfile::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          ) ?: UserProfile(id = uid, userId = uid)
        }

      if (isOwnerEmail || profile.roleEnum == UserRole.ADMIN) {
        bootstrapAdminDefaults(uid, user.email ?: FormeviaConstants.OWNER_ADMIN_EMAIL)
      }
      Result.success(profile)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, userPath)
      Result.failure(e)
    }
  }

  private suspend fun bootstrapAdminDefaults(adminUid: String, adminEmail: String) {
    val adminDoc = db.collection("admins").document(adminUid)
    if (!adminDoc.get().await().exists()) {
      adminDoc
        .set(
          mapOf(
            "uid" to adminUid,
            "email" to adminEmail.take(120),
            "grantedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
    }

    val settingsDoc = db.collection("app_config").document("store_settings")
    val settingsSnap = settingsDoc.get().await()
    if (!settingsSnap.exists()) {
      settingsDoc
        .set(
          mapOf(
            "appTagline" to "Formevia • Train With Purpose",
            "announcement" to
              "Store Download: $2.00 • Coach Tier: $5.99 • Custom Workout Packs Available",
            "downloadPriceCents" to 200L,
            "coachUpgradePriceCents" to 599L,
            "updatedBy" to adminUid,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
    } else {
      val currentDl = settingsSnap.getLong("downloadPriceCents")
      val currentCoach = settingsSnap.getLong("coachUpgradePriceCents")
      val currentAnnouncement = settingsSnap.getString("announcement").orEmpty()
      if (currentDl == 500L && currentCoach == 1500L) {
        val updates =
          mutableMapOf<String, Any>(
            "downloadPriceCents" to 200L,
            "coachUpgradePriceCents" to 599L,
            "updatedBy" to adminUid,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        if (currentAnnouncement.contains("$5.00") || currentAnnouncement.contains("$15.00")) {
          updates["announcement"] =
            "Store Download: $2.00 • Coach Tier: $5.99 • Custom Workout Packs Available"
        }
        settingsDoc.update(updates).await()
      }
    }

    val existingPacks = db.collection("workout_packs").limit(1).get().await()
    if (existingPacks.isEmpty) {
      val starterPacks =
        listOf(
          "pack_foundational_strength" to
            mapOf(
              "title" to "Foundational Strength 8W",
              "subtitle" to "Progressive barbell & dumbbell hypertrophy split",
              "category" to "Strength",
              "difficulty" to "Intermediate",
              "durationWeeks" to 8L,
              "priceCents" to 1299L,
              "exercises" to
                listOf(
                  "Barbell Back Squat • 4 sets x 6 reps",
                  "Incline Dumbbell Press • 4 sets x 8 reps",
                  "Romanian Deadlift • 3 sets x 10 reps",
                  "Weighted Pull-Up • 3 sets x 8 reps",
                ),
              "imageKey" to "strength",
              "published" to true,
              "createdBy" to adminUid,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          "pack_metabolic_hiit" to
            mapOf(
              "title" to "Metabolic HIIT Burn",
              "subtitle" to "25-minute high-output conditioning & core finisher",
              "category" to "HIIT",
              "difficulty" to "All Levels",
              "durationWeeks" to 4L,
              "priceCents" to 999L,
              "exercises" to
                listOf(
                  "Kettlebell Swings • 4 x 40s work / 20s rest",
                  "Explosive Box Jump • 4 x 10 reps",
                  "Battle Rope Slams • 4 x 30s",
                  "Hollow Body Hold • 3 x 45s",
                ),
              "imageKey" to "conditioning",
              "published" to true,
              "createdBy" to adminUid,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          "pack_athletic_mobility" to
            mapOf(
              "title" to "Athletic Mobility Flow",
              "subtitle" to "Joint longevity, hip power & deep recovery protocol",
              "category" to "Mobility",
              "difficulty" to "Beginner",
              "durationWeeks" to 6L,
              "priceCents" to 799L,
              "exercises" to
                listOf(
                  "90/90 Hip Switch • 3 sets x 8 each side",
                  "Thoracic Open Book • 3 sets x 10",
                  "Cossack Squat • 3 sets x 8",
                  "Dead Hang Decompression • 3 x 45s",
                ),
              "imageKey" to "conditioning",
              "published" to true,
              "createdBy" to adminUid,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
        )
      val batch = db.batch()
      starterPacks.forEach { (id, payload) ->
        batch.set(db.collection("workout_packs").document(id), payload)
      }
      batch.commit().await()
    }
  }

  fun observeUserProfile(userId: String): Flow<UserProfile?> =
    db.collection("users")
      .document(userId)
      .snapshots()
      .map { snap ->
        if (snap.exists()) {
          snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else null
      }
      .catch { error ->
        logIfAuthenticatedStreamError(error, OperationType.GET, "users/$userId", userId)
        throw error
      }

  fun observeStoreSettings(): Flow<StoreSettings> =
    db.collection("app_config")
      .document("store_settings")
      .snapshots()
      .map { snap ->
        if (snap.exists()) {
          snap.toObject(StoreSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: StoreSettings()
        } else {
          StoreSettings()
        }
      }
      .catch { error ->
        val uid = auth.currentUser?.uid
        if (uid != null) {
          logIfAuthenticatedStreamError(error, OperationType.GET, "app_config/store_settings", uid)
        }
        throw error
      }

  fun observeWorkoutPacks(isAdmin: Boolean): Flow<List<WorkoutPack>> = flow {
    val uid = requireUserId()
    val query =
      if (isAdmin) db.collection("workout_packs")
      else db.collection("workout_packs").whereEqualTo("published", true)
    emitAll(
      query
        .snapshots()
        .map { snap ->
          snap
            .toObjects(WorkoutPack::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.priceCents }
        }
        .catch { error ->
          logIfAuthenticatedStreamError(error, OperationType.LIST, "workout_packs", uid)
          throw error
        }
    )
  }

  fun observePurchases(userId: String, isAdmin: Boolean): Flow<List<PurchaseRecord>> = flow {
    val uid = requireUserId()
    val query =
      if (isAdmin) db.collection("purchases")
      else db.collection("purchases").whereEqualTo("userId", userId)
    emitAll(
      query
        .snapshots()
        .map { snap ->
          snap
            .toObjects(
              PurchaseRecord::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .catch { error ->
          logIfAuthenticatedStreamError(error, OperationType.LIST, "purchases", uid)
          throw error
        }
    )
  }

  fun observeCoaches(): Flow<List<CoachListing>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("coaches")
        .snapshots()
        .map { snap ->
          snap
            .toObjects(CoachListing::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .filter { it.active }
        }
        .catch { error ->
          logIfAuthenticatedStreamError(error, OperationType.LIST, "coaches", uid)
          throw error
        }
    )
  }

  fun observeCoachingPlans(userId: String, role: UserRole): Flow<List<CoachingPlan>> = flow {
    val uid = requireUserId()
    val query =
      when (role) {
        UserRole.ADMIN -> db.collection("coaching_plans")
        UserRole.COACH -> db.collection("coaching_plans").whereEqualTo("coachId", userId)
        UserRole.CLIENT -> db.collection("coaching_plans").whereEqualTo("clientId", userId)
      }
    emitAll(
      query
        .snapshots()
        .map { snap ->
          snap
            .toObjects(CoachingPlan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .catch { error ->
          logIfAuthenticatedStreamError(error, OperationType.LIST, "coaching_plans", uid)
          throw error
        }
    )
  }

  fun observeAssignedClients(coachId: String): Flow<List<UserProfile>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("users")
        .whereEqualTo("assignedCoachId", coachId)
        .snapshots()
        .map { snap ->
          snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        .catch { error ->
          logIfAuthenticatedStreamError(error, OperationType.LIST, "users", uid)
          throw error
        }
    )
  }

  fun observeAllUsersForAdmin(): Flow<List<UserProfile>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("users")
        .snapshots()
        .map { snap ->
          snap
            .toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedBy { it.displayName.lowercase() }
        }
        .catch { error ->
          logIfAuthenticatedStreamError(error, OperationType.LIST, "users", uid)
          throw error
        }
    )
  }

  fun observeWorkoutLogs(userId: String): Flow<List<WorkoutLog>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("workout_logs")
        .snapshots()
        .map { snap ->
          snap
            .toObjects(WorkoutLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .catch { error ->
          logIfAuthenticatedStreamError(
            error,
            OperationType.LIST,
            "users/$userId/workout_logs",
            uid,
          )
          throw error
        }
    )
  }

  fun observeFitnessMilestones(userId: String): Flow<List<FitnessMilestone>> = flow {
    val uid = requireUserId()
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("fitness_milestones")
        .snapshots()
        .map { snap ->
          snap
            .toObjects(
              FitnessMilestone::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedWith(
              compareBy<FitnessMilestone> { it.recordedDateMillis }
                .thenBy { it.createdAt?.seconds ?: 0L }
            )
        }
        .catch { error ->
          logIfAuthenticatedStreamError(
            error,
            OperationType.LIST,
            "users/$userId/fitness_milestones",
            uid,
          )
          throw error
        }
    )
  }

  fun observeCoachingMessages(userId: String, isAdmin: Boolean): Flow<List<CoachingMessage>> = flow {
    val uid = requireUserId()
    val query =
      if (isAdmin) db.collection("coaching_messages")
      else db.collection("coaching_messages").whereArrayContains("participantUids", userId)
    emitAll(
      query
        .snapshots()
        .map { snap ->
          snap
            .toObjects(
              CoachingMessage::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
        }
        .catch { error ->
          logIfAuthenticatedStreamError(error, OperationType.LIST, "coaching_messages", uid)
          throw error
        }
    )
  }

  fun observeProgressReports(userId: String, role: UserRole): Flow<List<ProgressReport>> = flow {
    val uid = requireUserId()
    val query =
      when (role) {
        UserRole.ADMIN -> db.collection("progress_reports")
        UserRole.COACH -> db.collection("progress_reports").whereEqualTo("coachId", userId)
        UserRole.CLIENT -> db.collection("progress_reports").whereEqualTo("clientId", userId)
      }
    emitAll(
      query
        .snapshots()
        .map { snap ->
          snap
            .toObjects(ProgressReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
        .catch { error ->
          logIfAuthenticatedStreamError(error, OperationType.LIST, "progress_reports", uid)
          throw error
        }
    )
  }

  fun observeAssignedClientPerformanceSummaries(
    clients: List<UserProfile>
  ): Flow<Map<String, ClientPerformanceSummary>> {
    if (clients.isEmpty()) return flowOf(emptyMap())
    val perClientFlows =
      clients.map { client ->
        combine(
          observeWorkoutLogs(client.userId).catch { emit(emptyList()) },
          observeFitnessMilestones(client.userId).catch { emit(emptyList()) },
        ) { logs, milestones ->
          ClientPerformanceSummary(
            client = client,
            workoutLogs = logs,
            milestones = milestones,
          )
        }
      }
    return combine(perClientFlows) { summaries ->
      summaries.associateBy { it.client.userId }
    }
  }

  suspend fun purchaseWorkoutPack(
    pack: WorkoutPack,
    profile: UserProfile,
    paymentProvider: String = if (pack.priceCents <= 0L) "free" else "stripe",
    paymentIntentId: String = "",
  ): Result<Unit> {
    var path = "purchases"
    return try {
      val user = requireUser()
      val uid = user.uid
      require(pack.id.isNotBlank()) { "Workout pack ID cannot be blank" }
      val purchaseRef = db.collection("purchases").document()
      path = purchaseRef.path
      val cleanProvider =
        if (pack.priceCents <= 0L) "free"
        else paymentProvider.takeIf { it in setOf("stripe", "free", "admin_grant", "in_app") } ?: "stripe"
      val payload =
        mapOf(
          "userId" to uid,
          "userEmail" to (profile.email.ifBlank { user.email ?: "athlete@formevia.app" }).take(120),
          "userName" to (profile.displayName.ifBlank { "Athlete" }).take(60),
          "purchaseType" to "workout_pack",
          "itemId" to pack.id,
          "itemTitle" to pack.title.take(100),
          "amountCents" to pack.priceCents,
          "status" to "completed",
          "paymentProvider" to cleanProvider,
          "paymentIntentId" to paymentIntentId.take(128),
          "createdAt" to FieldValue.serverTimestamp(),
        )
      purchaseRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun purchaseCoachUpgrade(
    profile: UserProfile,
    specialty: String,
    bio: String,
    coachFeeCents: Long,
    paymentProvider: String = if (coachFeeCents <= 0L) "free" else "stripe",
    paymentIntentId: String = "",
  ): Result<Unit> {
    var path = "purchases"
    return try {
      val user = requireUser()
      val uid = user.uid
      val purchaseId = "${uid}_coach_upgrade"
      val purchaseRef = db.collection("purchases").document(purchaseId)
      val userRef = db.collection("users").document(uid)
      val coachRef = db.collection("coaches").document(uid)
      path = purchaseRef.path

      val cleanName = (profile.displayName.ifBlank { user.displayName ?: "Coach" }).take(60)
      val cleanEmail = (profile.email.ifBlank { user.email ?: "coach@formevia.app" }).take(120)
      val cleanFee = coachFeeCents.coerceIn(0L, 100000L)
      val cleanProvider =
        if (cleanFee <= 0L) "free"
        else paymentProvider.takeIf { it in setOf("stripe", "free", "admin_grant", "in_app") } ?: "stripe"

      val batch = db.batch()
      batch.set(
        purchaseRef,
        mapOf(
          "userId" to uid,
          "userEmail" to cleanEmail,
          "userName" to cleanName,
          "purchaseType" to "coach_upgrade",
          "itemId" to "coach_account_tier",
          "itemTitle" to "Formevia Coach Account",
          "amountCents" to cleanFee,
          "status" to "completed",
          "paymentProvider" to cleanProvider,
          "paymentIntentId" to paymentIntentId.take(128),
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.update(
        userRef,
        mapOf(
          "role" to UserRole.COACH.wireValue,
          "coachFeePaid" to true,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(
        coachRef,
        mapOf(
          "coachId" to uid,
          "displayName" to cleanName,
          "specialty" to specialty.trim().ifEmpty { "Strength & Conditioning" }.take(80),
          "bio" to bio.trim().ifEmpty { "Certified Formevia Personal Coach" }.take(300),
          "active" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun selectCoach(coach: CoachListing): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val path = "users/$uid"
    return try {
      db.collection("users")
        .document(uid)
        .update(
          mapOf(
            "assignedCoachId" to coach.coachId,
            "assignedCoachName" to coach.displayName.take(60),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateMyGoalAndName(displayName: String, fitnessGoal: String): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val path = "users/$uid"
    return try {
      val cleanName = displayName.trim().take(60)
      require(cleanName.isNotEmpty()) { "Display name cannot be empty" }
      db.collection("users")
        .document(uid)
        .update(
          mapOf(
            "displayName" to cleanName,
            "fitnessGoal" to fitnessGoal.trim().take(80),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateMyCoachListing(
    displayName: String,
    specialty: String,
    bio: String,
  ): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val coachRef = db.collection("coaches").document(uid)
    return try {
      val cleanName = displayName.trim().ifEmpty { "Coach" }.take(60)
      val cleanSpecialty = specialty.trim().ifEmpty { "Strength & Conditioning" }.take(80)
      val cleanBio = bio.trim().take(300)
      if (coachRef.get().await().exists()) {
        coachRef
          .update(
            mapOf(
              "displayName" to cleanName,
              "specialty" to cleanSpecialty,
              "bio" to cleanBio,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      } else {
        coachRef
          .set(
            mapOf(
              "coachId" to uid,
              "displayName" to cleanName,
              "specialty" to cleanSpecialty,
              "bio" to cleanBio,
              "active" to true,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, coachRef.path)
      Result.failure(e)
    }
  }

  suspend fun logWorkoutSession(
    workoutTitle: String,
    durationMinutes: Long,
    exercisesCompleted: Long,
    note: String,
  ): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val logRef = db.collection("users").document(uid).collection("workout_logs").document()
    return try {
      logRef
        .set(
          mapOf(
            "userId" to uid,
            "workoutTitle" to workoutTitle.trim().ifEmpty { "Training Session" }.take(100),
            "durationMinutes" to durationMinutes.coerceIn(1L, 360L),
            "exercisesCompleted" to exercisesCompleted.coerceIn(1L, 100L),
            "note" to note.trim().take(240),
            "createdAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, logRef.path)
      Result.failure(e)
    }
  }

  suspend fun logFitnessMilestone(
    metric: MilestoneMetric,
    metricLabel: String,
    value: Double,
    targetValue: Double,
    note: String,
    recordedDateMillis: Long,
  ): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val milestoneRef =
      db.collection("users").document(uid).collection("fitness_milestones").document()
    return try {
      val cleanLabel = metricLabel.trim().ifEmpty { metric.defaultTitle }.take(60)
      val cleanValue = value.coerceIn(0.0, 100000.0)
      val cleanTarget = targetValue.coerceIn(0.0, 100000.0)
      val cleanDate = recordedDateMillis.coerceAtLeast(0L)
      milestoneRef
        .set(
          mapOf(
            "userId" to uid,
            "metricKey" to metric.wireValue,
            "metricLabel" to cleanLabel,
            "unit" to metric.defaultUnit,
            "value" to cleanValue,
            "targetValue" to cleanTarget,
            "note" to note.trim().take(200),
            "recordedDateMillis" to cleanDate,
            "createdAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, milestoneRef.path)
      Result.failure(e)
    }
  }

  suspend fun deleteFitnessMilestone(milestoneId: String): Result<Unit> {
    val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
    val milestoneRef =
      db.collection("users").document(uid).collection("fitness_milestones").document(milestoneId)
    return try {
      milestoneRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, milestoneRef.path)
      Result.failure(e)
    }
  }

  suspend fun sendCoachingMessage(
    coachId: String,
    clientId: String,
    senderProfile: UserProfile,
    senderRole: UserRole,
    body: String,
  ): Result<Unit> {
    val msgRef = db.collection("coaching_messages").document()
    return try {
      val uid = requireUserId()
      val cleanBody = body.trim().take(600)
      require(cleanBody.isNotEmpty()) { "Message cannot be empty" }
      require(coachId.isNotBlank() && clientId.isNotBlank() && coachId != clientId) {
        "Valid coach and client participants are required"
      }
      val threadId = "${coachId}_${clientId}"
      val cleanSenderName = senderProfile.displayName.ifBlank { senderRole.label }.take(60)
      msgRef
        .set(
          mapOf(
            "threadId" to threadId,
            "coachId" to coachId,
            "clientId" to clientId,
            "senderId" to uid,
            "senderName" to cleanSenderName,
            "senderRole" to senderRole.wireValue,
            "participantUids" to listOf(coachId, clientId),
            "body" to cleanBody,
            "createdAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, msgRef.path)
      Result.failure(e)
    }
  }

  suspend fun createCoachingPlan(
    coachProfile: UserProfile,
    clientId: String,
    clientName: String,
    title: String,
    notes: String,
    exercises: List<String>,
    scheduleLabel: String,
  ): Result<Unit> {
    val docRef = db.collection("coaching_plans").document()
    return try {
      val uid = requireUserId()
      val cleanExercises = exercises.map { it.trim() }.filter { it.isNotEmpty() }.take(20)
      docRef
        .set(
          mapOf(
            "coachId" to uid,
            "coachName" to coachProfile.displayName.ifBlank { "Coach" }.take(60),
            "clientId" to clientId.take(128),
            "clientName" to clientName.ifBlank { "Client" }.take(60),
            "title" to title.trim().ifEmpty { "Training Plan" }.take(80),
            "notes" to notes.trim().take(300),
            "exercises" to cleanExercises,
            "scheduleLabel" to scheduleLabel.trim().ifEmpty { "3x / Week" }.take(60),
            "status" to "active",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun toggleCoachingPlanStatus(plan: CoachingPlan): Result<Unit> {
    val docRef = db.collection("coaching_plans").document(plan.id)
    return try {
      requireUserId()
      val nextStatus = if (plan.status == "active") "completed" else "active"
      docRef
        .update(
          mapOf(
            "status" to nextStatus,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun generateAndSendProgressReport(
    coachProfile: UserProfile,
    client: UserProfile,
    customTitle: String,
    coachRecommendation: String,
  ): Result<ProgressReport> {
    val docRef = db.collection("progress_reports").document()
    return try {
      val uid = requireUserId()
      val clientSnapRef = db.collection("users").document(client.userId)
      val logsSnap = clientSnapRef.collection("workout_logs").get().await()
      val milestonesSnap = clientSnapRef.collection("fitness_milestones").get().await()
      val plansSnap = db.collection("coaching_plans").whereEqualTo("coachId", uid).get().await()

      val logs =
        logsSnap.toObjects(
          WorkoutLog::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
      val milestones =
        milestonesSnap
          .toObjects(
            FitnessMilestone::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
          .sortedBy { it.recordedDateMillis }
      val clientPlans =
        plansSnap
          .toObjects(
            CoachingPlan::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
          .filter { it.clientId == client.userId }

      val workoutsLoggedCount = logs.size.toLong().coerceIn(0L, 100000L)
      val totalMinutesTrained = logs.sumOf { it.durationMinutes }.coerceIn(0L, 10000000L)
      val activePlansCount = clientPlans.count { it.status == "active" }.toLong().coerceIn(0L, 1000L)
      val completedPlansCount =
        clientPlans.count { it.status == "completed" }.toLong().coerceIn(0L, 1000L)

      val highlights =
        milestones
          .groupBy { it.metricKey }
          .values
          .mapNotNull { series ->
            val sorted = series.sortedBy { it.recordedDateMillis }
            val first = sorted.firstOrNull() ?: return@mapNotNull null
            val latest = sorted.lastOrNull() ?: return@mapNotNull null
            val delta = latest.value - first.value
            val sign = if (delta >= 0.0) "+" else "-"
            val latestStr = formatCompactMetric(latest.value)
            val targetStr = formatCompactMetric(latest.targetValue)
            val deltaStr = formatCompactMetric(abs(delta))
            val unit = latest.unit.ifBlank { latest.metricEnum.defaultUnit }
            if (sorted.size > 1) {
              "${latest.metricLabel}: $latestStr $unit ($sign$deltaStr $unit vs start • Target $targetStr $unit)"
            } else {
              "${latest.metricLabel}: $latestStr $unit (Target $targetStr $unit)"
            }
          }
          .take(12)

      val cleanClientName = client.displayName.ifBlank { "Athlete" }.take(60)
      val cleanCoachName = coachProfile.displayName.ifBlank { "Coach" }.take(60)
      val cleanTitle = customTitle.trim().ifEmpty { "Progress Check-In" }.take(80)
      val cleanRecommendation = coachRecommendation.trim().take(400)
      val goalLabel = client.fitnessGoal.ifBlank { "General Fitness" }

      val autoSummary =
        buildString {
          append("$cleanClientName has logged $workoutsLoggedCount workout")
          if (workoutsLoggedCount != 1L) append("s")
          append(" ($totalMinutesTrained min total) toward their \"$goalLabel\" goal. ")
          append(
            "Coaching plans: $activePlansCount active, $completedPlansCount completed. "
          )
          if (highlights.isNotEmpty()) {
            append("${highlights.size} tracked milestone metric(s) included below.")
          } else {
            append("Encourage logging Fitness Milestones to chart longitudinal trends.")
          }
        }.take(600)

      val payload =
        mapOf(
          "coachId" to uid,
          "coachName" to cleanCoachName,
          "clientId" to client.userId.take(128),
          "clientName" to cleanClientName,
          "title" to cleanTitle,
          "summaryText" to autoSummary,
          "coachRecommendation" to cleanRecommendation,
          "workoutsLoggedCount" to workoutsLoggedCount,
          "totalMinutesTrained" to totalMinutesTrained,
          "activePlansCount" to activePlansCount,
          "completedPlansCount" to completedPlansCount,
          "milestoneHighlights" to highlights,
          "acknowledgedByClient" to false,
          "createdAt" to FieldValue.serverTimestamp(),
        )

      docRef.set(payload).await()
      val savedSnap = docRef.get().await()
      val savedReport =
        savedSnap.toObject(
          ProgressReport::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
          ?: ProgressReport(
            id = docRef.id,
            coachId = uid,
            coachName = cleanCoachName,
            clientId = client.userId,
            clientName = cleanClientName,
            title = cleanTitle,
            summaryText = autoSummary,
            coachRecommendation = cleanRecommendation,
            workoutsLoggedCount = workoutsLoggedCount,
            totalMinutesTrained = totalMinutesTrained,
            activePlansCount = activePlansCount,
            completedPlansCount = completedPlansCount,
            milestoneHighlights = highlights,
            acknowledgedByClient = false,
          )
      Result.success(savedReport)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun acknowledgeProgressReport(reportId: String): Result<Unit> {
    val docRef = db.collection("progress_reports").document(reportId)
    return try {
      requireUserId()
      docRef.update(mapOf("acknowledgedByClient" to true)).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }

  private fun formatCompactMetric(value: Double): String {
    val rounded = value.toLong()
    return if (abs(value - rounded) < 0.05) {
      rounded.toString()
    } else {
      String.format(Locale.US, "%.1f", value)
    }
  }

  // --- ADMIN OPERATIONS (Full Owner Control) ---

  suspend fun adminUpdateStoreSettings(
    appTagline: String,
    announcement: String,
    downloadPriceCents: Long,
    coachUpgradePriceCents: Long,
  ): Result<Unit> {
    val docRef = db.collection("app_config").document("store_settings")
    return try {
      val uid = requireUserId()
      docRef
        .set(
          mapOf(
            "appTagline" to appTagline.trim().ifEmpty { "Formevia • Train With Purpose" }.take(100),
            "announcement" to announcement.trim().take(200),
            "downloadPriceCents" to downloadPriceCents.coerceIn(0L, 100000L),
            "coachUpgradePriceCents" to coachUpgradePriceCents.coerceIn(0L, 100000L),
            "updatedBy" to uid,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun adminSaveWorkoutPack(
    existingPack: WorkoutPack?,
    title: String,
    subtitle: String,
    category: String,
    difficulty: String,
    durationWeeks: Long,
    priceCents: Long,
    exercises: List<String>,
    imageKey: String,
    published: Boolean,
  ): Result<Unit> {
    val docRef =
      if (existingPack != null && existingPack.id.isNotBlank()) {
        db.collection("workout_packs").document(existingPack.id)
      } else {
        db.collection("workout_packs").document()
      }
    return try {
      val uid = requireUserId()
      val cleanExercises = exercises.map { it.trim() }.filter { it.isNotEmpty() }.take(20)
      if (existingPack == null || existingPack.id.isBlank()) {
        docRef
          .set(
            mapOf(
              "title" to title.trim().ifEmpty { "Workout Pack" }.take(80),
              "subtitle" to subtitle.trim().ifEmpty { "Structured training pack" }.take(140),
              "category" to category.trim().ifEmpty { "Strength" }.take(40),
              "difficulty" to difficulty.trim().ifEmpty { "Intermediate" }.take(30),
              "durationWeeks" to durationWeeks.coerceIn(1L, 52L),
              "priceCents" to priceCents.coerceIn(0L, 100000L),
              "exercises" to cleanExercises,
              "imageKey" to imageKey.ifBlank { "strength" }.take(40),
              "published" to published,
              "createdBy" to uid,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      } else {
        docRef
          .update(
            mapOf(
              "title" to title.trim().ifEmpty { "Workout Pack" }.take(80),
              "subtitle" to subtitle.trim().ifEmpty { "Structured training pack" }.take(140),
              "category" to category.trim().ifEmpty { "Strength" }.take(40),
              "difficulty" to difficulty.trim().ifEmpty { "Intermediate" }.take(30),
              "durationWeeks" to durationWeeks.coerceIn(1L, 52L),
              "priceCents" to priceCents.coerceIn(0L, 100000L),
              "exercises" to cleanExercises,
              "imageKey" to imageKey.ifBlank { "strength" }.take(40),
              "published" to published,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun adminDeleteWorkoutPack(packId: String): Result<Unit> {
    val docRef = db.collection("workout_packs").document(packId)
    return try {
      requireUserId()
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun adminUpdateUserRole(targetUser: UserProfile, newRole: UserRole): Result<Unit> {
    val userRef = db.collection("users").document(targetUser.userId)
    return try {
      requireUserId()
      if (
        targetUser.email.equals(FormeviaConstants.OWNER_ADMIN_EMAIL, ignoreCase = true) &&
          newRole != UserRole.ADMIN
      ) {
        return Result.failure(
          IllegalStateException("Owner Admin role cannot be removed from ${targetUser.email}")
        )
      }
      val coachDoc = db.collection("coaches").document(targetUser.userId)
      val adminDoc = db.collection("admins").document(targetUser.userId)
      val coachExists = coachDoc.get().await().exists()
      val adminExists = adminDoc.get().await().exists()

      val batch = db.batch()
      batch.update(
        userRef,
        mapOf(
          "role" to newRole.wireValue,
          "coachFeePaid" to (newRole == UserRole.COACH || targetUser.coachFeePaid),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      if (newRole == UserRole.COACH) {
        if (coachExists) {
          batch.update(
            coachDoc,
            mapOf(
              "displayName" to targetUser.displayName.ifBlank { "Coach" }.take(60),
              "active" to true,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        } else {
          batch.set(
            coachDoc,
            mapOf(
              "coachId" to targetUser.userId,
              "displayName" to targetUser.displayName.ifBlank { "Coach" }.take(60),
              "specialty" to "Formevia Certified Coach",
              "bio" to "Admin-approved personal training coach",
              "active" to true,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        if (adminExists) {
          batch.delete(adminDoc)
        }
      } else {
        if (newRole == UserRole.ADMIN) {
          batch.set(
            adminDoc,
            mapOf(
              "uid" to targetUser.userId,
              "email" to targetUser.email.take(120),
              "grantedAt" to FieldValue.serverTimestamp(),
            ),
          )
        } else if (adminExists) {
          batch.delete(adminDoc)
        }
        if (coachExists) {
          batch.update(
            coachDoc,
            mapOf("active" to false, "updatedAt" to FieldValue.serverTimestamp()),
          )
        }
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, userRef.path)
      Result.failure(e)
    }
  }

  suspend fun adminAssignCoachToClient(client: UserProfile, coach: CoachListing?): Result<Unit> {
    val userRef = db.collection("users").document(client.userId)
    return try {
      requireUserId()
      userRef
        .update(
          mapOf(
            "assignedCoachId" to (coach?.coachId ?: ""),
            "assignedCoachName" to (coach?.displayName?.take(60) ?: ""),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, userRef.path)
      Result.failure(e)
    }
  }

  suspend fun adminGrantWorkoutPackSubscription(
    targetUser: UserProfile,
    pack: WorkoutPack,
    amountCents: Long,
  ): Result<Unit> {
    var path = "purchases"
    return try {
      requireUserId()
      require(targetUser.userId.isNotBlank()) { "Target user ID is required" }
      require(pack.id.isNotBlank()) { "Workout pack ID is required" }

      val existingSnap =
        db.collection("purchases")
          .whereEqualTo("userId", targetUser.userId)
          .whereEqualTo("purchaseType", "workout_pack")
          .whereEqualTo("itemId", pack.id)
          .get()
          .await()

      val alreadyActive = existingSnap.documents.any { it.getString("status") == "completed" }
      if (alreadyActive) {
        return Result.success(Unit)
      }

      val cleanAmount = amountCents.coerceIn(0L, 100000L)
      val existingRevoked = existingSnap.documents.firstOrNull()
      if (existingRevoked != null) {
        path = existingRevoked.reference.path
        existingRevoked.reference
          .update(
            mapOf(
              "status" to "completed",
              "amountCents" to cleanAmount,
            )
          )
          .await()
      } else {
        val docRef = db.collection("purchases").document()
        path = docRef.path
        docRef
          .set(
            mapOf(
              "userId" to targetUser.userId.take(128),
              "userEmail" to (targetUser.email.ifBlank { "athlete@formevia.app" }).take(120),
              "userName" to (targetUser.displayName.ifBlank { "Athlete" }).take(60),
              "purchaseType" to "workout_pack",
              "itemId" to pack.id,
              "itemTitle" to pack.title.ifBlank { "Workout Pack" }.take(100),
              "amountCents" to cleanAmount,
              "status" to "completed",
              "paymentProvider" to "admin_grant",
              "paymentIntentId" to "",
              "createdAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun adminSetSubscriptionStatus(
    purchase: PurchaseRecord,
    active: Boolean,
  ): Result<Unit> {
    val docRef = db.collection("purchases").document(purchase.id)
    return try {
      requireUserId()
      require(purchase.id.isNotBlank()) { "Subscription record ID is required" }
      docRef
        .update(mapOf("status" to if (active) "completed" else "refunded"))
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docRef.path)
      Result.failure(e)
    }
  }

  suspend fun adminDeleteSubscriptionRecord(purchase: PurchaseRecord): Result<Unit> {
    val docRef = db.collection("purchases").document(purchase.id)
    return try {
      requireUserId()
      require(purchase.id.isNotBlank()) { "Subscription record ID is required" }
      docRef.delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docRef.path)
      Result.failure(e)
    }
  }

  private fun logIfAuthenticatedStreamError(
    error: Throwable,
    op: OperationType,
    path: String,
    expectedUid: String,
  ) {
    val firestoreError =
      generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
    val exceptionToLog = firestoreError ?: (error as? Exception)
    if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
      handleFirestoreError(exceptionToLog, op, path)
    }
  }
}

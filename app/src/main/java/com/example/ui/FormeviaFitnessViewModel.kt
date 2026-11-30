package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiChatUiState
import com.example.ai.AiWorkoutPlanUiState
import com.example.ai.FormeviaAiService
import com.example.data.local.SignInRoleIntent
import com.example.data.local.ThemePreference
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.ClientPerformanceSummary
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
import com.example.data.repository.FormeviaFirebaseRepository
import com.example.payments.StripeCheckoutSession
import com.example.payments.StripeConfigStatus
import com.example.payments.StripePaymentGateway
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

data class ActiveWorkoutSession(
  val title: String = "",
  val exercises: List<String> = emptyList(),
  val currentIndex: Int = 0,
  val elapsedSeconds: Int = 0,
  val isRunning: Boolean = false,
)

sealed interface ClientNotificationEvent {
  data class NewWorkoutPlan(val plan: CoachingPlan) : ClientNotificationEvent
  data class NewCoachMessage(val message: CoachingMessage) : ClientNotificationEvent
  data class NewProgressReport(val report: ProgressReport) : ClientNotificationEvent
}

data class FormeviaFitnessData(
  val profile: UserProfile = UserProfile(),
  val storeSettings: StoreSettings = StoreSettings(),
  val workoutPacks: List<WorkoutPack> = emptyList(),
  val purchases: List<PurchaseRecord> = emptyList(),
  val unlockedPackIds: Set<String> = emptySet(),
  val coaches: List<CoachListing> = emptyList(),
  val coachingPlans: List<CoachingPlan> = emptyList(),
  val assignedClients: List<UserProfile> = emptyList(),
  val allUsers: List<UserProfile> = emptyList(),
  val workoutLogs: List<WorkoutLog> = emptyList(),
  val fitnessMilestones: List<FitnessMilestone> = emptyList(),
  val coachingMessages: List<CoachingMessage> = emptyList(),
  val progressReports: List<ProgressReport> = emptyList(),
  val clientPerformanceSummaries: Map<String, ClientPerformanceSummary> = emptyMap(),
  val effectiveRole: UserRole = UserRole.CLIENT,
)

@OptIn(ExperimentalCoroutinesApi::class)
class FormeviaFitnessViewModel(
  private val repository: FormeviaFirebaseRepository,
  private val prefsRepo: UserPreferencesRepository,
  private val currentUserId: String,
  private val stripeGateway: StripePaymentGateway = StripePaymentGateway(),
  private val aiService: FormeviaAiService = FormeviaAiService(),
) : ViewModel() {

  val stripeConfigStatus: StripeConfigStatus
    get() = stripeGateway.getConfigStatus()

  private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
  val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

  private val _notificationEvents = MutableSharedFlow<ClientNotificationEvent>(extraBufferCapacity = 16)
  val notificationEvents: SharedFlow<ClientNotificationEvent> = _notificationEvents.asSharedFlow()

  private val _activeSession = MutableStateFlow<ActiveWorkoutSession?>(null)
  val activeSession: StateFlow<ActiveWorkoutSession?> = _activeSession.asStateFlow()

  private val _aiChatState = MutableStateFlow<AiChatUiState>(AiChatUiState.Idle)
  val aiChatState: StateFlow<AiChatUiState> = _aiChatState.asStateFlow()

  private val _aiWorkoutPlanState =
    MutableStateFlow<AiWorkoutPlanUiState>(AiWorkoutPlanUiState.Idle)
  val aiWorkoutPlanState: StateFlow<AiWorkoutPlanUiState> = _aiWorkoutPlanState.asStateFlow()

  private var aiChatJob: Job? = null
  private var aiWorkoutJob: Job? = null
  private var sessionTimerJob: Job? = null

  private var plansBaselineReady = false
  private var messagesBaselineReady = false
  private var reportsBaselineReady = false
  private val knownPlanIds = mutableSetOf<String>()
  private val knownMessageIds = mutableSetOf<String>()
  private val knownReportIds = mutableSetOf<String>()

  val themePreference: StateFlow<ThemePreference> =
    prefsRepo.preferences
      .map { it.themePreference }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ThemePreference.SYSTEM,
      )

  val notificationsEnabled: StateFlow<Boolean> =
    prefsRepo.preferences
      .map { it.notificationsEnabled }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = true,
      )

  val signInRoleIntent: StateFlow<SignInRoleIntent> =
    prefsRepo.preferences
      .map { it.signInRoleIntent }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = SignInRoleIntent.CLIENT,
      )

  private val bootstrapTrigger = MutableStateFlow(0)

  init {
    viewModelScope.launch {
      val result = repository.ensureUserAndBootstrapIfOwner()
      if (result.isFailure) {
        _snackbarMessage.tryEmit(
          result.exceptionOrNull()?.localizedMessage ?: "Failed to initialize profile"
        )
      }
      bootstrapTrigger.value += 1
    }
  }

  private fun <T> Flow<T>.toUiStateFlow(tag: String, fallbackMsg: String): Flow<UiState<T>> =
    this.map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(tag, fallbackMsg, rootError)
        emit(UiState.Error(rootError.localizedMessage ?: fallbackMsg))
      }

  val uiState: StateFlow<UiState<FormeviaFitnessData>> =
    bootstrapTrigger
      .flatMapLatest {
        repository.observeUserProfile(currentUserId).flatMapLatest { profileOrNull ->
          val currentAuthUser = Firebase.auth.currentUser
          val isOwnerEmail =
            repository.isBootstrappedOwner(
              currentAuthUser?.email,
              currentAuthUser?.isEmailVerified == true,
            )
          val resolvedProfile =
            profileOrNull
              ?: UserProfile(
                id = currentUserId,
                userId = currentUserId,
                displayName = currentAuthUser?.displayName ?: "Athlete",
                email = currentAuthUser?.email ?: "",
                role =
                  if (isOwnerEmail) UserRole.ADMIN.wireValue else UserRole.CLIENT.wireValue,
              )
          val effectiveRole =
            if (isOwnerEmail) UserRole.ADMIN else resolvedProfile.roleEnum
          val isAdmin = effectiveRole == UserRole.ADMIN
          val isCoach = effectiveRole == UserRole.COACH

          val plansStream =
            repository.observeCoachingPlans(userId = currentUserId, role = effectiveRole).onEach { plans ->
              if (effectiveRole == UserRole.CLIENT) {
                if (!plansBaselineReady) {
                  knownPlanIds.addAll(plans.map { it.id })
                  plansBaselineReady = true
                } else {
                  plans
                    .filter { it.id.isNotBlank() && it.id !in knownPlanIds }
                    .forEach { plan ->
                      knownPlanIds.add(plan.id)
                      if (plan.clientId == currentUserId && plan.coachId != currentUserId) {
                        _notificationEvents.tryEmit(ClientNotificationEvent.NewWorkoutPlan(plan))
                      }
                    }
                }
              }
            }

          val messagesStream =
            repository.observeCoachingMessages(currentUserId, isAdmin = isAdmin).onEach { messages ->
              if (effectiveRole == UserRole.CLIENT) {
                if (!messagesBaselineReady) {
                  knownMessageIds.addAll(messages.map { it.id })
                  messagesBaselineReady = true
                } else {
                  messages
                    .filter { it.id.isNotBlank() && it.id !in knownMessageIds }
                    .forEach { msg ->
                      knownMessageIds.add(msg.id)
                      if (msg.senderId != currentUserId) {
                        _notificationEvents.tryEmit(ClientNotificationEvent.NewCoachMessage(msg))
                      }
                    }
                }
              }
            }

          val reportsStream =
            repository.observeProgressReports(userId = currentUserId, role = effectiveRole).onEach { reports ->
              if (effectiveRole == UserRole.CLIENT) {
                if (!reportsBaselineReady) {
                  knownReportIds.addAll(reports.map { it.id })
                  reportsBaselineReady = true
                } else {
                  reports
                    .filter { it.id.isNotBlank() && it.id !in knownReportIds }
                    .forEach { report ->
                      knownReportIds.add(report.id)
                      if (report.clientId == currentUserId && report.coachId != currentUserId) {
                        _notificationEvents.tryEmit(ClientNotificationEvent.NewProgressReport(report))
                      }
                    }
                }
              }
            }

          val coreFlow =
            combine(
              repository.observeStoreSettings(),
              repository.observeWorkoutPacks(isAdmin = isAdmin),
              repository.observePurchases(userId = currentUserId, isAdmin = isAdmin),
              repository.observeCoaches(),
              plansStream,
            ) { settings, packs, purchases, coaches, plans ->
              CoreBundle(settings, packs, purchases, coaches, plans)
            }

          val activityFlow =
            combine(
              repository.observeWorkoutLogs(currentUserId),
              repository.observeFitnessMilestones(currentUserId),
              messagesStream,
              reportsStream,
            ) { logs, milestones, messages, reports ->
              ActivityBundle(logs, milestones, messages, reports)
            }

          val roleSpecificUsersFlow:
            Flow<Triple<List<UserProfile>, List<UserProfile>, Map<String, ClientPerformanceSummary>>> =
            when {
              isAdmin ->
                repository.observeAllUsersForAdmin().map { all ->
                  Triple(emptyList(), all, emptyMap())
                }
              isCoach ->
                repository.observeAssignedClients(currentUserId).flatMapLatest { clients ->
                  repository.observeAssignedClientPerformanceSummaries(clients).map { summaries ->
                    Triple(clients, emptyList(), summaries)
                  }
                }
              else -> flowOf(Triple(emptyList(), emptyList(), emptyMap()))
            }

          combine(
            coreFlow,
            roleSpecificUsersFlow,
            activityFlow,
          ) { core, (assignedClients, allUsers, clientSummaries), activity ->
            val unlocked =
              core.purchases
                .filter {
                  it.userId == currentUserId &&
                    it.purchaseType == "workout_pack" &&
                    it.status == "completed"
                }
                .map { it.itemId }
                .toSet()

            FormeviaFitnessData(
              profile = resolvedProfile,
              storeSettings = core.settings,
              workoutPacks = core.packs,
              purchases = core.purchases,
              unlockedPackIds = unlocked,
              coaches = core.coaches,
              coachingPlans = core.plans,
              assignedClients = assignedClients,
              allUsers = allUsers,
              workoutLogs = activity.logs,
              fitnessMilestones = activity.milestones,
              coachingMessages = activity.messages,
              progressReports = activity.reports,
              clientPerformanceSummaries = clientSummaries,
              effectiveRole = effectiveRole,
            )
          }
        }
      }
      .toUiStateFlow(TAG, "Failed to load Formevia workspace")
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
      )

  fun retryLoad() {
    viewModelScope.launch {
      repository.ensureUserAndBootstrapIfOwner()
      bootstrapTrigger.value += 1
    }
  }

  suspend fun prepareStripeWorkoutPackPayment(
    context: Context,
    pack: WorkoutPack,
  ): Result<StripeCheckoutSession> {
    val currentData = (uiState.value as? UiState.Success)?.data
      ?: return Result.failure(IllegalStateException("Workspace is still loading"))
    return stripeGateway.createPaymentIntent(
      context = context,
      purchaseType = "workout_pack",
      itemId = pack.id,
      itemTitle = pack.title,
      amountCents = pack.priceCents,
      userEmail = currentData.profile.email,
      displayName = currentData.profile.displayName,
    )
  }

  suspend fun prepareStripeCoachUpgradePayment(
    context: Context,
    feeCents: Long,
  ): Result<StripeCheckoutSession> {
    val currentData = (uiState.value as? UiState.Success)?.data
      ?: return Result.failure(IllegalStateException("Workspace is still loading"))
    return stripeGateway.createPaymentIntent(
      context = context,
      purchaseType = "coach_upgrade",
      itemId = "coach_account_tier",
      itemTitle = "Formevia Coach Account",
      amountCents = feeCents,
      userEmail = currentData.profile.email,
      displayName = currentData.profile.displayName,
    )
  }

  fun purchaseWorkoutPack(
    pack: WorkoutPack,
    paymentProvider: String = if (pack.priceCents <= 0L) "free" else "stripe",
    paymentIntentId: String = "",
  ) {
    val currentData = (uiState.value as? UiState.Success)?.data ?: return
    viewModelScope.launch {
      val result =
        repository.purchaseWorkoutPack(
          pack = pack,
          profile = currentData.profile,
          paymentProvider = paymentProvider,
          paymentIntentId = paymentIntentId,
        )
      if (result.isSuccess) {
        _snackbarMessage.tryEmit("Unlocked ${pack.title}!")
      } else {
        _snackbarMessage.tryEmit(
          result.exceptionOrNull()?.localizedMessage ?: "Purchase failed"
        )
      }
    }
  }

  fun upgradeToCoachAccount(
    specialty: String,
    bio: String,
    paymentProvider: String = "stripe",
    paymentIntentId: String = "",
  ) {
    val currentData = (uiState.value as? UiState.Success)?.data ?: return
    viewModelScope.launch {
      val feeCents = currentData.storeSettings.coachUpgradePriceCents
      val result =
        repository.purchaseCoachUpgrade(
          profile = currentData.profile,
          specialty = specialty,
          bio = bio,
          coachFeeCents = feeCents,
          paymentProvider = if (feeCents <= 0L) "free" else paymentProvider,
          paymentIntentId = paymentIntentId,
        )
      if (result.isSuccess) {
        _snackbarMessage.tryEmit("Coach Account unlocked! Welcome to Coach Studio.")
      } else {
        _snackbarMessage.tryEmit(
          result.exceptionOrNull()?.localizedMessage ?: "Upgrade failed"
        )
      }
    }
  }

  fun selectCoach(coach: CoachListing) {
    viewModelScope.launch {
      val res = repository.selectCoach(coach)
      if (res.isSuccess) {
        _snackbarMessage.tryEmit("Assigned Coach: ${coach.displayName}")
      } else {
        _snackbarMessage.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Could not assign coach")
      }
    }
  }

  fun updateMyProfile(displayName: String, fitnessGoal: String) {
    viewModelScope.launch {
      val res = repository.updateMyGoalAndName(displayName, fitnessGoal)
      if (res.isSuccess) {
        _snackbarMessage.tryEmit("Profile updated")
      } else {
        _snackbarMessage.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Update failed")
      }
    }
  }

  fun updateMyCoachListing(specialty: String, bio: String) {
    val currentData = (uiState.value as? UiState.Success)?.data ?: return
    viewModelScope.launch {
      val res =
        repository.updateMyCoachListing(
          displayName = currentData.profile.displayName,
          specialty = specialty,
          bio = bio,
        )
      if (res.isSuccess) {
        _snackbarMessage.tryEmit("Coach profile updated")
      } else {
        _snackbarMessage.tryEmit(
          res.exceptionOrNull()?.localizedMessage ?: "Coach profile update failed"
        )
      }
    }
  }

  fun createCoachingPlan(
    client: UserProfile,
    title: String,
    notes: String,
    exercisesRaw: String,
    scheduleLabel: String,
  ) {
    val currentData = (uiState.value as? UiState.Success)?.data ?: return
    val exercises =
      exercisesRaw.lines().map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty {
        listOf("Warm-Up Mobility • 5 min", "Primary Strength Set • 4x8")
      }
    viewModelScope.launch {
      val res =
        repository.createCoachingPlan(
          coachProfile = currentData.profile,
          clientId = client.userId,
          clientName = client.displayName,
          title = title,
          notes = notes,
          exercises = exercises,
          scheduleLabel = scheduleLabel,
        )
      if (res.isSuccess) {
        _snackbarMessage.tryEmit("Assigned plan to ${client.displayName}")
      } else {
        _snackbarMessage.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to create plan")
      }
    }
  }

  fun toggleCoachingPlanStatus(plan: CoachingPlan) {
    viewModelScope.launch {
      val res = repository.toggleCoachingPlanStatus(plan)
      if (res.isFailure) {
        _snackbarMessage.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Could not update plan")
      }
    }
  }

  fun sendDirectMessage(coachId: String, clientId: String, body: String) {
    val currentData = (uiState.value as? UiState.Success)?.data ?: return
    viewModelScope.launch {
      val res =
        repository.sendCoachingMessage(
          coachId = coachId,
          clientId = clientId,
          senderProfile = currentData.profile,
          senderRole = currentData.effectiveRole,
          body = body,
        )
      if (res.isFailure) {
        _snackbarMessage.tryEmit(
          res.exceptionOrNull()?.localizedMessage ?: "Could not send message"
        )
      }
    }
  }

  fun generateAndSendProgressReport(
    client: UserProfile,
    title: String,
    recommendation: String,
    onSuccess: (ProgressReport) -> Unit = {},
  ) {
    val currentData = (uiState.value as? UiState.Success)?.data ?: return
    viewModelScope.launch {
      val res =
        repository.generateAndSendProgressReport(
          coachProfile = currentData.profile,
          client = client,
          customTitle = title,
          coachRecommendation = recommendation,
        )
      val report = res.getOrNull()
      if (report != null) {
        _snackbarMessage.tryEmit("Sent progress report to ${client.displayName}")
        onSuccess(report)
      } else {
        _snackbarMessage.tryEmit(
          res.exceptionOrNull()?.localizedMessage ?: "Failed to generate progress report"
        )
      }
    }
  }

  fun acknowledgeProgressReport(reportId: String) {
    viewModelScope.launch {
      val res = repository.acknowledgeProgressReport(reportId)
      if (res.isFailure) {
        _snackbarMessage.tryEmit(
          res.exceptionOrNull()?.localizedMessage ?: "Could not mark report reviewed"
        )
      }
    }
  }

  // --- Admin Controls ---

  fun adminUpdateStoreSettings(
    appTagline: String,
    announcement: String,
    downloadPriceCents: Long,
    coachUpgradePriceCents: Long,
  ) {
    viewModelScope.launch {
      val res =
        repository.adminUpdateStoreSettings(
          appTagline = appTagline,
          announcement = announcement,
          downloadPriceCents = downloadPriceCents,
          coachUpgradePriceCents = coachUpgradePriceCents,
        )
      if (res.isSuccess) {
        _snackbarMessage.tryEmit("Live store settings & pricing updated")
      } else {
        _snackbarMessage.tryEmit(
          res.exceptionOrNull()?.localizedMessage ?: "Failed to save store settings"
        )
      }
    }
  }

  fun adminSaveWorkoutPack(
    existingPack: WorkoutPack?,
    title: String,
    subtitle: String,
    category: String,
    difficulty: String,
    durationWeeks: Long,
    priceCents: Long,
    exercisesRaw: String,
    imageKey: String,
    published: Boolean,
  ) {
    val exercises =
      exercisesRaw.lines().map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty {
        listOf("Dynamic Warmup • 5 min", "Main Conditioning • 3 rounds")
      }
    viewModelScope.launch {
      val res =
        repository.adminSaveWorkoutPack(
          existingPack = existingPack,
          title = title,
          subtitle = subtitle,
          category = category,
          difficulty = difficulty,
          durationWeeks = durationWeeks,
          priceCents = priceCents,
          exercises = exercises,
          imageKey = imageKey,
          published = published,
        )
      if (res.isSuccess) {
        _snackbarMessage.tryEmit("Saved workout pack: $title")
      } else {
        _snackbarMessage.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Failed to save pack")
      }
    }
  }

  fun adminDeleteWorkoutPack(pack: WorkoutPack) {
    viewModelScope.launch {
      val res = repository.adminDeleteWorkoutPack(pack.id)
      if (res.isSuccess) {
        _snackbarMessage.tryEmit("Deleted ${pack.title}")
      } else {
        _snackbarMessage.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Delete failed")
      }
    }
  }

  fun adminToggleWorkoutPackPublished(pack: WorkoutPack) {
    val nextPublished = !pack.published
    viewModelScope.launch {
      val res =
        repository.adminSaveWorkoutPack(
          existingPack = pack,
          title = pack.title,
          subtitle = pack.subtitle,
          category = pack.category,
          difficulty = pack.difficulty,
          durationWeeks = pack.durationWeeks,
          priceCents = pack.priceCents,
          exercises = pack.exercises,
          imageKey = pack.imageKey,
          published = nextPublished,
        )
      if (res.isSuccess) {
        _snackbarMessage.tryEmit(
          if (nextPublished) "Published ${pack.title} to Store"
          else "Moved ${pack.title} to Drafts"
        )
      } else {
        _snackbarMessage.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Update failed")
      }
    }
  }

  fun adminChangeUserRole(user: UserProfile, newRole: UserRole) {
    viewModelScope.launch {
      val res = repository.adminUpdateUserRole(user, newRole)
      if (res.isSuccess) {
        _snackbarMessage.tryEmit("${user.displayName} is now ${newRole.label}")
      } else {
        _snackbarMessage.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Role update failed")
      }
    }
  }

  fun adminAssignCoach(client: UserProfile, coach: CoachListing?) {
    viewModelScope.launch {
      val res = repository.adminAssignCoachToClient(client, coach)
      if (res.isSuccess) {
        val msg =
          if (coach != null) "Assigned ${coach.displayName} to ${client.displayName}"
          else "Unassigned coach from ${client.displayName}"
        _snackbarMessage.tryEmit(msg)
      } else {
        _snackbarMessage.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Assignment failed")
      }
    }
  }

  fun adminGrantWorkoutPackSubscription(
    user: UserProfile,
    pack: WorkoutPack,
    complimentary: Boolean,
  ) {
    viewModelScope.launch {
      val amount = if (complimentary) 0L else pack.priceCents
      val res = repository.adminGrantWorkoutPackSubscription(user, pack, amount)
      if (res.isSuccess) {
        _snackbarMessage.tryEmit("Activated ${pack.title} for ${user.displayName}")
      } else {
        _snackbarMessage.tryEmit(
          res.exceptionOrNull()?.localizedMessage ?: "Failed to activate subscription"
        )
      }
    }
  }

  fun adminToggleSubscriptionStatus(purchase: PurchaseRecord) {
    val nextActive = purchase.status != "completed"
    viewModelScope.launch {
      val res = repository.adminSetSubscriptionStatus(purchase, active = nextActive)
      if (res.isSuccess) {
        _snackbarMessage.tryEmit(
          if (nextActive) "Reactivated ${purchase.itemTitle} for ${purchase.userName}"
          else "Revoked ${purchase.itemTitle} for ${purchase.userName}"
        )
      } else {
        _snackbarMessage.tryEmit(
          res.exceptionOrNull()?.localizedMessage ?: "Could not update subscription"
        )
      }
    }
  }

  fun adminDeleteSubscriptionRecord(purchase: PurchaseRecord) {
    viewModelScope.launch {
      val res = repository.adminDeleteSubscriptionRecord(purchase)
      if (res.isSuccess) {
        _snackbarMessage.tryEmit("Removed ${purchase.itemTitle} subscription record")
      } else {
        _snackbarMessage.tryEmit(
          res.exceptionOrNull()?.localizedMessage ?: "Could not remove record"
        )
      }
    }
  }

  // --- Live Workout Session Player ---

  fun startWorkoutSession(title: String, exercises: List<String>) {
    val list = exercises.ifEmpty { listOf("Full Body Warm-Up", "Primary Circuit", "Cool Down") }
    sessionTimerJob?.cancel()
    _activeSession.value =
      ActiveWorkoutSession(
        title = title,
        exercises = list,
        currentIndex = 0,
        elapsedSeconds = 0,
        isRunning = true,
      )
    startTicker()
  }

  fun toggleSessionPause() {
    val cur = _activeSession.value ?: return
    if (cur.isRunning) {
      sessionTimerJob?.cancel()
      _activeSession.value = cur.copy(isRunning = false)
    } else {
      _activeSession.value = cur.copy(isRunning = true)
      startTicker()
    }
  }

  fun nextExercise() {
    val cur = _activeSession.value ?: return
    if (cur.currentIndex + 1 < cur.exercises.size) {
      _activeSession.value = cur.copy(currentIndex = cur.currentIndex + 1)
    }
  }

  fun finishAndLogWorkout(note: String) {
    val cur = _activeSession.value ?: return
    sessionTimerJob?.cancel()
    _activeSession.value = null
    val minutes = (cur.elapsedSeconds / 60).coerceAtLeast(1).toLong()
    viewModelScope.launch {
      val res =
        repository.logWorkoutSession(
          workoutTitle = cur.title,
          durationMinutes = minutes,
          exercisesCompleted = cur.exercises.size.toLong(),
          note = note,
        )
      if (res.isSuccess) {
        _snackbarMessage.tryEmit("Logged ${cur.title}!")
      } else {
        _snackbarMessage.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Could not log session")
      }
    }
  }

  fun logCustomWorkout(
    workoutTitle: String,
    durationMinutes: Long,
    exercisesCompleted: Long,
    note: String,
  ) {
    viewModelScope.launch {
      val res =
        repository.logWorkoutSession(
          workoutTitle = workoutTitle,
          durationMinutes = durationMinutes,
          exercisesCompleted = exercisesCompleted,
          note = note,
        )
      if (res.isSuccess) {
        _snackbarMessage.tryEmit("Logged $workoutTitle ($durationMinutes min)!")
      } else {
        _snackbarMessage.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Could not log session")
      }
    }
  }

  fun logFitnessMilestone(
    metric: MilestoneMetric,
    metricLabel: String,
    value: Double,
    targetValue: Double,
    note: String,
    recordedDateMillis: Long,
  ) {
    viewModelScope.launch {
      val res =
        repository.logFitnessMilestone(
          metric = metric,
          metricLabel = metricLabel,
          value = value,
          targetValue = targetValue,
          note = note,
          recordedDateMillis = recordedDateMillis,
        )
      if (res.isSuccess) {
        _snackbarMessage.tryEmit("Saved ${metric.label} milestone")
      } else {
        _snackbarMessage.tryEmit(
          res.exceptionOrNull()?.localizedMessage ?: "Could not save milestone"
        )
      }
    }
  }

  fun deleteFitnessMilestone(milestoneId: String) {
    viewModelScope.launch {
      val res = repository.deleteFitnessMilestone(milestoneId)
      if (res.isSuccess) {
        _snackbarMessage.tryEmit("Removed milestone entry")
      } else {
        _snackbarMessage.tryEmit(
          res.exceptionOrNull()?.localizedMessage ?: "Could not remove milestone"
        )
      }
    }
  }

  fun dismissWorkoutSession() {
    sessionTimerJob?.cancel()
    _activeSession.value = null
  }

  private fun startTicker() {
    sessionTimerJob?.cancel()
    sessionTimerJob =
      viewModelScope.launch {
        while (_activeSession.value?.isRunning == true) {
          delay(1000L)
          val cur = _activeSession.value ?: break
          if (cur.isRunning) {
            _activeSession.value = cur.copy(elapsedSeconds = cur.elapsedSeconds + 1)
          }
        }
      }
  }

  fun setThemePreference(theme: ThemePreference) {
    viewModelScope.launch { prefsRepo.setThemePreference(theme) }
  }

  fun setNotificationsEnabled(enabled: Boolean) {
    viewModelScope.launch { prefsRepo.setNotificationsEnabled(enabled) }
  }

  fun showMessage(message: String) {
    _snackbarMessage.tryEmit(message)
  }

  fun clearSignInRoleIntent() {
    viewModelScope.launch { prefsRepo.setSignInRoleIntent(SignInRoleIntent.CLIENT) }
  }

  fun isOwnerAdminEmail(email: String?): Boolean =
    email.equals(FormeviaConstants.OWNER_ADMIN_EMAIL, ignoreCase = true)

  fun askGeminiCoach(prompt: String) {
    val trimmed = prompt.trim()
    if (trimmed.isEmpty()) return
    val currentData = (uiState.value as? UiState.Success)?.data
    val contextSummary = currentData?.let { aiService.buildUserContextSummary(it) }.orEmpty()
    aiChatJob?.cancel()
    aiChatJob =
      viewModelScope.launch {
        aiService.streamCoachingAnswer(trimmed, contextSummary).collect { nextState ->
          _aiChatState.value = nextState
        }
      }
  }

  fun generateAiWorkoutPlan(
    goal: String,
    focus: String,
    durationMinutes: Int,
    equipment: String,
  ) {
    val currentData = (uiState.value as? UiState.Success)?.data
    val contextSummary = currentData?.let { aiService.buildUserContextSummary(it) }.orEmpty()
    aiWorkoutJob?.cancel()
    aiWorkoutJob =
      viewModelScope.launch {
        _aiWorkoutPlanState.value = AiWorkoutPlanUiState.Loading
        val result =
          aiService.generateStructuredWorkoutPlan(
            goal = goal,
            focus = focus,
            durationMinutes = durationMinutes,
            equipment = equipment,
            contextSummary = contextSummary,
          )
        _aiWorkoutPlanState.value =
          result.fold(
            onSuccess = { AiWorkoutPlanUiState.Success(it) },
            onFailure = { err ->
              AiWorkoutPlanUiState.Error(
                err.localizedMessage ?: "Could not generate workout plan."
              )
            },
          )
      }
  }

  override fun onCleared() {
    aiChatJob?.cancel()
    aiWorkoutJob?.cancel()
    sessionTimerJob?.cancel()
    super.onCleared()
  }

  private data class CoreBundle(
    val settings: StoreSettings,
    val packs: List<WorkoutPack>,
    val purchases: List<PurchaseRecord>,
    val coaches: List<CoachListing>,
    val plans: List<CoachingPlan>,
  )

  private data class ActivityBundle(
    val logs: List<WorkoutLog>,
    val milestones: List<FitnessMilestone>,
    val messages: List<CoachingMessage>,
    val reports: List<ProgressReport>,
  )

  private companion object {
    const val TAG = "FormeviaFitnessVM"
  }
}

class FormeviaFitnessViewModelFactory(
  private val repository: FormeviaFirebaseRepository,
  private val prefsRepo: UserPreferencesRepository,
  private val currentUserId: String,
) : ViewModelProvider.Factory {
  @Suppress("UNCHECKED_CAST")
  override fun <T : ViewModel> create(modelClass: Class<T>): T {
    if (modelClass.isAssignableFrom(FormeviaFitnessViewModel::class.java)) {
      return FormeviaFitnessViewModel(repository, prefsRepo, currentUserId) as T
    }
    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
  }
}

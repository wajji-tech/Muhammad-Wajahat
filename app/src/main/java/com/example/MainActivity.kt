package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.data.local.SignInRoleIntent
import com.example.data.local.ThemePreference
import com.example.data.local.UserPreferencesRepository
import com.example.data.model.UserRole
import com.example.data.repository.FormeviaFirebaseRepository
import com.example.notifications.FormeviaNotificationManager
import com.example.ui.ClientNotificationEvent
import com.example.ui.FormeviaFitnessData
import com.example.ui.FormeviaFitnessViewModel
import com.example.ui.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutWithCleanup
import com.example.ui.components.CoachingInboxSheet
import com.example.ui.components.DirectChatSheet
import com.example.ui.components.DirectChatTarget
import com.example.ui.components.FormeviaAiAssistantSheet
import com.example.ui.components.FormeviaFitnessTopBar
import com.example.ui.components.StripeCheckoutHost
import com.example.ui.components.StripeCheckoutRequest
import com.example.ui.components.WorkoutPlayerSheet
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.CoachingScreen
import com.example.ui.screens.ExplorePacksScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.FormeviaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

object FormeviaRoutes {
  const val HOME = "home"
  const val WORKOUTS = "workouts"
  const val COACHING = "coaching"
  const val ADMIN = "admin"
  const val ACCOUNT = "account"
}

private data class NavTabItem(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { firebaseAuth -> trySend(firebaseAuth.currentUser) }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
  private var pendingNavRoute by mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    FormeviaNotificationManager.ensureChannels(this)
    pendingNavRoute = intent?.getStringExtra(FormeviaNotificationManager.EXTRA_NAV_ROUTE)
    enableEdgeToEdge()
    setContent {
      FormeviaRoot(
        pendingNavRoute = pendingNavRoute,
        onConsumedPendingRoute = { pendingNavRoute = null },
      )
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    val route = intent.getStringExtra(FormeviaNotificationManager.EXTRA_NAV_ROUTE)
    if (!route.isNullOrBlank()) {
      pendingNavRoute = route
    }
  }
}

@Composable
fun FormeviaRoot(
  auth: FirebaseAuth = Firebase.auth,
  pendingNavRoute: String? = null,
  onConsumedPendingRoute: () -> Unit = {},
) {
  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val user = currentUser

  if (user == null) {
    val context = LocalContext.current
    val prefsRepo = remember(context) { UserPreferencesRepository(context.applicationContext) }
    val scope = rememberCoroutineScope()
    FormeviaTheme {
      AuthScreen(
        onSelectRoleIntent = { intent -> scope.launch { prefsRepo.setSignInRoleIntent(intent) } },
        onAuthSuccess = {},
      )
    }
  } else {
    key(user.uid) {
      AuthenticatedFormeviaApp(
        currentUserId = user.uid,
        pendingNavRoute = pendingNavRoute,
        onConsumedPendingRoute = onConsumedPendingRoute,
      )
    }
  }
}

@Composable
private fun AuthenticatedFormeviaApp(
  currentUserId: String,
  pendingNavRoute: String?,
  onConsumedPendingRoute: () -> Unit,
) {
  val viewModel: FormeviaFitnessViewModel =
    viewModel(
      key = currentUserId,
      factory =
        viewModelFactory {
          initializer {
            val app =
              checkNotNull(this[APPLICATION_KEY]) {
                "APPLICATION_KEY missing from CreationExtras"
              }
            val databaseId = app.getString(R.string.firestore_database_id)
            val db = FirebaseFirestore.getInstance(databaseId)
            val repository = FormeviaFirebaseRepository(db)
            val prefsRepo = UserPreferencesRepository(app.applicationContext)
            FormeviaFitnessViewModel(repository, prefsRepo, currentUserId)
          }
        },
    )

  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val themePreference by viewModel.themePreference.collectAsStateWithLifecycle()
  val notificationsEnabled by viewModel.notificationsEnabled.collectAsStateWithLifecycle()
  val signInRoleIntent by viewModel.signInRoleIntent.collectAsStateWithLifecycle()
  val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()

  val isDarkTheme =
    when (themePreference) {
      ThemePreference.SYSTEM -> isSystemInDarkTheme()
      ThemePreference.LIGHT -> false
      ThemePreference.DARK -> true
    }

  val context = LocalContext.current
  val latestNotificationsEnabled by rememberUpdatedState(notificationsEnabled)
  LaunchedEffect(viewModel, context) {
    viewModel.notificationEvents.collect { event ->
      if (!latestNotificationsEnabled) return@collect
      when (event) {
        is ClientNotificationEvent.NewWorkoutPlan ->
          FormeviaNotificationManager.showNewPlanNotification(context, event.plan)
        is ClientNotificationEvent.NewCoachMessage ->
          FormeviaNotificationManager.showCoachMessageNotification(context, event.message)
        is ClientNotificationEvent.NewProgressReport ->
          FormeviaNotificationManager.showProgressReportNotification(context, event.report)
      }
    }
  }

  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val prefsRepoForCleanup = remember(context) { UserPreferencesRepository(context.applicationContext) }
  val handleSignOut: () -> Unit = {
    signOutWithCleanup(
      credentialManager = credentialManager,
      scope = scope,
      onBeforeSignOut = { prefsRepoForCleanup.setSignInRoleIntent(SignInRoleIntent.CLIENT) },
    )
  }

  FormeviaTheme(darkTheme = isDarkTheme) {
    when (val state = uiState) {
      is UiState.Loading -> {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(12.dp))
            Text("Loading Formevia workspace…", style = MaterialTheme.typography.bodyMedium)
          }
        }
      }

      is UiState.Error -> {
        Box(
          modifier = Modifier.fillMaxSize().padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(text = "Unable to sync workspace", style = MaterialTheme.typography.headlineMedium)
            Text(
              text = state.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = { viewModel.retryLoad() }) { Text("Retry") }
            OutlinedButton(
              onClick = handleSignOut
            ) {
              Text("Sign Out")
            }
          }
        }
      }

      is UiState.Success<FormeviaFitnessData> -> {
        FormeviaMainScaffold(
          data = state.data,
          themePreference = themePreference,
          notificationsEnabled = notificationsEnabled,
          signInRoleIntent = signInRoleIntent,
          pendingNavRoute = pendingNavRoute,
          onConsumedPendingRoute = onConsumedPendingRoute,
          viewModel = viewModel,
          onSignOut = handleSignOut,
        )

        activeSession?.let { session ->
          WorkoutPlayerSheet(
            session = session,
            onTogglePause = viewModel::toggleSessionPause,
            onNextExercise = viewModel::nextExercise,
            onFinishAndLog = viewModel::finishAndLogWorkout,
            onDismiss = viewModel::dismissWorkoutSession,
          )
        }
      }
    }
  }
}

@Composable
private fun FormeviaMainScaffold(
  data: FormeviaFitnessData,
  themePreference: ThemePreference,
  notificationsEnabled: Boolean,
  signInRoleIntent: SignInRoleIntent,
  pendingNavRoute: String?,
  onConsumedPendingRoute: () -> Unit,
  viewModel: FormeviaFitnessViewModel,
  onSignOut: () -> Unit,
) {
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route
  val snackbarHostState = remember { SnackbarHostState() }
  var showInboxSheet by remember { mutableStateOf(false) }
  var showAiAssistantSheet by remember { mutableStateOf(false) }
  var quickChatTarget by remember { mutableStateOf<DirectChatTarget?>(null) }
  var activeStripeCheckout by remember { mutableStateOf<StripeCheckoutRequest?>(null) }
  val aiChatState by viewModel.aiChatState.collectAsStateWithLifecycle()
  val aiWorkoutPlanState by viewModel.aiWorkoutPlanState.collectAsStateWithLifecycle()

  LaunchedEffect(Unit) {
    viewModel.snackbarMessage.collect { msg ->
      snackbarHostState.currentSnackbarData?.dismiss()
      snackbarHostState.showSnackbar(msg)
    }
  }

  val navItems =
    remember(data.effectiveRole) {
      buildList {
        add(
          NavTabItem(
            route = FormeviaRoutes.HOME,
            labelRes = R.string.nav_home,
            selectedIcon = Icons.Filled.Home,
            unselectedIcon = Icons.Outlined.Home,
          )
        )
        add(
          NavTabItem(
            route = FormeviaRoutes.WORKOUTS,
            labelRes = R.string.nav_workouts,
            selectedIcon = Icons.Filled.FitnessCenter,
            unselectedIcon = Icons.Outlined.FitnessCenter,
          )
        )
        add(
          NavTabItem(
            route = FormeviaRoutes.COACHING,
            labelRes = R.string.nav_coaching,
            selectedIcon = Icons.Filled.Groups,
            unselectedIcon = Icons.Outlined.Groups,
          )
        )
        if (data.effectiveRole == UserRole.ADMIN) {
          add(
            NavTabItem(
              route = FormeviaRoutes.ADMIN,
              labelRes = R.string.nav_admin,
              selectedIcon = Icons.Filled.AdminPanelSettings,
              unselectedIcon = Icons.Outlined.AdminPanelSettings,
            )
          )
        }
        add(
          NavTabItem(
            route = FormeviaRoutes.ACCOUNT,
            labelRes = R.string.nav_account,
            selectedIcon = Icons.Filled.AccountCircle,
            unselectedIcon = Icons.Outlined.AccountCircle,
          )
        )
      }
    }

  fun navigateTab(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  LaunchedEffect(signInRoleIntent, data.effectiveRole) {
    if (signInRoleIntent == SignInRoleIntent.COACH) {
      if (currentRoute != FormeviaRoutes.COACHING) {
        navigateTab(FormeviaRoutes.COACHING)
      }
      if (data.effectiveRole == UserRole.COACH) {
        viewModel.clearSignInRoleIntent()
      }
    }
  }

  LaunchedEffect(pendingNavRoute) {
    val target = pendingNavRoute ?: return@LaunchedEffect
    if (target in setOf(FormeviaRoutes.HOME, FormeviaRoutes.COACHING, FormeviaRoutes.WORKOUTS, FormeviaRoutes.ACCOUNT)) {
      navigateTab(target)
    }
    onConsumedPendingRoute()
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 600.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      topBar = {
        FormeviaFitnessTopBar(
          role = data.effectiveRole,
          onOpenAccount = { navigateTab(FormeviaRoutes.ACCOUNT) },
          messageCount = data.coachingMessages.size,
          onOpenMessages = {
            if (data.effectiveRole == UserRole.CLIENT && data.profile.assignedCoachId.isNotBlank()) {
              val coachListing =
                data.coaches.firstOrNull { it.coachId == data.profile.assignedCoachId }
              quickChatTarget =
                DirectChatTarget(
                  coachId = data.profile.assignedCoachId,
                  clientId = data.profile.userId,
                  partnerName = data.profile.assignedCoachName.ifBlank { "Coach" },
                  partnerSubtitle = coachListing?.specialty ?: "Personal Coach",
                  partnerRoleLabel = "Coach",
                )
            } else {
              showInboxSheet = true
            }
          },
          onOpenAiAssistant = { showAiAssistantSheet = true },
        )
      },
      bottomBar = {
        if (!useNavRail) {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
            tonalElevation = 0.dp,
            windowInsets = WindowInsets.navigationBars,
          ) {
            navItems.forEach { item ->
              val selected = currentRoute == item.route
              val label = stringResource(item.labelRes)
              NavigationBarItem(
                selected = selected,
                onClick = { navigateTab(item.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = label,
                  )
                },
                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                  ),
                modifier = Modifier.testTag("nav_${item.route}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useNavRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
          ) {
            navItems.forEach { item ->
              val selected = currentRoute == item.route
              val label = stringResource(item.labelRes)
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTab(item.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
                modifier = Modifier.testTag("rail_${item.route}"),
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
          NavHost(
            navController = navController,
            startDestination = FormeviaRoutes.HOME,
          ) {
            composable(FormeviaRoutes.HOME) {
              HomeScreen(
                data = data,
                notificationsEnabled = notificationsEnabled,
                onNavigateToWorkouts = { navigateTab(FormeviaRoutes.WORKOUTS) },
                onNavigateToCoaching = { navigateTab(FormeviaRoutes.COACHING) },
                onNavigateToAdmin = { navigateTab(FormeviaRoutes.ADMIN) },
                onStartWorkout = viewModel::startWorkoutSession,
                onLogQuickWorkout = viewModel::logCustomWorkout,
                onLogMilestone = viewModel::logFitnessMilestone,
                onDeleteMilestone = viewModel::deleteFitnessMilestone,
                onSendDirectMessage = viewModel::sendDirectMessage,
                onAcknowledgeReport = viewModel::acknowledgeProgressReport,
                onShowMessage = viewModel::showMessage,
                onOpenAiAssistant = { showAiAssistantSheet = true },
              )
            }

            composable(FormeviaRoutes.WORKOUTS) {
              ExplorePacksScreen(
                data = data,
                onPurchasePack = { pack ->
                  if (pack.priceCents <= 0L) {
                    viewModel.purchaseWorkoutPack(pack, paymentProvider = "free")
                  } else {
                    activeStripeCheckout = StripeCheckoutRequest.WorkoutPackPurchase(pack)
                  }
                },
                onStartWorkout = viewModel::startWorkoutSession,
                onSaveWorkoutPack = viewModel::adminSaveWorkoutPack,
                onTogglePackPublished = viewModel::adminToggleWorkoutPackPublished,
              )
            }

            composable(FormeviaRoutes.COACHING) {
              CoachingScreen(
                data = data,
                onUpgradeToCoach = { specialty, bio ->
                  val fee = data.storeSettings.coachUpgradePriceCents
                  if (fee <= 0L) {
                    viewModel.upgradeToCoachAccount(specialty, bio, paymentProvider = "free")
                  } else {
                    activeStripeCheckout =
                      StripeCheckoutRequest.CoachUpgrade(
                        feeCents = fee,
                        specialty = specialty,
                        bio = bio,
                      )
                  }
                },
                onSelectCoach = viewModel::selectCoach,
                onCreatePlan = viewModel::createCoachingPlan,
                onSendDirectMessage = viewModel::sendDirectMessage,
                onGenerateProgressReport = viewModel::generateAndSendProgressReport,
                onStartWorkout = viewModel::startWorkoutSession,
                onTogglePlanStatus = viewModel::toggleCoachingPlanStatus,
                onShowMessage = viewModel::showMessage,
                showCoachActivationNotice =
                  signInRoleIntent == SignInRoleIntent.COACH &&
                    data.effectiveRole == UserRole.CLIENT,
                onDismissCoachNotice = viewModel::clearSignInRoleIntent,
              )
            }

            composable(FormeviaRoutes.ADMIN) {
              AdminScreen(
                data = data,
                onSaveStoreSettings = viewModel::adminUpdateStoreSettings,
                onSaveWorkoutPack = viewModel::adminSaveWorkoutPack,
                onDeleteWorkoutPack = viewModel::adminDeleteWorkoutPack,
                onChangeUserRole = viewModel::adminChangeUserRole,
                onAssignCoach = viewModel::adminAssignCoach,
                onGrantSubscription = viewModel::adminGrantWorkoutPackSubscription,
                onToggleSubscriptionStatus = viewModel::adminToggleSubscriptionStatus,
                onDeleteSubscriptionRecord = viewModel::adminDeleteSubscriptionRecord,
              )
            }

            composable(FormeviaRoutes.ACCOUNT) {
              ProfileScreen(
                data = data,
                themePreference = themePreference,
                notificationsEnabled = notificationsEnabled,
                onSaveProfile = viewModel::updateMyProfile,
                onSaveCoachListing = viewModel::updateMyCoachListing,
                onSelectTheme = viewModel::setThemePreference,
                onToggleNotifications = viewModel::setNotificationsEnabled,
                onNavigateToCoaching = { navigateTab(FormeviaRoutes.COACHING) },
                onNavigateToWorkouts = { navigateTab(FormeviaRoutes.WORKOUTS) },
                onNavigateToAdmin = { navigateTab(FormeviaRoutes.ADMIN) },
                onSignOut = onSignOut,
              )
            }
          }
        }
      }
    }
  }

  if (showInboxSheet) {
    CoachingInboxSheet(
      data = data,
      onSelectTarget = { target -> quickChatTarget = target },
      onSelectCoachClick = { navigateTab(FormeviaRoutes.COACHING) },
      onDismiss = { showInboxSheet = false },
    )
  }

  quickChatTarget?.let { target ->
    DirectChatSheet(
      target = target,
      currentUserId = data.profile.userId,
      messages = data.coachingMessages,
      onSendMessage = { body ->
        viewModel.sendDirectMessage(target.coachId, target.clientId, body)
      },
      onDismiss = { quickChatTarget = null },
      isCoachView = data.effectiveRole == UserRole.COACH,
    )
  }

  StripeCheckoutHost(
    request = activeStripeCheckout,
    customerEmail = data.profile.email,
    stripeConfigStatus = viewModel.stripeConfigStatus,
    onPrepareCheckout = { ctx, req ->
      when (req) {
        is StripeCheckoutRequest.CoachUpgrade ->
          viewModel.prepareStripeCoachUpgradePayment(ctx, req.feeCents)
        is StripeCheckoutRequest.WorkoutPackPurchase ->
          viewModel.prepareStripeWorkoutPackPayment(ctx, req.pack)
      }
    },
    onPaymentCompleted = { req, paymentIntentId ->
      when (req) {
        is StripeCheckoutRequest.CoachUpgrade ->
          viewModel.upgradeToCoachAccount(
            specialty = req.specialty,
            bio = req.bio,
            paymentProvider = "stripe",
            paymentIntentId = paymentIntentId,
          )
        is StripeCheckoutRequest.WorkoutPackPurchase ->
          viewModel.purchaseWorkoutPack(
            pack = req.pack,
            paymentProvider = "stripe",
            paymentIntentId = paymentIntentId,
          )
      }
    },
    onDismiss = { activeStripeCheckout = null },
  )

  if (showAiAssistantSheet) {
    FormeviaAiAssistantSheet(
      userRole = data.effectiveRole,
      fitnessGoal = data.profile.fitnessGoal,
      chatState = aiChatState,
      workoutPlanState = aiWorkoutPlanState,
      onAskQuestion = viewModel::askGeminiCoach,
      onGenerateWorkoutPlan = viewModel::generateAiWorkoutPlan,
      onStartGeneratedWorkout = { title, exercises ->
        showAiAssistantSheet = false
        viewModel.startWorkoutSession(title, exercises)
      },
      onDismiss = { showAiAssistantSheet = false },
    )
  }
}

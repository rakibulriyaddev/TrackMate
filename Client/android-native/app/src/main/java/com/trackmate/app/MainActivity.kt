package com.trackmate.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.trackmate.app.domain.model.Conversation
import com.trackmate.app.service.TrackMateFcmService
import com.trackmate.app.ui.addconversation.AddConversationScreen
import com.trackmate.app.ui.auth.LoginScreen
import com.trackmate.app.ui.conversation.ConversationScreen
import com.trackmate.app.ui.groupmanage.GroupManageScreen
import com.trackmate.app.ui.home.HomeScreen
import com.trackmate.app.ui.profile.ProfileScreen
import com.trackmate.app.ui.GlobalErrorSnackbarHost
import com.trackmate.app.ui.location.LocationResolutionPrompt
import com.trackmate.app.ui.splash.SplashRoute
import com.trackmate.app.ui.splash.SplashScreen
import com.trackmate.app.ui.splash.SplashViewModel
import com.trackmate.app.ui.theme.TrackMateTheme
import com.trackmate.app.ui.thread.ThreadScreen
import com.trackmate.app.ui.update.UpdateOverlay
import dagger.hilt.android.AndroidEntryPoint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize

private object Routes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val HOME = "home"
    const val PROFILE = "profile"
    const val ADD_CONVERSATION = "addConversation"
    const val CONVERSATION = "conversation/{conversationId}?title={title}&isGroup={isGroup}&groupId={groupId}"
    const val GROUP_MANAGE = "group/{groupId}/manage?groupName={groupName}"
    const val THREAD = "thread/{conversationId}/{rootId}?title={title}&isGroup={isGroup}&groupId={groupId}"

    fun threadPath(conversationId: String, rootId: String, title: String, isGroup: Boolean, groupId: String): String =
        "thread/$conversationId/$rootId?title=${Uri.encode(title)}&isGroup=$isGroup&groupId=${Uri.encode(groupId)}"

    /**
     * Mirrors the Dart client's `context.push(conversationPath, extra: conversation)` — since
     * Navigation Compose has no `extra` object payload, the fields the stub Conversation screen
     * needs (title, isGroup, groupId) travel as query params instead of a second lookup.
     */
    fun conversationPath(conversation: Conversation): String {
        val title = Uri.encode(conversation.title)
        val groupId = Uri.encode(conversation.groupId.orEmpty())
        return "conversation/${conversation.conversationId}?title=$title&isGroup=${conversation.isGroup}&groupId=$groupId"
    }

    fun groupManagePath(groupId: String, groupName: String): String =
        "group/$groupId/manage?groupName=${Uri.encode(groupName)}"
}

// Flutter gets a real screen transition for free from `ThemeData.pageTransitionsTheme`'s Android
// default (`FadeForwardsPageTransitionsBuilder`, a ~450ms fade+scale with an "emphasized" ease) —
// Navigation Compose has no such default, so every `composable()` cuts instantly unless a
// transition is set explicitly. Applied once at the NavHost level below so every route gets it.
private val NavEmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val NavTransitionMs = 450

private fun navEnterTransition() =
    fadeIn(tween(NavTransitionMs, easing = NavEmphasizedEasing)) +
        scaleIn(tween(NavTransitionMs, easing = NavEmphasizedEasing), initialScale = 0.92f)

private fun navExitTransition() =
    fadeOut(tween(NavTransitionMs, easing = NavEmphasizedEasing))

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /** Bumped on every "open home + clear tray" intent (cold-start extra or [onNewIntent] while
     * already running) so the composition re-runs its `LaunchedEffect` even if the activity was
     * already sitting on Home when a second notification was tapped. */
    private var openHomeSignal = mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Draw behind the system bars (forced on API 35 anyway); bar icon contrast follows the
        // system light/dark setting, which is also what TrackMateTheme follows. Screens pad for
        // the insets themselves via TmTopBar / navigationBarsPadding.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        consumeOpenHomeExtra(intent)
        setContent {
            TrackMateTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    // UpdateOverlay is a Box sibling of the NavHost (not a NavHost destination) so
                    // it renders on top regardless of the current route and survives Splash ->
                    // Login/Home navigation — mirrors the Dart client's MaterialApp.router
                    // `builder`-level UpdateOverlay (see ui/update/UpdateOverlay.kt).
                    Box(modifier = Modifier.fillMaxSize()) {
                        TrackMateNavHost(openHomeSignal = openHomeSignal.value)
                        UpdateOverlay()
                        GlobalErrorSnackbarHost()
                        LocationResolutionPrompt()
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeOpenHomeExtra(intent)
    }

    /**
     * Two distinct tap sources land here, both meaning "open Home and clear the tray":
     * 1. Foreground-shown notifications ([com.trackmate.app.service.TrackMateFcmService]'s own
     *    `PendingIntent`) set [TrackMateFcmService.EXTRA_OPEN_HOME_AND_CLEAR] explicitly.
     * 2. Backgrounded/killed-app notifications are auto-displayed by the FCM SDK itself (the
     *    backend sends a hybrid `notification`+`data` payload, so `onMessageReceived` never runs
     *    while backgrounded — same OS-level constraint the Dart client is under) using the
     *    manifest's default tap intent, which launches this Activity with the FCM `data` payload
     *    keys attached as plain extras instead — `conversationId` being one of them. Mirrors the
     *    Dart client's `onMessageOpenedApp`/`getInitialMessage` handling, which reacts to that same
     *    tap-on-an-OS-displayed-notification case.
     */
    private fun consumeOpenHomeExtra(intent: Intent?) {
        val explicitFlag = intent?.getBooleanExtra(TrackMateFcmService.EXTRA_OPEN_HOME_AND_CLEAR, false) == true
        val fromFcmDataTap = !intent?.getStringExtra("conversationId").isNullOrEmpty()
        if (explicitFlag || fromFcmDataTap) {
            openHomeSignal.value += 1
        }
    }
}

@Composable
private fun TrackMateNavHost(openHomeSignal: Int) {
    val navController = rememberNavController()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* denied is a silent no-op — matches the Dart client's "best effort" stance */ }

    // Requested once per process on first composition (mirrors the Dart client's
    // `FirebaseMessaging.instance.requestPermission()` call from `PushNotificationService
    // .initialize()`, run once the app has a mounted router/navigator).
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Tapping any TrackMate notification clears every pending one from the system tray and lands
    // on Home — mirrors the Dart client's `_openHomeAndClearAll` (see
    // push_notification_service.dart), including landing on Home rather than the specific
    // conversation.
    val context = LocalContext.current
    LaunchedEffect(openHomeSignal) {
        if (openHomeSignal > 0) {
            NotificationManagerCompat.from(context).cancelAll()
            navController.navigate(Routes.HOME) {
                popUpTo(Routes.SPLASH) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH,
        enterTransition = { navEnterTransition() },
        exitTransition = { navExitTransition() },
        popEnterTransition = { navEnterTransition() },
        popExitTransition = { navExitTransition() },
    ) {
        composable(Routes.SPLASH) {
            SplashScreenRoute(navController)
        }
        composable(Routes.LOGIN) {
            LoginScreen(
                onSignedIn = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.HOME) {
            HomeScreen(
                onLoggedOut = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.HOME) { inclusive = true }
                    }
                },
                onOpenConversation = { conversation ->
                    navController.navigate(Routes.conversationPath(conversation))
                },
                onAddConversation = {
                    navController.navigate(Routes.ADD_CONVERSATION)
                },
                onOpenProfile = {
                    navController.navigate(Routes.PROFILE)
                },
            )
        }
        composable(Routes.PROFILE) {
            ProfileScreen(
                onBack = { navController.popBackStack() },
                onLoggedOut = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.ADD_CONVERSATION) {
            AddConversationScreen(
                onBack = { navController.popBackStack() },
                onDmStarted = { conversation ->
                    // Mirrors the Dart client's `context.pushReplacement` — the Add Conversation
                    // screen is removed from the back stack so back-from-conversation lands on Home.
                    navController.navigate(Routes.conversationPath(conversation)) {
                        popUpTo(Routes.ADD_CONVERSATION) { inclusive = true }
                    }
                },
            )
        }
        composable(
            route = Routes.CONVERSATION,
            arguments = listOf(
                navArgument("conversationId") { type = NavType.StringType },
                navArgument("title") {
                    type = NavType.StringType
                    defaultValue = "Conversation"
                },
                navArgument("isGroup") {
                    type = NavType.BoolType
                    defaultValue = false
                },
                navArgument("groupId") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { backStackEntry ->
            val args = backStackEntry.arguments
            val conversationId = args?.getString("conversationId").orEmpty()
            val title = args?.getString("title").orEmpty()
            val isGroup = args?.getBoolean("isGroup") ?: false
            val groupId = args?.getString("groupId").orEmpty()
            ConversationScreen(
                isGroup = isGroup,
                onBack = { navController.popBackStack() },
                onLoggedOut = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onManageGroup = {
                    // Uses `groupId` (falling back to the conversation id if absent), not the
                    // Dart source's literal `widget.conversationId` — the Dart call site at
                    // conversation_screen.dart:589 passes the conversation id into a route that
                    // expects a *group* id; those two happen to line up for group conversations
                    // today, but wiring the actual `groupId` field here is the correct contract
                    // rather than replicating what looks like an incidental coupling.
                    navController.navigate(
                        Routes.groupManagePath(groupId.ifEmpty { conversationId }, title),
                    )
                },
                onOpenThread = { root ->
                    navController.navigate(Routes.threadPath(conversationId, root.id, title, isGroup, groupId))
                },
            )
        }
        composable(
            route = Routes.THREAD,
            arguments = listOf(
                navArgument("conversationId") { type = NavType.StringType },
                navArgument("rootId") { type = NavType.StringType },
                navArgument("title") {
                    type = NavType.StringType
                    defaultValue = ""
                },
                navArgument("isGroup") {
                    type = NavType.BoolType
                    defaultValue = false
                },
                navArgument("groupId") {
                    type = NavType.StringType
                    defaultValue = ""
                },
            ),
        ) { backStackEntry ->
            val args = backStackEntry.arguments
            ThreadScreen(
                conversationTitle = args?.getString("title").orEmpty(),
                isGroup = args?.getBoolean("isGroup") ?: false,
                onBack = { navController.popBackStack() },
                onLoggedOut = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(0) { inclusive = true }
                    }
                },
            )
        }
        composable(
            route = Routes.GROUP_MANAGE,
            arguments = listOf(
                navArgument("groupId") { type = NavType.StringType },
                navArgument("groupName") {
                    type = NavType.StringType
                    defaultValue = "Group"
                },
            ),
        ) { backStackEntry ->
            val groupName = backStackEntry.arguments?.getString("groupName").orEmpty()
            GroupManageScreen(
                groupName = groupName,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

@Composable
private fun SplashScreenRoute(navController: NavHostController) {
    val viewModel: SplashViewModel = hiltViewModel()
    val route by viewModel.route.collectAsState()

    LaunchedEffect(route) {
        when (route) {
            SplashRoute.Login -> navController.navigate(Routes.LOGIN) {
                popUpTo(Routes.SPLASH) { inclusive = true }
            }
            SplashRoute.Home -> navController.navigate(Routes.HOME) {
                popUpTo(Routes.SPLASH) { inclusive = true }
            }
            SplashRoute.Loading -> Unit
        }
    }

    SplashScreen(viewModel = viewModel)
}

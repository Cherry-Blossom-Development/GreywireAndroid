package com.cherryblossomdev.greywire.navigation

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.cherryblossomdev.greywire.data.AnalyticsRepository
import com.cherryblossomdev.greywire.data.LocalAnalytics
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.cherryblossomdev.greywire.data.PushNotifications
import com.cherryblossomdev.greywire.data.PushTarget
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cherryblossomdev.greywire.AppContainer
import com.cherryblossomdev.greywire.ui.components.GreywireBottomBar
import com.cherryblossomdev.greywire.ui.components.GreywireTab
import com.cherryblossomdev.greywire.ui.screens.ChatBadgeViewModel
import com.cherryblossomdev.greywire.ui.screens.ChatScreen
import com.cherryblossomdev.greywire.ui.screens.ChatViewModel
import com.cherryblossomdev.greywire.ui.screens.FriendsScreen
import com.cherryblossomdev.greywire.ui.screens.FriendsViewModel
import com.cherryblossomdev.greywire.ui.screens.MusicBioViewModel
import com.cherryblossomdev.greywire.ui.screens.MyPedalsScreen
import com.cherryblossomdev.greywire.ui.screens.MyPedalsViewModel
import com.cherryblossomdev.greywire.ui.screens.ProfileBandScreen
import com.cherryblossomdev.greywire.ui.screens.ProfileMusicBioScreen
import com.cherryblossomdev.greywire.ui.screens.ProfileBandViewModel
import com.cherryblossomdev.greywire.ui.screens.ProfileEditScreen
import com.cherryblossomdev.greywire.ui.screens.ProfileEditViewModel
import com.cherryblossomdev.greywire.ui.screens.ProfileInstrumentScreen
import com.cherryblossomdev.greywire.ui.screens.ProfileInstrumentViewModel
import com.cherryblossomdev.greywire.ui.screens.ProfileScreen
import com.cherryblossomdev.greywire.ui.screens.ProfileViewModel
import com.cherryblossomdev.greywire.ui.screens.SessionsScreen
import com.cherryblossomdev.greywire.ui.screens.SessionsViewModel
import com.cherryblossomdev.greywire.ui.screens.ClaimPedalScreen
import com.cherryblossomdev.greywire.ui.screens.ClaimPedalViewModel
import com.cherryblossomdev.greywire.ui.screens.EulaGateScreen
import com.cherryblossomdev.greywire.ui.screens.EulaGateViewModel
import com.cherryblossomdev.greywire.ui.screens.EulaScreen
import com.cherryblossomdev.greywire.ui.screens.ForgotPasswordScreen
import com.cherryblossomdev.greywire.ui.screens.ForgotPasswordViewModel
import com.cherryblossomdev.greywire.ui.screens.HomeScreen
import com.cherryblossomdev.greywire.ui.screens.HomeViewModel
import com.cherryblossomdev.greywire.ui.screens.LegalScreen
import com.cherryblossomdev.greywire.ui.screens.LegalViewModel
import com.cherryblossomdev.greywire.ui.screens.LoginScreen
import com.cherryblossomdev.greywire.ui.screens.LoginViewModel
import com.cherryblossomdev.greywire.ui.screens.PaywallScreen
import com.cherryblossomdev.greywire.ui.screens.PaywallViewModel
import com.cherryblossomdev.greywire.ui.screens.PrivacyPolicyScreen
import com.cherryblossomdev.greywire.ui.screens.SettingsScreen
import com.cherryblossomdev.greywire.ui.screens.SettingsViewModel
import com.cherryblossomdev.greywire.ui.screens.SignupScreen
import com.cherryblossomdev.greywire.ui.screens.SignupViewModel
import com.cherryblossomdev.greywire.ui.screens.UserProfileScreen
import com.cherryblossomdev.greywire.ui.screens.UserProfileViewModel
import kotlinx.coroutines.launch

sealed class Screen(val route: String) {
    object Login : Screen("login")
    object Signup : Screen("signup")
    object ForgotPassword : Screen("forgot-password")
    object EulaGate : Screen("eula-gate")
    // The five tabs, with the bottom bar (see GreywireTab)
    object Home : Screen(GreywireTab.Home.route)
    object Sessions : Screen(GreywireTab.Sessions.route)
    object Chat : Screen(GreywireTab.Chat.route)
    object Friends : Screen(GreywireTab.Friends.route)
    object Profile : Screen(GreywireTab.Profile.route)
    object ClaimPedal : Screen("claim-pedal")
    object MyPedals : Screen("my-pedals")
    // Profile editing (opened from the Profile tab)
    object ProfileEdit : Screen("profile-edit")
    object ProfileMusicBio : Screen("profile-music-bio")
    // A user_instruments row to edit; no id adds one
    object ProfileInstrument : Screen("profile-instrument?id={id}") {
        fun route(id: Int?) = if (id == null) "profile-instrument" else "profile-instrument?id=$id"
    }
    // A user_band_history row to edit; no id adds one
    object ProfileBand : Screen("profile-band?id={id}") {
        fun route(id: Int?) = if (id == null) "profile-band" else "profile-band?id=$id"
    }
    // Another member's profile (read only), opened from Friends
    object UserProfile : Screen("user/{handle}") {
        fun route(handle: String) = "user/${Uri.encode(handle)}"
    }
    object Settings : Screen("settings")
    object Legal : Screen("legal")
    object Eula : Screen("eula")
    object PrivacyPolicy : Screen("privacy-policy")
    // Shown on a 402 (free-tier limit reached); the backend's message is the argument
    object Paywall : Screen("paywall?message={message}") {
        fun route(message: String) = "paywall?message=${Uri.encode(message)}"
    }
}

@Composable
fun GreywireNavGraph(navController: NavHostController = rememberNavController()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val deps = remember { AppContainer(context.applicationContext) }

    // The Chat tab's unread count, kept current while signed in
    val chatBadge = viewModel { ChatBadgeViewModel(deps.chatRepository) }
    val chatUnread by chatBadge.unread.collectAsState()

    // Current user ID (set after login); later screens will need it
    val currentUserId = remember { mutableIntStateOf(0) }

    // Signed in and past the EULA step (the tabs have shown)
    var isReady by remember { mutableStateOf(false) }

    // Signed-in launches go through the EULA check before Home
    val startDestination = if (deps.authRepository.isLoggedIn()) Screen.EulaGate.route else Screen.Login.route

    fun goToLogin() {
        navController.navigate(Screen.Login.route) {
            popUpTo(0) { inclusive = true }
        }
    }

    fun performLogout() {
        currentUserId.intValue = 0
        isReady = false
        PushNotifications.pending.value = null
        deps.profileRepository.clearLastProfile()
        chatBadge.stop()
        deps.socketManager.disconnect()
        scope.launch { deps.authRepository.logout() }
        goToLogin()
    }

    // For a result with requiresSubscription (a 402): explain the limit and the plan.
    // Session uploads over the free-tier limit come here; band creation will too.
    fun showPaywall(message: String) {
        navController.navigate(Screen.Paywall.route(message))
    }

    // Switching tabs keeps one copy of each tab, remembers its state, and
    // keeps Home at the bottom of the back stack (Back from a tab goes Home).
    // Home is always there: the EULA step replaces itself with it.
    fun selectTab(tab: GreywireTab) {
        navController.navigate(tab.route) {
            popUpTo(Screen.Home.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // The bottom bar shows on the tabs only; Login, the EULA step and
    // sub-screens (Claim, Legal...) are full screen.
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentTab = GreywireTab.fromRoute(backStackEntry?.destination?.route)

    // On reaching the tabs (after the EULA step), start the badge; sign out stops it
    LaunchedEffect(currentTab != null) {
        if (currentTab != null) {
            chatBadge.start()
            isReady = true
        }
    }

    // Push notifications: register this device after signing in and on each
    // launch, and ask to show them (Android 13+, once per install)
    val askForNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(isReady) {
        if (!isReady) return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !deps.tokenManager.askedForNotifications &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            deps.tokenManager.askedForNotifications = true
            askForNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        deps.pushTokenRepository.register()
    }

    // A tapped notification: go to what it's about, once signed in
    val pushTarget by PushNotifications.pending.collectAsState()
    LaunchedEffect(pushTarget, isReady) {
        val target = pushTarget ?: return@LaunchedEffect
        if (!isReady) return@LaunchedEffect
        when (target) {
            is PushTarget.Room -> {
                selectTab(GreywireTab.Chat)
                deps.chatRepository.findRoom(target.roomId)?.let { deps.chatRepository.pendingOpen.value = it }
            }
            is PushTarget.Session, PushTarget.BandInvites -> {
                deps.sessionsRepository.pendingOpen.value = target
                selectTab(GreywireTab.Sessions)
            }
            PushTarget.FriendRequests -> {
                deps.friendsRepository.pendingRequests.value = true
                selectTab(GreywireTab.Friends)
            }
        }
        // Last: clearing it restarts this effect, which would cancel findRoom
        PushNotifications.pending.value = null
    }

    // Analytics: one visit per app process, signed in or not, and the tabs that
    // are features of their own (Lyric Lab and band pages record themselves)
    LaunchedEffect(Unit) { deps.analyticsRepository.recordVisit() }
    LaunchedEffect(currentTab) {
        val feature = when (currentTab) {
            GreywireTab.Sessions -> AnalyticsRepository.SESSIONS
            GreywireTab.Chat -> AnalyticsRepository.CHAT
            GreywireTab.Friends -> AnalyticsRepository.FRIENDS
            else -> null
        }
        if (feature != null) deps.analyticsRepository.recordFeature(feature)
    }

    CompositionLocalProvider(LocalAnalytics provides deps.analyticsRepository) {
    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (currentTab != null) GreywireBottomBar(
                selected = currentTab,
                onSelect = ::selectTab,
                badges = mapOf(GreywireTab.Chat to chatUnread)
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
        ) {
            composable(Screen.Login.route) {
                val viewModel = remember { LoginViewModel(deps.authRepository) }
                LoginScreen(
                    viewModel = viewModel,
                    onLoginSuccess = { userId ->
                        currentUserId.intValue = userId
                        navController.navigate(Screen.EulaGate.route) {
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    },
                    onCreateAccount = { navController.navigate(Screen.Signup.route) },
                    onForgotPassword = { navController.navigate(Screen.ForgotPassword.route) }
                )
            }

            composable(Screen.ForgotPassword.route) {
                val viewModel = remember { ForgotPasswordViewModel(deps.authRepository) }
                ForgotPasswordScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(Screen.Signup.route) {
                val viewModel = remember { SignupViewModel(deps.authRepository) }
                SignupScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    // Signed in: on to the EULA step, with Login and Signup gone from the back stack
                    onSignupSuccess = { userId ->
                        currentUserId.intValue = userId
                        navController.navigate(Screen.EulaGate.route) {
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(Screen.EulaGate.route) {
                val viewModel = remember { EulaGateViewModel(deps.authRepository) }
                EulaGateScreen(
                    viewModel = viewModel,
                    onAccepted = {
                        navController.navigate(Screen.Home.route) {
                            popUpTo(Screen.EulaGate.route) { inclusive = true }
                        }
                    },
                    onDecline = ::performLogout,
                    onSessionExpired = ::performLogout,
                    onOpenPrivacyPolicy = { navController.navigate(Screen.PrivacyPolicy.route) }
                )
            }

            composable(Screen.Home.route) {
                val viewModel = remember { HomeViewModel(deps.authRepository, deps.greywireRepository) }
                HomeScreen(
                    viewModel = viewModel,
                    onSessionExpired = ::performLogout,
                    onOpenLegal = { navController.navigate(Screen.Legal.route) },
                    onClaimPedal = { navController.navigate(Screen.ClaimPedal.route) },
                    onOpenMyPedals = { navController.navigate(Screen.MyPedals.route) }
                )
            }

            composable(Screen.Sessions.route) {
                // Scoped to the tab's back stack entry, so an open band, session or form
                // is still there after a screen on top (a profile, the paywall)
                val viewModel = viewModel { SessionsViewModel(deps.sessionsRepository, deps.bandsRepository) }
                SessionsScreen(
                    viewModel = viewModel,
                    repository = deps.sessionsRepository,
                    bandsRepository = deps.bandsRepository,
                    friendsRepository = deps.friendsRepository,
                    lyricsRepository = deps.lyricsRepository,
                    onShowPaywall = ::showPaywall,
                    onOpenProfile = { navController.navigate(Screen.UserProfile.route(it)) },
                    onSessionExpired = ::performLogout
                )
            }
            composable(Screen.Chat.route) {
                val viewModel = remember { ChatViewModel(deps.chatRepository) }
                ChatScreen(
                    viewModel = viewModel,
                    repository = deps.chatRepository,
                    moderationRepository = deps.moderationRepository,
                    friendsRepository = deps.friendsRepository,
                    onSessionExpired = ::performLogout
                )
            }
            composable(Screen.Friends.route) {
                val viewModel = remember { FriendsViewModel(deps.friendsRepository, deps.chatRepository) }
                FriendsScreen(
                    viewModel = viewModel,
                    onOpenProfile = { navController.navigate(Screen.UserProfile.route(it)) },
                    onOpenChat = { selectTab(GreywireTab.Chat) },
                    onSessionExpired = ::performLogout
                )
            }
            composable(Screen.UserProfile.route) { entry ->
                val handle = entry.arguments?.getString("handle").orEmpty()
                val viewModel = remember { UserProfileViewModel(deps.profileRepository, deps.friendsRepository, deps.moderationRepository, handle) }
                UserProfileScreen(
                    viewModel = viewModel,
                    handle = handle,
                    onBack = { navController.popBackStack() },
                    onSessionExpired = ::performLogout
                )
            }
            composable(Screen.Profile.route) {
                val viewModel = remember { ProfileViewModel(deps.profileRepository) }
                ProfileScreen(
                    viewModel = viewModel,
                    onEditProfile = { navController.navigate(Screen.ProfileEdit.route) },
                    onEditMusicBio = { navController.navigate(Screen.ProfileMusicBio.route) },
                    onEditInstrument = { navController.navigate(Screen.ProfileInstrument.route(it)) },
                    onEditBand = { navController.navigate(Screen.ProfileBand.route(it)) },
                    onOpenSettings = { navController.navigate(Screen.Settings.route) },
                    onLogout = ::performLogout,
                    onSessionExpired = ::performLogout
                )
            }

            composable(Screen.Settings.route) {
                val viewModel = remember { SettingsViewModel(deps.settingsRepository) }
                SettingsScreen(
                    viewModel = viewModel,
                    handle = deps.profileRepository.lastProfile?.handle,
                    onBack = { navController.popBackStack() },
                    onSessionExpired = ::performLogout
                )
            }

            // The Profile tab reloads when it comes back on screen, so saving just goes back
            composable(Screen.ProfileEdit.route) {
                val viewModel = remember { ProfileEditViewModel(deps.profileRepository) }
                ProfileEditScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                    onSessionExpired = ::performLogout
                )
            }

            composable(Screen.ProfileMusicBio.route) {
                val viewModel = remember { MusicBioViewModel(deps.profileRepository) }
                ProfileMusicBioScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onSaved = { navController.popBackStack() },
                    onSessionExpired = ::performLogout
                )
            }

            composable(
                Screen.ProfileInstrument.route,
                arguments = listOf(navArgument("id") {
                    type = NavType.IntType
                    defaultValue = -1
                })
            ) { entry ->
                val rowId = entry.arguments?.getInt("id")?.takeIf { it > 0 }
                val viewModel = remember { ProfileInstrumentViewModel(deps.profileRepository, rowId) }
                ProfileInstrumentScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onDone = { navController.popBackStack() },
                    onSessionExpired = ::performLogout
                )
            }

            composable(
                Screen.ProfileBand.route,
                arguments = listOf(navArgument("id") {
                    type = NavType.IntType
                    defaultValue = -1
                })
            ) { entry ->
                val rowId = entry.arguments?.getInt("id")?.takeIf { it > 0 }
                val viewModel = remember { ProfileBandViewModel(deps.profileRepository, rowId) }
                ProfileBandScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onDone = { navController.popBackStack() },
                    onSessionExpired = ::performLogout
                )
            }

            composable(Screen.ClaimPedal.route) {
                val viewModel = remember { ClaimPedalViewModel(deps.greywireRepository, deps.authRepository) }
                ClaimPedalScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    // Home reloads the membership when it comes back on screen
                    onDone = { navController.popBackStack() },
                    onSessionExpired = ::performLogout
                )
            }

            composable(Screen.MyPedals.route) {
                val viewModel = remember { MyPedalsViewModel(deps.greywireRepository) }
                MyPedalsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onClaimPedal = { navController.navigate(Screen.ClaimPedal.route) },
                    onSessionExpired = ::performLogout
                )
            }

            composable(Screen.Legal.route) {
                val viewModel = remember { LegalViewModel(deps.authRepository) }
                LegalScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenEula = { navController.navigate(Screen.Eula.route) },
                    onOpenPrivacyPolicy = { navController.navigate(Screen.PrivacyPolicy.route) },
                    onSessionExpired = ::performLogout
                )
            }

            composable(Screen.Eula.route) {
                EulaScreen(
                    onBack = { navController.popBackStack() },
                    onOpenPrivacyPolicy = { navController.navigate(Screen.PrivacyPolicy.route) }
                )
            }

            composable(
                Screen.Paywall.route,
                arguments = listOf(navArgument("message") {
                    type = NavType.StringType
                    defaultValue = "You've reached the free plan's limit."
                })
            ) { entry ->
                val viewModel = remember { PaywallViewModel(deps.billingRepository) }
                PaywallScreen(
                    viewModel = viewModel,
                    message = entry.arguments?.getString("message").orEmpty(),
                    onDismiss = { navController.popBackStack() }
                )
            }

            composable(Screen.PrivacyPolicy.route) {
                PrivacyPolicyScreen(onBack = { navController.popBackStack() })
            }
        }
    }
    }
}

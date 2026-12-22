package sonus.android.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navDeepLink
import sonus.android.feature.admin.chats.AdminChatMessagesScreen
import sonus.android.feature.admin.chats.AdminChatsScreen
import sonus.android.feature.admin.concerts.AdminConcertsScreen
import sonus.android.feature.admin.users.AdminUsersScreen
import sonus.android.feature.auth.blocked.BlockedScreen
import sonus.android.feature.auth.login.LoginScreen
import sonus.android.feature.auth.splash.SplashScreen
import sonus.android.feature.chat.ChatListScreen
import sonus.android.feature.chat.ChatMessagesScreen
import sonus.android.feature.concerts.detail.ConcertDetailScreen
import sonus.android.feature.dashboard.DashboardScreen
import sonus.android.feature.documents.DocumentsScreen
import sonus.android.feature.guide.GuideScreen
import sonus.android.feature.home.HomeScreen
import sonus.android.feature.manager.access.AccessScreen
import sonus.android.feature.manager.edit.ConcertEditScreen
import sonus.android.feature.manager.hub.ConcertManageHubScreen
import sonus.android.feature.manager.staff.StaffScreen
import sonus.android.feature.manager.tickets.TestTicketScreen
import sonus.android.feature.manager.tickets.TicketImportScreen
import sonus.android.feature.manager.timing.TimingScreen
import sonus.android.feature.merch.MerchScreen
import sonus.android.feature.profile.ProfileEditScreen
import sonus.android.feature.rider.RiderScreen
import sonus.android.feature.scan.ScannerScreen

@Composable
fun SonusNavHost(
    navController: NavHostController = rememberNavController(),
    pendingChatId: String? = null,
    onPendingChatHandled: () -> Unit = {},
) {
    val currentEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentEntry?.destination?.route

    LaunchedEffect(pendingChatId, currentRoute) {
        val chatId = pendingChatId ?: return@LaunchedEffect
        if (currentRoute == null || currentRoute == Routes.SPLASH) return@LaunchedEffect
        if (currentRoute == Routes.LOGIN || currentRoute == Routes.BLOCKED) {
            return@LaunchedEffect
        }
        navController.navigate(Routes.chatMessages(chatId)) {
            launchSingleTop = true
        }
        onPendingChatHandled()
    }

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH,
    ) {
        composable(Routes.SPLASH) {
            SplashScreen(
                onFinished = { destination ->
                    navController.navigate(destination) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                        launchSingleTop = true
                    }
                    val chatId = pendingChatId
                    if (chatId != null && destination == Routes.HOME) {
                        navController.navigate(Routes.chatMessages(chatId)) {
                            launchSingleTop = true
                        }
                        onPendingChatHandled()
                    }
                },
            )
        }

        composable(Routes.LOGIN) {
            LoginScreen(
                onLoggedIn = { navController.navigateClearingBackStack(Routes.HOME) },
                onBlocked = { navController.navigateClearingBackStack(Routes.BLOCKED) },
            )
        }

        composable(Routes.BLOCKED) {
            BlockedScreen(
                onLoggedOut = { navController.navigateClearingBackStack(Routes.LOGIN) },
            )
        }

        composable(Routes.HOME) {
            HomeScreen(
                onLoggedOut = { navController.navigateClearingBackStack(Routes.LOGIN) },
                onBlocked = { navController.navigateClearingBackStack(Routes.BLOCKED) },
                onOpenConcert = { concertId ->
                    navController.navigate(Routes.concertDetail(concertId))
                },
                onCreateConcert = { navController.navigate(Routes.CONCERT_NEW) },
                onOpenDashboard = { employmentId ->
                    navController.navigate(Routes.employmentDashboard(employmentId))
                },
                onOpenChat = { chatId -> navController.navigate(Routes.chatMessages(chatId)) },
                onOpenAdminUsers = { navController.navigate(Routes.ADMIN_USERS) },
                onOpenAdminConcerts = { navController.navigate(Routes.ADMIN_CONCERTS) },
                onOpenAdminChats = { navController.navigate(Routes.ADMIN_CHATS) },
                onOpenProfileEdit = { navController.navigate(Routes.PROFILE_EDIT) },
            )
        }

        composable(Routes.PROFILE_EDIT) {
            ProfileEditScreen(
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.CONCERT_DETAIL) { entry ->
            ConcertDetailScreen(
                concertId = entry.concertId(),
                onBack = { navController.popBackStack() },
                onManage = { concertId ->
                    navController.navigate(Routes.concertManage(concertId))
                },
                onScan = { concertId ->
                    navController.navigate(Routes.concertScan(concertId))
                },
                onMerch = { concertId ->
                    navController.navigate(Routes.concertMerch(concertId))
                },
                onDashboard = { employmentId ->
                    navController.navigate(Routes.employmentDashboard(employmentId))
                },
            )
        }

        composable(Routes.CONCERT_NEW) {
            ConcertEditScreen(
                concertId = null,
                onBack = { navController.popBackStack() },
                onSaved = { concertId ->
                    navController.navigate(Routes.concertManage(concertId)) {
                        popUpTo(Routes.CONCERT_NEW) { inclusive = true }
                    }
                },
            )
        }

        composable(Routes.CONCERT_EDIT) { entry ->
            ConcertEditScreen(
                concertId = entry.concertId(),
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }

        composable(Routes.CONCERT_MANAGE) { entry ->
            val concertId = entry.concertId()
            ConcertManageHubScreen(
                concertId = concertId,
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate(Routes.concertEdit(it)) },
                onStaff = { navController.navigate(Routes.concertStaff(it)) },
                onAccess = { navController.navigate(Routes.concertAccess(it)) },
                onTiming = { navController.navigate(Routes.concertTiming(it)) },
                onTickets = { navController.navigate(Routes.concertTickets(it)) },
                onTestTicket = { navController.navigate(Routes.concertTestTicket(it)) },
                onScan = { navController.navigate(Routes.concertScan(it)) },
                onMerch = { navController.navigate(Routes.concertMerch(it)) },
                onRider = { navController.navigate(Routes.concertRider(it)) },
                onDocuments = { navController.navigate(Routes.concertDocuments(it)) },
            )
        }

        composable(Routes.CONCERT_STAFF) { entry ->
            StaffScreen(
                concertId = entry.concertId(),
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.CONCERT_ACCESS) { entry ->
            AccessScreen(
                concertId = entry.concertId(),
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.CONCERT_TIMING) { entry ->
            TimingScreen(
                concertId = entry.concertId(),
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.CONCERT_TICKETS) { entry ->
            TicketImportScreen(
                concertId = entry.concertId(),
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.CONCERT_TEST_TICKET) { entry ->
            TestTicketScreen(
                concertId = entry.concertId(),
                onBack = { navController.popBackStack() },
                onScan = { navController.navigate(Routes.concertScan(it)) },
            )
        }

        composable(Routes.CONCERT_SCAN) { entry ->
            ScannerScreen(
                concertId = entry.concertId(),
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.CONCERT_MERCH) { entry ->
            MerchScreen(
                concertId = entry.concertId(),
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.CONCERT_RIDER) { entry ->
            RiderScreen(
                concertId = entry.concertId(),
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.CONCERT_DOCUMENTS) { entry ->
            DocumentsScreen(
                concertId = entry.concertId(),
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.EMPLOYMENT_DASHBOARD) { entry ->
            DashboardScreen(
                employmentId = entry.employmentId(),
                onBack = { navController.popBackStack() },
                onGuide = { navController.navigate(Routes.employmentGuide(it)) },
                onRider = { navController.navigate(Routes.concertRider(it)) },
            )
        }

        composable(Routes.EMPLOYMENT_GUIDE) { entry ->
            GuideScreen(
                employmentId = entry.employmentId(),
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.CHATS) {
            ChatListScreen(
                onOpenChat = { chatId ->
                    navController.navigate(Routes.chatMessages(chatId))
                },
            )
        }

        composable(
            route = Routes.CHAT_MESSAGES,
            deepLinks = listOf(navDeepLink { uriPattern = "sonus://chat/{chatId}" }),
        ) { entry ->
            ChatMessagesScreen(
                chatId = entry.chatId(),
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.ADMIN_USERS) {
            AdminUsersScreen(
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.ADMIN_CONCERTS) {
            AdminConcertsScreen(
                onBack = { navController.popBackStack() },
                onOpenConcert = { concertId ->
                    navController.navigate(Routes.concertDetail(concertId))
                },
                onCreateConcert = { navController.navigate(Routes.CONCERT_NEW) },
            )
        }

        composable(Routes.ADMIN_CHATS) {
            AdminChatsScreen(
                onBack = { navController.popBackStack() },
                onOpenChat = { chatId ->
                    navController.navigate(Routes.adminChatMessages(chatId))
                },
            )
        }

        composable(Routes.ADMIN_CHAT_MESSAGES) { entry ->
            AdminChatMessagesScreen(
                chatId = entry.adminChatId(),
                onBack = { navController.popBackStack() },
            )
        }
    }
}

private fun NavBackStackEntry.concertId(): String =
    arguments?.getString(Routes.CONCERT_DETAIL_ARG).orEmpty()

private fun NavBackStackEntry.employmentId(): String =
    arguments?.getString(Routes.EMPLOYMENT_DASHBOARD_ARG).orEmpty()

private fun NavBackStackEntry.adminChatId(): String =
    arguments?.getString(Routes.ADMIN_CHAT_MESSAGES_ARG).orEmpty()

private fun NavBackStackEntry.chatId(): String =
    arguments?.getString(Routes.CHAT_MESSAGES_ARG).orEmpty()

private fun NavHostController.navigateClearingBackStack(route: String) {
    navigate(route) {
        popUpTo(0) { inclusive = true }
        launchSingleTop = true
    }
}

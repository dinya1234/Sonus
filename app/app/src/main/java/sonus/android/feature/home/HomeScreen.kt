package sonus.android.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sonus.android.R
import sonus.android.domain.ConcertRules
import sonus.android.feature.admin.AdminHubScreen
import sonus.android.feature.chat.ChatListScreen
import sonus.android.feature.concerts.list.ConcertListScreen
import sonus.android.feature.profile.ProfileScreen

private enum class HomeTab {
    CONCERTS,
    CHATS,
    PROFILE,
    ADMIN,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onLoggedOut: () -> Unit,
    onBlocked: () -> Unit,
    onOpenConcert: (String) -> Unit,
    onCreateConcert: () -> Unit,
    onOpenDashboard: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenAdminUsers: () -> Unit,
    onOpenAdminConcerts: () -> Unit,
    onOpenAdminChats: () -> Unit,
    onOpenProfileEdit: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var selectedTabName by rememberSaveable { mutableStateOf(HomeTab.CONCERTS.name) }
    val selectedTab = HomeTab.values().firstOrNull { it.name == selectedTabName } ?: HomeTab.CONCERTS

    LaunchedEffect(state.isLoggedOut, state.isBlocked) {
        when {
            state.isBlocked -> onBlocked()
            state.isLoggedOut -> onLoggedOut()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.home_title)) },
                actions = {
                    if (selectedTab == HomeTab.CONCERTS && ConcertRules.canCreateConcert(state.user)) {
                        IconButton(onClick = onCreateConcert) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(R.string.manager_concert_new),
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedTab == HomeTab.CONCERTS,
                    onClick = { selectedTabName = HomeTab.CONCERTS.name },
                    icon = { Icon(Icons.Default.Event, contentDescription = null) },
                    label = { Text(stringResource(R.string.home_tab_concerts)) },
                )
                NavigationBarItem(
                    selected = selectedTab == HomeTab.CHATS,
                    onClick = { selectedTabName = HomeTab.CHATS.name },
                    icon = { Icon(Icons.Default.Chat, contentDescription = null) },
                    label = { Text(stringResource(R.string.home_tab_chats)) },
                )
                NavigationBarItem(
                    selected = selectedTab == HomeTab.PROFILE,
                    onClick = { selectedTabName = HomeTab.PROFILE.name },
                    icon = { Icon(Icons.Default.Person, contentDescription = null) },
                    label = { Text(stringResource(R.string.home_tab_profile)) },
                )
                if (state.user?.isAdmin == true) {
                    NavigationBarItem(
                        selected = selectedTab == HomeTab.ADMIN,
                        onClick = { selectedTabName = HomeTab.ADMIN.name },
                        icon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = null) },
                        label = { Text(stringResource(R.string.home_tab_admin)) },
                    )
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (selectedTab) {
                HomeTab.CONCERTS -> ConcertListScreen(
                    onOpenConcert = onOpenConcert,
                    canCreateConcert = ConcertRules.canCreateConcert(state.user),
                    onCreateConcert = onCreateConcert,
                )

                HomeTab.CHATS -> ChatListScreen(onOpenChat = onOpenChat)

                HomeTab.PROFILE -> ProfileScreen(
                    user = state.user,
                    onLogoutClick = viewModel::showLogoutDialog,
                    onEmploymentClick = onOpenDashboard,
                    onEditClick = onOpenProfileEdit,
                )

                HomeTab.ADMIN -> AdminHubScreen(
                    onOpenUsers = onOpenAdminUsers,
                    onOpenConcerts = onOpenAdminConcerts,
                    onOpenChats = onOpenAdminChats,
                )
            }
        }
    }

    if (state.showLogoutDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissLogoutDialog,
            title = { Text(stringResource(R.string.profile_logout_title)) },
            text = { Text(stringResource(R.string.profile_logout_message)) },
            confirmButton = {
                TextButton(
                    onClick = viewModel::logout,
                    enabled = !state.isLoggingOut,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.profile_logout))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissLogoutDialog,
                    enabled = !state.isLoggingOut,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun PlaceholderContent(
    icon: ImageVector,
    text: String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.common_coming_soon),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

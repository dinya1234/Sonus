package sonus.android.feature.admin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import sonus.android.R

@Composable
fun AdminHubScreen(
    onOpenUsers: () -> Unit,
    onOpenConcerts: () -> Unit,
    onOpenChats: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text(
            text = stringResource(R.string.admin_hub_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(R.string.admin_hub_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))

        AdminEntryCard(
            icon = Icons.Default.People,
            title = stringResource(R.string.admin_users_open),
            hint = stringResource(R.string.admin_users_open_hint),
            openLabel = stringResource(R.string.admin_users_open),
            onClick = onOpenUsers,
        )
        Spacer(Modifier.height(12.dp))
        AdminEntryCard(
            icon = Icons.Default.Event,
            title = stringResource(R.string.admin_concerts_open),
            hint = stringResource(R.string.admin_concerts_open_hint),
            openLabel = stringResource(R.string.admin_concerts_open),
            onClick = onOpenConcerts,
        )
        Spacer(Modifier.height(12.dp))
        AdminEntryCard(
            icon = Icons.Default.Chat,
            title = stringResource(R.string.admin_chats_open),
            hint = stringResource(R.string.admin_chats_open_hint),
            openLabel = stringResource(R.string.admin_chats_open),
            onClick = onOpenChats,
        )
    }
}

@Composable
private fun AdminEntryCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    hint: String,
    openLabel: String,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(onClickLabel = openLabel, onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(imageVector = icon, contentDescription = null)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

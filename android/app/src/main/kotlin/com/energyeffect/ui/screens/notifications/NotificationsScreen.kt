package com.energyeffect.ui.screens.notifications

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.energyeffect.data.local.NotificationEntity
import com.energyeffect.data.repository.NotificationRepository
import com.energyeffect.ui.collectAsStateWithLifecycleCompat
import com.energyeffect.ui.components.EcoCard
import com.energyeffect.ui.components.IconAvatar
import com.energyeffect.ui.theme.EcoColors
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@Composable
fun NotificationsScreen(
    viewModel: NotificationsViewModel = hiltViewModel(),
) {
    val notifications by viewModel.notifications.collectAsStateWithLifecycleCompat(emptyList())
    val unread by viewModel.unreadCount.collectAsStateWithLifecycleCompat(0)

    LaunchedEffect(Unit) { viewModel.refresh() }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Непрочитанных: $unread",
                style = MaterialTheme.typography.titleMedium,
                color = EcoColors.TextPrimary,
            )
            TextButton(
                onClick = { viewModel.markAllRead() },
                colors = ButtonDefaults.textButtonColors(contentColor = EcoColors.Accent),
            ) {
                Text("Прочитать все")
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (notifications.isEmpty()) {
                item {
                    Text(
                        "Уведомлений пока нет. Они появятся, когда вы повысите уровень, " +
                            "откроете достижение или придёт время повторить тему.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EcoColors.TextSecondary,
                    )
                }
            }

            items(notifications, key = { it.id }) { item ->
                NotificationCard(item) { viewModel.markRead(item.id) }
            }
        }
    }
}

@Composable
private fun NotificationCard(item: NotificationEntity, onClick: () -> Unit) {
    EcoCard(
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            IconAvatar(item.kind.icon(), EcoColors.Amber, size = 36)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = EcoColors.TextPrimary,
                )
                item.body?.let {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = EcoColors.TextSecondary,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    item.createdAt ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = EcoColors.TextMuted,
                )
            }
            if (!item.isRead) {
                Spacer(Modifier.width(8.dp))
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(EcoColors.Amber),
                )
            }
        }
    }
}

private fun String.icon(): ImageVector = when (this) {
    "LEVEL_UP" -> Icons.Rounded.TrendingUp
    "ACHIEVEMENT" -> Icons.Rounded.EmojiEvents
    "REVIEW_DUE" -> Icons.Rounded.Replay
    else -> Icons.Rounded.Notifications
}

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
) : ViewModel() {

    val notifications = notificationRepository.notifications
    val unreadCount = notificationRepository.unreadCount

    fun refresh() {
        viewModelScope.launch { runCatching { notificationRepository.refresh() } }
    }

    fun markRead(id: Long) {
        viewModelScope.launch { notificationRepository.markRead(id) }
    }

    fun markAllRead() {
        viewModelScope.launch { notificationRepository.markAllRead() }
    }
}

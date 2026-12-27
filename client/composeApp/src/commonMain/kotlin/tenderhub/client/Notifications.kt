package tenderhub.client

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NotificationsButton(state: ClientState, access: Access) {
    var open by remember(access) { mutableStateOf(false) }
    var unreadOnly by remember(access) { mutableStateOf(false) }
    var page by remember(access) { mutableStateOf(0) }
    var refresh by remember(access) { mutableStateOf(0) }
    var hasUnread by remember(access) { mutableStateOf(false) }
    val feedback = remember(access) { Feedback() }

    LaunchedEffect(access, state.revision, refresh) {
        while (true) {
            try {
                hasUnread = state.api.unreadCount(access) > 0
            } catch (_: ApiFailure) {
                // Keep the last known state if the server is temporarily unreachable.
            }
            delay(15.seconds)
        }
    }

    IconButton(
        onClick = {
            open = true
            refresh++
        },
        enabled = !state.pending,
    ) {
        BadgedBox(
            badge = {
                if (hasUnread) {
                    Badge(Modifier.size(8.dp), containerColor = MaterialTheme.colorScheme.error)
                }
            },
        ) {
            AppIcon(AppSymbol.BELL, if (hasUnread) "Уведомления, есть непрочитанные" else "Уведомления")
        }
    }

    if (!open) return
    val dismiss: () -> Unit = { if (!state.pending) open = false }
    val colors = MaterialTheme.colorScheme
    val refreshInbox: () -> Unit = { refresh++ }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.padding(12.dp).widthIn(max = 540.dp).fillMaxWidth().heightIn(max = 650.dp),
            color = colors.surface,
            shape = RoundedCornerShape(24.dp),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Heading("Уведомления") }
                    IconButton(onClick = dismiss, enabled = !state.pending) {
                        AppIcon(AppSymbol.CLOSE, "Закрыть уведомления")
                    }
                }
                HorizontalDivider(color = colors.outlineVariant)
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = unreadOnly,
                            onClick = {
                                unreadOnly = !unreadOnly
                                page = 0
                            },
                            label = { Text("Только непрочитанные") },
                            enabled = !state.pending,
                        )
                        TextButton(onClick = refreshInbox, enabled = !state.pending) { Text("Обновить") }
                    }
                    OperationError(feedback, refreshInbox, "Обновить уведомления")
                    ReadView(
                        Triple(unreadOnly, page, refresh),
                        state.revision,
                        { state.api.inbox(access, unreadOnly, page) },
                    ) { result ->
                        val lastPage = (result.totalPages - 1).coerceAtLeast(0)
                        if (page > lastPage) {
                            LaunchedEffect(lastPage) { page = lastPage }
                        } else {
                            if (result.items.isEmpty()) {
                                Empty(if (unreadOnly) "Нет непрочитанных уведомлений" else "Уведомлений пока нет")
                            }
                            val canMarkRead = !state.pending && feedback.failure?.uncertain != true
                            if (result.items.any { !it.read }) {
                                TextButton(onClick = { state.markRead(feedback, null) }, enabled = canMarkRead) {
                                    Text("Отметить все прочитанными")
                                }
                            }
                            for (notice in result.items) {
                                NotificationItem(
                                    notice,
                                    canMarkRead,
                                    !state.pending,
                                    markRead = { state.markRead(feedback, notice.id) },
                                    openTender = {
                                        open = false
                                        state.detail(it)
                                    },
                                )
                            }
                            Pages(result, !state.pending) { page = it }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationItem(
    notice: Notice,
    canMarkRead: Boolean,
    canOpen: Boolean,
    markRead: () -> Unit,
    openTender: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (notice.read) colors.surfaceVariant else colors.primaryContainer,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (!notice.read) {
                Text("Новое", style = MaterialTheme.typography.labelMedium, color = colors.onPrimaryContainer)
            }
            Text(notice.message, style = MaterialTheme.typography.bodyMedium)
            Text(displayDate(notice.createdAt), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            if (!notice.read || notice.tenderId != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    notice.tenderId?.let { id ->
                        TextButton(onClick = { openTender(id) }, enabled = canOpen) { Text("Открыть тендер") }
                    }
                    if (!notice.read) {
                        TextButton(onClick = markRead, enabled = canMarkRead) { Text("Отметить прочитанным") }
                    }
                }
            }
        }
    }
}

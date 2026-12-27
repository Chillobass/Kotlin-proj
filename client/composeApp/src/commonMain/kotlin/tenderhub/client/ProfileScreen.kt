package tenderhub.client

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val SignOutRed = Color(0xFFA62937)

@Composable
internal fun ProfileScreen(state: ClientState, user: User) {
    var confirm by remember { mutableStateOf(false) }
    val access = state.access ?: return
    val exitColors = ButtonDefaults.buttonColors(containerColor = SignOutRed, contentColor = Color.White)

    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 760.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Heading("Профиль")
            ReadView(user.id, state.revision, { state.api.login(access) }) { profile ->
                ProfileIdentity(profile)
                if (profile.blocked) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text(
                            "Аккаунт заблокирован. Доступен просмотр.",
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            ConnectionCard(access.baseUrl)
            Button(
                onClick = { confirm = true },
                modifier = Modifier.heightIn(min = 48.dp),
                colors = exitColors,
                shape = RoundedCornerShape(12.dp),
                enabled = !state.pending,
            ) {
                Text("Выйти из аккаунта", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (confirm) {
        Confirm(
            "Выйти из аккаунта?",
            "Для повторного входа потребуется пароль.",
            "Выйти",
            onDismiss = { confirm = false },
            confirmColors = exitColors,
        ) {
            confirm = false
            state.signOut()
        }
    }
}

@Composable
private fun ConnectionCard(address: String) {
    Panel {
        Text(
            "Подключение",
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            "Адрес сервера",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelLarge,
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = RoundedCornerShape(10.dp),
        ) {
            SelectionContainer {
                Text(address, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun ProfileIdentity(user: User) {
    val gradient = Brush.horizontalGradient(listOf(Color(0xFF131A35), MaterialTheme.colorScheme.primary))
    BoxWithConstraints(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(gradient).padding(20.dp),
    ) {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        if (maxWidth >= 280.dp * scale) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ProfileAvatar(user)
                ProfileDetails(user, Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ProfileAvatar(user)
                ProfileDetails(user)
            }
        }
    }
}

@Composable
private fun ProfileAvatar(user: User) {
    val initials = remember(user.displayName, user.email) {
        user.displayName.split(' ')
            .mapNotNull { word -> word.firstOrNull { it.isLetterOrDigit() } }
            .take(2)
            .joinToString("")
            .ifEmpty { user.email.firstOrNull { it.isLetterOrDigit() }?.toString() ?: "T" }
            .uppercase()
    }
    Surface(
        modifier = Modifier.sizeIn(minWidth = 72.dp, minHeight = 72.dp).clearAndSetSemantics {},
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(18.dp),
    ) {
        Box(Modifier.padding(12.dp), contentAlignment = Alignment.Center) {
            Text(initials, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun ProfileDetails(user: User, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            user.displayName.ifBlank { user.email },
            color = Color.White,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        if (user.displayName.isNotBlank()) {
            Text(user.email, color = Color(0xFFE6EAFF), style = MaterialTheme.typography.bodyLarge)
        }
        LabelChip(
            if (user.role == Role.ADMIN) "Администратор" else "Участник площадки",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

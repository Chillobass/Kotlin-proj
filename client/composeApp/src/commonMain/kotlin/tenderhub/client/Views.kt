package tenderhub.client

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private val Canvas = Color(0xFFF0F2FA)
private val Accent = Color(0xFF2237DB)
private val Ink = Color(0xFF131A35)
private val Muted = Color(0xFF515C78)
private val Colors = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6EAFF),
    onPrimaryContainer = Color(0xFF1E30A9),
    secondary = Color(0xFF186458),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDEF2EB),
    onSecondaryContainer = Color(0xFF164C43),
    tertiary = Color(0xFF745019),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF8ECD6),
    onTertiaryContainer = Color(0xFF604012),
    background = Canvas,
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    surfaceVariant = Color(0xFFEDF0F8),
    onSurfaceVariant = Muted,
    outline = Color(0xFF687494),
    outlineVariant = Color(0xFFD8DEEF),
    error = Color(0xFFA62937),
    errorContainer = Color(0xFFFFE8EB),
    onErrorContainer = Color(0xFF781C2C),
)

@Composable
internal fun TenderHubTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}

@Composable
internal fun TenderHubApp(state: ClientState, expandedWindow: Boolean = false) {
    TenderHubTheme {
        Surface(modifier = Modifier.fillMaxSize(), color = Canvas) {
            val user = state.user
            val access = state.access
            if (user == null || access == null) {
                Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
                    Column(
                        Modifier.widthIn(max = 510.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Brand()
                        NoticeBar(state)
                        LoginScreen(state)
                    }
                }
            } else {
                BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                    val wide = maxWidth >= 1100.dp || (expandedWindow && maxWidth >= 720.dp)
                    val screen = state.screen
                    val tabs = if (user.role == Role.ADMIN) {
                        listOf(Tab.CATALOG, Tab.REVIEW)
                    } else {
                        listOf(Tab.CATALOG, Tab.TENDERS, Tab.BIDS)
                    }
                    val active = state.activeTab
                    Scaffold(
                        containerColor = Canvas,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        topBar = { AppHeader(state, access) },
                        bottomBar = {
                            if (!wide && screen is Screen.Home) BottomNavigation(tabs, active, !state.pending, state::tab)
                        },
                    ) { padding ->
                        Row(Modifier.fillMaxSize().padding(padding)) {
                            if (wide) SideNavigation(tabs, active, !state.pending, state::tab)
                            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                                key(screen) {
                                    Column(
                                        Modifier.widthIn(max = if (screen is Screen.Home) 1440.dp else 940.dp)
                                            .fillMaxWidth().verticalScroll(rememberScrollState())
                                            .padding(horizontal = if (wide) 28.dp else 16.dp, vertical = if (wide) 28.dp else 16.dp),
                                        verticalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        NoticeBar(state)
                                        when (screen) {
                                            is Screen.Home -> HomeScreen(state, access, user, screen.tab)
                                            is Screen.Detail -> DetailScreen(state, access, user, screen.id)
                                            is Screen.Rating -> RatingScreen(state, access, screen.id)
                                            is Screen.Editor -> EditorScreen(state, screen.draft)
                                            is Screen.Offer -> OfferScreen(state, screen.draft)
                                            is Screen.Decision -> DecisionScreen(state, screen)
                                            Screen.Profile -> ProfileScreen(state, user)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HomeHeading(title: String) {
    Text(
        title,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineLarge,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
internal fun Heading(title: String, subtitle: String? = null) {
    Text(
        title,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.headlineMedium,
        fontWeight = FontWeight.Bold,
    )
    if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Muted)
}

@Composable
internal fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Colors.surface),
        border = BorderStroke(1.dp, Colors.outlineVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            content()
        }
    }
}

@Composable
internal fun StatusChip(status: Status) {
    val colors = MaterialTheme.colorScheme
    val (background, text) = when (status) {
        Status.OPEN -> colors.secondaryContainer to colors.onSecondaryContainer
        Status.COMPLETED -> colors.primaryContainer to colors.onPrimaryContainer
        Status.ON_REVIEW -> colors.tertiaryContainer to colors.onTertiaryContainer
        Status.REJECTED, Status.CANCELLED -> colors.errorContainer to colors.onErrorContainer
        Status.FAILED -> colors.surfaceVariant to colors.onSurfaceVariant
    }
    LabelChip(status.title, background, text)
}

@Composable
internal fun LabelChip(label: String, background: Color, foreground: Color) {
    Surface(color = background, contentColor = foreground, shape = RoundedCornerShape(8.dp)) {
        Text(
            label,
            Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
internal fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    hint: String? = null,
    enabled: Boolean = true,
    multiline: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text,
    secret: Boolean = false,
) {
    val help = error ?: hint
    val supporting: (@Composable () -> Unit)? = if (help == null) null else ({ Text(help) })
    OutlinedTextField(
        value = value, onValueChange = onChange, modifier = modifier.fillMaxWidth(),
        label = { Text(label) }, singleLine = !multiline, minLines = if (multiline) 3 else 1,
        maxLines = if (multiline) 7 else 1, enabled = enabled,
        isError = error != null,
        supportingText = supporting,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
    )
}

@Composable
internal fun <T> Choice(
    label: String,
    selected: T,
    options: List<T>,
    title: (T) -> String,
    onChange: (T) -> Unit,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(
            onClick = { expanded = true },
            enabled = enabled,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("$label · ${title(selected)}", Modifier.weight(1f, fill = false))
                Text("▾", Modifier.clearAndSetSemantics {})
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            for (option in options) {
                DropdownMenuItem(
                    text = { Text(title(option)) },
                    onClick = {
                        expanded = false
                        onChange(option)
                    },
                )
            }
        }
    }
}

@Composable
private fun NoticeBar(state: ClientState) {
    val notice = state.notice ?: return
    Surface(
        color = Colors.primaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(Modifier.padding(start = 12.dp, end = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(notice, Modifier.weight(1f).padding(vertical = 8.dp), color = Colors.onPrimaryContainer)
            TextButton(onClick = state::dismissNotice) { Text("Закрыть") }
        }
    }
}

@Composable
internal fun ErrorPanel(
    failure: ApiFailure,
    action: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(
        color = Colors.errorContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(failure.message.orEmpty(), color = Colors.onErrorContainer)
            if (failure.uncertain) {
                Text(
                    "Сервер мог выполнить операцию. Проверьте сохранённый результат перед новой отправкой.",
                    color = Colors.onErrorContainer,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            if (action != null && onAction != null) TextButton(onClick = onAction) { Text(action) }
        }
    }
}

private data class Loaded<T>(val data: T)

@Composable
internal fun <T> ReadView(
    requestKey: Any,
    revision: Int,
    load: suspend () -> T,
    header: @Composable (T?) -> Unit = {},
    content: @Composable (T) -> Unit,
) {
    var retry by remember(requestKey) { mutableStateOf(0) }
    var value by remember(requestKey, revision, retry) { mutableStateOf<Loaded<T>?>(null) }
    var failure by remember(requestKey, revision, retry) { mutableStateOf<ApiFailure?>(null) }
    LaunchedEffect(requestKey, revision, retry) {
        try {
            value = Loaded(load())
        } catch (e: ApiFailure) {
            failure = e
        }
    }
    val result = value
    val error = failure
    header(result?.data)
    when {
        error != null -> ErrorPanel(error, "Повторить загрузку") { retry++ }
        result != null -> content(result.data)
        else -> Row(
            Modifier.fillMaxWidth().padding(vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            Text("Загрузка данных…")
        }
    }
}

@Composable
internal fun Empty(title: String, hint: String = "") {
    Panel {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        if (hint.isNotEmpty()) Text(hint, color = Muted)
    }
}

@Composable
internal fun Pages(page: Page<*>, enabled: Boolean, change: (Int) -> Unit) {
    if (page.totalPages > 1 || page.page > 0) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton({ change(page.page - 1) }, enabled = enabled && page.page > 0) { Text("‹ Назад") }
            Text("${page.page + 1} / ${page.totalPages.coerceAtLeast(1)}")
            TextButton({ change(page.page + 1) }, enabled = enabled && page.page + 1 < page.totalPages) { Text("Далее ›") }
        }
    }
}

@Composable
private fun LoginScreen(state: ClientState) {
    val draft = state.login
    val busy = state.pending
    val feedback = draft.feedback
    Panel {
        Heading(
            if (draft.register) "Создать аккаунт" else "Вход в TenderHub",
            if (draft.register) "Укажите данные для участия в тендерах." else "Откройте каталог и управляйте своими тендерами.",
        )
        Field(
            "Адрес сервера",
            draft.server,
            {
                draft.server = it
                feedback.changed("server")
            },
            error = feedback.fields["server"],
            enabled = !busy,
            keyboard = KeyboardType.Uri,
        )
        if (draft.register) {
            Field(
                "Имя",
                draft.displayName,
                {
                    draft.displayName = it
                    feedback.changed("displayName")
                },
                error = feedback.fields["displayName"],
                enabled = !busy,
            )
        }
        Field(
            "Почта",
            draft.email,
            {
                draft.email = it
                feedback.changed("email")
            },
            error = feedback.fields["email"],
            enabled = !busy,
            keyboard = KeyboardType.Email,
        )
        Field(
            "Пароль",
            draft.password,
            {
                draft.password = it
                feedback.changed("password")
            },
            error = feedback.fields["password"],
            enabled = !busy,
            keyboard = KeyboardType.Password,
            secret = true,
        )
        feedback.failure?.let {
            if (it.uncertain && draft.register) {
                ErrorPanel(it, "Перейти ко входу") {
                    draft.register = false
                    feedback.clear()
                }
            } else {
                ErrorPanel(it)
            }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Button(
            onClick = state::signIn,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            enabled = !busy && feedback.failure?.uncertain != true,
        ) {
            Text(
                if (busy) {
                    "Связываемся с сервером…"
                } else if (draft.register) {
                    "Зарегистрироваться"
                } else {
                    "Войти"
                },
            )
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(
                onClick = {
                    draft.register = !draft.register
                    feedback.clear()
                },
                modifier = Modifier.heightIn(min = 48.dp),
                enabled = !busy,
            ) {
                Text(if (draft.register) "У меня есть аккаунт" else "Создать аккаунт", textAlign = TextAlign.Center)
            }
        }
    }
}

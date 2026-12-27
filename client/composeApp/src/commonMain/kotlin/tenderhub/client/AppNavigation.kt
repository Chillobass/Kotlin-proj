package tenderhub.client

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role as SemanticRole

@Composable
internal fun Brand() {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(36.dp).background(colors.primary, RoundedCornerShape(10.dp)).clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            Text("T", color = colors.onPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
        }
        Text(
            "TenderHub",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun AppHeader(state: ClientState, access: Access) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface) {
        Column {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.weight(1f)) {
                    if (state.canGoBack) {
                        TextButton(onClick = state::back, enabled = !state.pending) { Text("‹ Назад") }
                    } else {
                        Brand()
                    }
                }
                NotificationsButton(state, access)
                if (state.screen != Screen.Profile) {
                    IconButton(onClick = { state.open(Screen.Profile) }, enabled = !state.pending) {
                        AppIcon(AppSymbol.PROFILE, "Профиль")
                    }
                }
            }
            if (state.pending) LinearProgressIndicator(Modifier.fillMaxWidth())
            HorizontalDivider(color = colors.outlineVariant)
        }
    }
}

@Composable
internal fun SideNavigation(tabs: List<Tab>, active: Tab, enabled: Boolean, onSelect: (Tab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface) {
        Row(Modifier.width(198.dp).fillMaxHeight()) {
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).selectableGroup().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (tab in tabs) {
                    NavItem(tab, active, enabled, true, onSelect, Modifier.fillMaxWidth())
                }
            }
            VerticalDivider(color = colors.outlineVariant)
        }
    }
}

@Composable
internal fun BottomNavigation(tabs: List<Tab>, active: Tab, enabled: Boolean, onSelect: (Tab) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.fillMaxWidth().selectableGroup().padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                for (tab in tabs) {
                    NavItem(tab, active, enabled, false, onSelect, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun NavItem(
    tab: Tab,
    active: Tab,
    enabled: Boolean,
    vertical: Boolean,
    onSelect: (Tab) -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val selected = tab == active
    val foreground = if (selected) colors.onPrimary else colors.onSurfaceVariant
    val shape = RoundedCornerShape(14.dp)
    var focused by remember(tab) { mutableStateOf(false) }
    Surface(
        modifier = modifier.heightIn(min = 52.dp).clip(shape)
            .then(if (focused) Modifier.border(2.dp, if (selected) colors.onPrimary else colors.primary, shape) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .selectable(selected, enabled = enabled, role = SemanticRole.Tab, onClick = { onSelect(tab) }),
        shape = shape,
        color = if (selected) colors.primary else colors.surface,
        contentColor = if (enabled) foreground else foreground.copy(alpha = 0.65f),
    ) {
        val symbol = when (tab) {
            Tab.CATALOG -> AppSymbol.CATALOG
            Tab.TENDERS -> AppSymbol.TENDERS
            Tab.BIDS -> AppSymbol.BIDS
            Tab.REVIEW -> AppSymbol.REVIEW
        }
        if (vertical) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AppIcon(symbol)
                NavLabel(tab, vertical = true)
            }
        } else {
            Column(
                Modifier.padding(horizontal = 3.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
            ) {
                AppIcon(symbol)
                NavLabel(tab, vertical = false)
            }
        }
    }
}

@Composable
private fun NavLabel(tab: Tab, vertical: Boolean) {
    Text(
        tab.title,
        style = if (vertical) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        textAlign = if (vertical) TextAlign.Start else TextAlign.Center,
    )
}

internal enum class AppSymbol { CATALOG, TENDERS, BIDS, REVIEW, BELL, PROFILE, CLOSE }

@Composable
internal fun AppIcon(symbol: AppSymbol, description: String? = null) {
    val color = LocalContentColor.current
    val semantics = if (description == null) Modifier else Modifier.semantics { contentDescription = description }
    Canvas(Modifier.size(20.dp).then(semantics)) {
        scale(size.width / 24f, size.height / 24f, pivot = Offset.Zero) {
            val stroke = Stroke(width = 1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val path = Path()
            when (symbol) {
                AppSymbol.CATALOG -> {
                    for (left in listOf(3f, 13f)) {
                        for (top in listOf(3f, 13f)) {
                            drawRoundRect(color, Offset(left, top), Size(8f, 8f), CornerRadius(1.7f), style = stroke)
                        }
                    }
                }
                AppSymbol.TENDERS -> {
                    drawRoundRect(color, Offset(3f, 7f), Size(18f, 14f), CornerRadius(2f), style = stroke)
                    path.moveTo(8f, 7f)
                    path.lineTo(8f, 4f)
                    path.lineTo(16f, 4f)
                    path.lineTo(16f, 7f)
                    path.moveTo(3f, 13f)
                    path.lineTo(21f, 13f)
                }
                AppSymbol.BIDS, AppSymbol.REVIEW -> {
                    drawRoundRect(color, Offset(5f, 3f), Size(14f, 18f), CornerRadius(2f), style = stroke)
                    if (symbol == AppSymbol.BIDS) {
                        path.moveTo(8f, 9f)
                        path.lineTo(16f, 9f)
                        path.moveTo(8f, 14f)
                        path.lineTo(14f, 14f)
                    } else {
                        path.moveTo(8f, 12f)
                        path.lineTo(11f, 15f)
                        path.lineTo(16f, 9f)
                    }
                }
                AppSymbol.BELL -> {
                    path.moveTo(18f, 9f)
                    path.cubicTo(18f, 1f, 6f, 1f, 6f, 9f)
                    path.cubicTo(6f, 15f, 3.5f, 15.5f, 3.5f, 17f)
                    path.lineTo(20.5f, 17f)
                    path.cubicTo(20.5f, 15.5f, 18f, 15f, 18f, 9f)
                    path.close()
                    path.moveTo(9.5f, 20f)
                    path.cubicTo(10.8f, 21.8f, 13.2f, 21.8f, 14.5f, 20f)
                }
                AppSymbol.PROFILE -> {
                    drawCircle(color, radius = 3.7f, center = Offset(12f, 7f), style = stroke)
                    path.moveTo(4f, 21f)
                    path.cubicTo(4f, 12f, 20f, 12f, 20f, 21f)
                    path.lineTo(4f, 21f)
                }
                AppSymbol.CLOSE -> {
                    path.moveTo(6f, 6f)
                    path.lineTo(18f, 18f)
                    path.moveTo(18f, 6f)
                    path.lineTo(6f, 18f)
                }
            }
            drawPath(path, color, style = stroke)
        }
    }
}

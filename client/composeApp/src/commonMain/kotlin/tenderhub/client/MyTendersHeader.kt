package tenderhub.client

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun MyTendersHeader(state: ClientState, user: User, page: Page<Tender>?) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        if (maxWidth >= 740.dp * fontScale) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MyTendersActions(state, user, Modifier.weight(1f))
                TenderOverview(page, Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                MyTendersActions(state, user, Modifier.fillMaxWidth())
                TenderOverview(page, Modifier.fillMaxWidth())
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MyTendersActions(state: ClientState, user: User, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HomeHeading("Мои тендеры")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!user.blocked) {
                Button(
                    onClick = { state.open(Screen.Editor(TenderDraft(null))) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    enabled = !state.pending,
                ) { Text("Создать тендер") }
            }
            TextButton(
                onClick = state::refresh,
                enabled = !state.pending,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Обновить список") }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TenderOverview(page: Page<Tender>?, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val accentText = colors.onPrimary.copy(alpha = 0.88f)
    Surface(modifier, color = colors.primary, contentColor = colors.onPrimary, shape = RoundedCornerShape(22.dp)) {
        Box {
            Canvas(Modifier.matchParentSize()) {
                val center = Offset(size.width * 0.96f, size.height * 0.28f)
                val width = size.height * 2.2f
                for (index in 0..4) {
                    val height = size.height * (0.28f + index * 0.19f)
                    rotate(degrees = -36f, pivot = center) {
                        drawOval(
                            color = colors.onPrimary.copy(alpha = 0.12f),
                            topLeft = Offset(center.x - width / 2, center.y - height / 2),
                            size = Size(width, height),
                            style = Stroke(width = 1.dp.toPx()),
                        )
                    }
                }
            }
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Всего тендеров", color = accentText, style = MaterialTheme.typography.labelLarge)
                Text(
                    page?.total?.toString() ?: "—",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                )
                Text("На этой странице", color = accentText, style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OverviewCount("Приём заявок", page?.items?.count { it.status == Status.OPEN })
                    OverviewCount("На модерации", page?.items?.count { it.status == Status.ON_REVIEW })
                }
            }
        }
    }
}

@Composable
private fun OverviewCount(label: String, value: Int?) {
    Text(
        "$label · ${value ?: "—"}",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
    )
}

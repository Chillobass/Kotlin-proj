package tenderhub.client

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
internal fun <T> MarketGrid(items: List<T>, card: @Composable (T, Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 16.dp
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val columns = when {
            maxWidth >= 1120.dp * fontScale -> 3
            maxWidth >= 660.dp * fontScale -> 2
            else -> 1
        }
        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            for (row in items.chunked(columns)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    for (item in row) {
                        card(item, Modifier.weight(1f))
                    }
                    if (row.size < columns) Spacer(Modifier.weight((columns - row.size).toFloat()))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TenderCard(tender: Tender, modifier: Modifier, enabled: Boolean, onOpen: () -> Unit) {
    MarketCard(modifier) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusChip(tender.status)
            LabelChip(tender.category.title, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        }
        CardTitle(tender.title)
        if (tender.description.isNotBlank()) {
            Text(
                tender.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TenderMetrics(tender)
        OpenTenderButton(enabled, onOpen)
    }
}

@Composable
internal fun BidCard(bid: Bid, modifier: Modifier, enabled: Boolean, onOpen: () -> Unit) {
    MarketCard(modifier) {
        StatusChip(bid.tenderStatus)
        CardTitle(bid.tenderTitle.ifBlank { "Тендер" })
        BidSummary(bid)
        OpenTenderButton(enabled, onOpen)
    }
}

@Composable
private fun MarketCard(modifier: Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

@Composable
private fun CardTitle(title: String) {
    Text(
        title,
        modifier = Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun OpenTenderButton(enabled: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val outline = when {
        !enabled -> MaterialTheme.colorScheme.outlineVariant
        focused -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.outline
    }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).onFocusChanged { focused = it.isFocused },
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(if (focused) 2.dp else 1.dp, outline),
    ) {
        Text("Открыть тендер", fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun TenderMetrics(tender: Tender) {
    PriceMetric("Максимальная цена", money(tender.maxPrice.content))
    MetricPair("Дедлайн подачи", displayDate(tender.deadline), "Активные заявки", tender.activeBids.toString())
}

@Composable
internal fun OfferTerms(price: String, deliveryDays: Int, warrantyMonths: Int) {
    PriceMetric("Цена предложения", money(price))
    MetricPair(
        "Срок выполнения",
        "$deliveryDays дн.",
        "Гарантия",
        if (warrantyMonths == 0) "Без гарантии" else "$warrantyMonths мес.",
    )
}

@Composable
internal fun BidSummary(bid: Bid) {
    OfferTerms(bid.price.content, bid.deliveryDays, bid.warrantyMonths)
    if (bid.status == "WITHDRAWN") {
        LabelChip("Заявка отозвана", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
    }
    bid.place?.let { place ->
        val score = bid.score?.content?.let { " · Балл $it" }.orEmpty()
        LabelChip(
            "Место $place$score",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
    bid.comment?.takeIf { it.isNotBlank() }?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun PriceMetric(label: String, value: String) {
    Surface(
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetricPair(firstLabel: String, firstValue: String, secondLabel: String, secondValue: String) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            maxItemsInEachRow = if (maxWidth >= 254.dp * fontScale) 2 else 1,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Metric(
                firstLabel,
                firstValue,
                MaterialTheme.colorScheme.secondaryContainer,
                MaterialTheme.colorScheme.onSecondaryContainer,
                Modifier.weight(1f),
            )
            Metric(
                secondLabel,
                secondValue,
                MaterialTheme.colorScheme.tertiaryContainer,
                MaterialTheme.colorScheme.onTertiaryContainer,
                Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun Metric(label: String, value: String, background: Color, foreground: Color, modifier: Modifier) {
    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {},
        color = background,
        contentColor = foreground,
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        }
    }
}

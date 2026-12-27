package tenderhub.client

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HomeScreen(state: ClientState, access: Access, user: User, tab: Tab) {
    val page = state.page(tab)
    when (tab) {
        Tab.CATALOG -> {
            HomeHeading("Каталог тендеров")
            CatalogFilters(state, tab)
            ReadView(
                Triple(state.status, state.search, page),
                state.revision,
                { state.api.catalogue(access, state.status, state.search, page) },
            ) {
                TenderList(it, state, tab, "Тендеры не найдены", "Выберите другой статус или измените запрос.")
            }
        }
        Tab.TENDERS -> {
            ReadView(
                page,
                state.revision,
                { state.api.mine(access, page) },
                header = { MyTendersHeader(state, user, it) },
            ) {
                TenderList(
                    it, state, tab, "У вас пока нет тендеров", "Создайте тендер, чтобы отправить его на модерацию.",
                    showTotal = false,
                )
            }
        }
        Tab.BIDS -> {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(Modifier.align(Alignment.CenterVertically)) { HomeHeading("Мои заявки") }
                Box(Modifier.align(Alignment.CenterVertically)) { Reload(state) }
            }
            ReadView(page, state.revision, { state.api.bids(access, page) }) { result ->
                if (result.items.isEmpty()) {
                    Empty("Заявок пока нет", "Откройте каталог и выберите тендер с приёмом заявок.")
                } else {
                    MarketGrid(result.items) { bid, modifier ->
                        BidCard(bid, modifier, enabled = !state.pending) { state.detail(bid.tenderId) }
                    }
                }
                Pages(result, !state.pending) { state.setPage(tab, it) }
            }
        }
        Tab.REVIEW -> ReviewScreen(state, access, page)
    }
}

@Composable
private fun CatalogFilters(state: ClientState, tab: Tab) {
    Panel {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
            if (maxWidth >= 780.dp * fontScale) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CatalogueSearchField(state, Modifier.weight(1f))
                    CatalogFilterActions(state, tab)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CatalogueSearchField(state)
                    CatalogFilterActions(state, tab)
                }
            }
        }
    }
}

@Composable
private fun CatalogueSearchField(state: ClientState, modifier: Modifier = Modifier) {
    Field(
        "Название или описание",
        state.searchDraft,
        { state.searchDraft = it },
        modifier = modifier,
        enabled = !state.pending,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CatalogFilterActions(state: ClientState, tab: Tab) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Choice(
            "Статус",
            state.status,
            listOf(Status.OPEN, Status.COMPLETED, Status.FAILED, Status.CANCELLED),
            Status::title,
            {
                state.status = it
                state.setPage(tab, 0)
            },
            enabled = !state.pending,
        )
        Button(
            {
                state.search = state.searchDraft.trim()
                state.setPage(tab, 0)
                state.refresh()
            },
            modifier = Modifier.heightIn(min = 48.dp),
            enabled = !state.pending,
        ) { Text("Найти тендеры") }
        if (state.search.isNotEmpty() || state.searchDraft.isNotEmpty()) {
            TextButton(
                {
                    state.search = ""
                    state.searchDraft = ""
                    state.setPage(tab, 0)
                },
                modifier = Modifier.heightIn(min = 48.dp),
                enabled = !state.pending,
            ) { Text("Сбросить") }
        }
    }
}

@Composable
private fun TenderList(
    result: Page<Tender>,
    state: ClientState,
    tab: Tab,
    title: String,
    hint: String,
    showTotal: Boolean = true,
) {
    if (result.items.isEmpty()) {
        Empty(title, hint)
    } else {
        if (showTotal) {
            Text(
                "Найдено: ${result.total}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        MarketGrid(result.items) { tender, modifier ->
            TenderCard(tender, modifier, enabled = !state.pending) { state.detail(tender.id) }
        }
    }
    Pages(result, !state.pending) { state.setPage(tab, it) }
}

@Composable
private fun ReviewScreen(state: ClientState, access: Access, page: Int) {
    var confirm by remember { mutableStateOf(false) }
    val feedback = remember { Feedback() }
    Heading("Модерация", "Проверьте условия и опубликуйте тендер или укажите причину отклонения.")
    Button({ confirm = true }, enabled = !state.pending && feedback.failure?.uncertain != true) {
        Text(if (state.pending) "Закрываем тендеры…" else "Закрыть просроченные тендеры")
    }
    OperationError(feedback, state::refresh, "Обновить список")
    Reload(state)
    ReadView(page, state.revision, { state.api.review(access, page) }) {
        TenderList(it, state, Tab.REVIEW, "Очередь пуста", "Новые заявки на публикацию появятся здесь.")
    }
    if (confirm) {
        Confirm(
            "Закрыть просроченные тендеры?",
            "Сервер рассчитает рейтинг и опубликует итоги по тендерам, у которых истёк срок приёма.",
            "Закрыть тендеры",
            onDismiss = { confirm = false },
        ) {
            confirm = false
            state.closeExpired(feedback)
        }
    }
}

@Composable
internal fun DetailScreen(state: ClientState, access: Access, user: User, id: String) {
    Reload(state)
    ReadView(id, state.revision, { state.api.tender(access, id) }) { tender ->
        val owner = user.id == tender.ownerId
        val admin = user.role == Role.ADMIN
        val activeUser = !admin && !user.blocked
        val accepting = tender.status == Status.OPEN && isBeforeDeadline(tender.deadline)
        StatusChip(tender.status)
        Heading(tender.title, tender.category.title)
        Panel {
            Text(tender.description)
            TenderMetrics(tender)
            Text(
                "Веса: цена ${tender.weights.price}%, срок ${tender.weights.delivery}%, гарантия ${tender.weights.warranty}%.",
                style = MaterialTheme.typography.bodyMedium,
            )
            tender.statusReason?.let { Text("Причина: $it", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (tender.resultsAvailable) {
            Button({ state.open(Screen.Rating(id)) }, enabled = !state.pending) { Text("Открыть рейтинг") }
        } else if (tender.status == Status.OPEN && !accepting) {
            Empty("Приём заявок завершён", "Рейтинг появится после закрытия тендера сервером.")
        } else if (tender.status == Status.OPEN && owner) {
            Text("Предложения участников будут видны после публикации рейтинга.")
        }
        if (!owner && !admin && tender.status in listOf(Status.OPEN, Status.COMPLETED, Status.FAILED, Status.CANCELLED)) {
            ReadView("bid-$id", state.revision, { state.api.ownBid(access, id) }) { own ->
                if (own != null) {
                    Panel {
                        Text("Ваша заявка", style = MaterialTheme.typography.titleMedium)
                        BidSummary(own)
                    }
                } else if (accepting && activeUser) {
                    Button({ state.open(Screen.Offer(BidDraft(tender))) }, enabled = !state.pending) { Text("Подать заявку") }
                }
            }
        }
        if (owner && activeUser) {
            if (tender.status == Status.ON_REVIEW || tender.status == Status.REJECTED) {
                OutlinedButton({ state.open(Screen.Editor(TenderDraft(tender))) }, enabled = !state.pending) {
                    Text("Редактировать условия")
                }
            }
            if (tender.status == Status.REJECTED) DecisionButton(state, tender, TenderAction.RESUBMIT)
            if (tender.status in listOf(Status.ON_REVIEW, Status.REJECTED) || (accepting && tender.activeBids == 0)) {
                DecisionButton(state, tender, TenderAction.CANCEL_OWNER)
            }
        }
        if (admin) {
            if (tender.status == Status.ON_REVIEW) {
                DecisionButton(state, tender, TenderAction.APPROVE)
                DecisionButton(state, tender, TenderAction.REJECT)
            }
            if (tender.status in listOf(Status.ON_REVIEW, Status.REJECTED) || accepting) {
                DecisionButton(state, tender, TenderAction.CANCEL_ADMIN)
            }
        }
    }
}

@Composable
private fun DecisionButton(state: ClientState, tender: Tender, action: TenderAction) {
    OutlinedButton({ state.open(Screen.Decision(tender, action)) }, enabled = !state.pending) { Text(action.title) }
}

@Composable
internal fun RatingScreen(state: ClientState, access: Access, id: String) {
    Heading("Итоги тендера")
    Reload(state)
    ReadView(id, state.revision, { state.api.results(access, id) }) { results ->
        Text(results.title, style = MaterialTheme.typography.titleLarge)
        StatusChip(results.status)
        if (results.rating.isEmpty()) Empty("Тендер не состоялся", "К моменту закрытия активных заявок не было.")
        for (entry in results.rating) {
            Panel {
                Text(
                    if (entry.place == 1) "1 место · Победитель" else "${entry.place} место",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(entry.participantName.ifBlank { "Участник" }, style = MaterialTheme.typography.titleLarge)
                Text("Балл ${entry.score.content}", style = MaterialTheme.typography.labelLarge)
                OfferTerms(entry.price.content, entry.deliveryDays, entry.warrantyMonths)
                entry.comment?.let { Text(it) }
            }
        }
    }
}

@Composable
internal fun OperationError(feedback: Feedback, check: () -> Unit, label: String = "Проверить на сервере") {
    val failure = feedback.failure ?: return
    if (failure.uncertain) {
        ErrorPanel(failure, label, check)
        TextButton(onClick = feedback::clear) { Text("Разрешить повтор после проверки") }
    } else {
        ErrorPanel(failure)
    }
}

@Composable
private fun Reload(state: ClientState) {
    TextButton(onClick = state::refresh, enabled = !state.pending, modifier = Modifier.padding(vertical = 1.dp)) {
        Text("Обновить")
    }
}

@Composable
internal fun Confirm(
    title: String,
    description: String,
    action: String,
    onDismiss: () -> Unit,
    confirmColors: ButtonColors = ButtonDefaults.buttonColors(),
    confirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(description) },
        dismissButton = { TextButton(onDismiss) { Text("Назад") } },
        confirmButton = { Button(confirm, colors = confirmColors) { Text(action) } },
    )
}

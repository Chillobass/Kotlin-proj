package tenderhub.client

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.JsonObject

@Composable
internal fun EditorScreen(state: ClientState, draft: TenderDraft) {
    val blocked = state.pending
    val error = draft.feedback
    Heading(
        if (draft.id == null) "Новый тендер" else "Редактирование тендера",
        "Опишите закупку и задайте правила оценки заявок.",
    )
    Panel {
        Text("Условия закупки", style = MaterialTheme.typography.titleLarge)
        Field(
            "Название",
            draft.title,
            {
                draft.title = it
                error.changed("title")
            },
            error = error.fields["title"],
            enabled = !blocked,
        )
        Field(
            "Описание",
            draft.description,
            {
                draft.description = it
                error.changed("description")
            },
            error = error.fields["description"],
            enabled = !blocked,
            multiline = true,
        )
        Choice("Категория", draft.category, Category.entries, Category::title, { draft.category = it }, enabled = !blocked)
        Field(
            "Максимальная цена",
            draft.price,
            {
                draft.price = it
                error.changed("maxPrice")
            },
            error = error.fields["maxPrice"],
            enabled = !blocked,
            keyboard = KeyboardType.Decimal,
        )
    }
    Panel {
        Text("Срок приёма заявок", style = MaterialTheme.typography.titleLarge)
        Field(
            "Дата · ГГГГ-ММ-ДД",
            draft.date,
            {
                draft.date = it
                error.changed("deadline")
            },
            error = error.fields["deadline"],
            enabled = !blocked,
        )
        Field(
            "Местное время · ЧЧ:ММ",
            draft.time,
            {
                draft.time = it
                error.changed("deadline")
            },
            enabled = !blocked,
        )
    }
    Panel {
        Text("Веса критериев", style = MaterialTheme.typography.titleLarge)
        Text("Распределите 100% между ценой, сроком и гарантией.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(
                "Цена, %",
                draft.priceWeight,
                {
                    draft.priceWeight = it
                    error.changed("weights")
                },
                modifier = Modifier.weight(1f),
                enabled = !blocked,
                keyboard = KeyboardType.Number,
            )
            Field(
                "Срок, %",
                draft.deliveryWeight,
                {
                    draft.deliveryWeight = it
                    error.changed("weights")
                },
                modifier = Modifier.weight(1f),
                enabled = !blocked,
                keyboard = KeyboardType.Number,
            )
            Field(
                "Гарантия, %",
                draft.warrantyWeight,
                {
                    draft.warrantyWeight = it
                    error.changed("weights")
                },
                modifier = Modifier.weight(1f),
                enabled = !blocked,
                keyboard = KeyboardType.Number,
            )
        }
        error.fields["weights"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    }
    OperationError(error, {
        val id = draft.id
        if (id == null) {
            state.setPage(Tab.TENDERS, 0)
            state.open(Screen.Home(Tab.TENDERS))
        } else {
            state.detail(id)
        }
    })
    Button(
        { state.save(draft) },
        modifier = Modifier.fillMaxWidth(),
        enabled = !blocked && error.failure?.uncertain != true,
    ) {
        Text(
            if (blocked) {
                "Сохраняем…"
            } else if (draft.id == null) {
                "Отправить на модерацию"
            } else {
                "Сохранить условия"
            },
        )
    }
}

@Composable
internal fun OfferScreen(state: ClientState, draft: BidDraft) {
    val disabled = state.pending
    val feedback = draft.feedback
    var confirmation by remember { mutableStateOf<JsonObject?>(null) }
    Heading("Заявка на участие", draft.tender.title)
    Panel {
        PriceMetric("Максимальная цена тендера", money(draft.tender.maxPrice.content))
        Field(
            "Ваша цена",
            draft.price,
            {
                draft.price = it
                feedback.changed("price")
            },
            error = feedback.fields["price"],
            enabled = !disabled,
            keyboard = KeyboardType.Decimal,
        )
        Field(
            "Срок выполнения, дни",
            draft.delivery,
            {
                draft.delivery = it
                feedback.changed("deliveryDays")
            },
            error = feedback.fields["deliveryDays"],
            enabled = !disabled,
            keyboard = KeyboardType.Number,
        )
        Field(
            "Гарантия, месяцы",
            draft.warranty,
            {
                draft.warranty = it
                feedback.changed("warrantyMonths")
            },
            error = feedback.fields["warrantyMonths"],
            hint = "Введите 0, если гарантии нет.",
            enabled = !disabled,
            keyboard = KeyboardType.Number,
        )
        Field(
            "Комментарий к предложению",
            draft.comment,
            {
                draft.comment = it
                feedback.changed("comment")
            },
            error = feedback.fields["comment"],
            enabled = !disabled,
            multiline = true,
        )
    }
    OperationError(feedback, { state.open(Screen.Home(Tab.BIDS)) }, "Открыть мои заявки")
    Button(
        { confirmation = draft.body() },
        modifier = Modifier.fillMaxWidth(),
        enabled = !disabled && feedback.failure?.uncertain != true,
    ) { Text(if (disabled) "Отправляем заявку…" else "Проверить и подать заявку") }
    val body = confirmation
    if (body != null) {
        Confirm(
            "Подать заявку?",
            "Цена ${money(draft.price.replace(',', '.'))}, срок ${draft.delivery} дн., гарантия ${draft.warranty} мес. " +
                "После подачи предложение окончательное.",
            "Подать заявку",
            onDismiss = { confirmation = null },
        ) {
            confirmation = null
            state.submit(draft, body)
        }
    }
}

@Composable
internal fun DecisionScreen(state: ClientState, decision: Screen.Decision) {
    val action = decision.action
    val feedback = decision.feedback
    Heading("${action.title}?", decision.tender.title)
    Panel {
        Text(
            when (action) {
                TenderAction.APPROVE -> "Тендер появится в каталоге и начнёт принимать заявки."
                TenderAction.REJECT -> "Владелец увидит причину, сможет исправить условия и отправить тендер повторно."
                TenderAction.CANCEL_OWNER -> "Тендер перейдёт в статус «Отменён». Отменённый тендер нельзя снова открыть."
                TenderAction.CANCEL_ADMIN -> "Тендер перейдёт в статус «Отменён». Владелец и активные участники получат уведомления."
                TenderAction.RESUBMIT -> "Текущие условия снова попадут в очередь модерации."
            },
        )
        if (action.requiresReason || action == TenderAction.CANCEL_OWNER) {
            Field(
                label = if (action.requiresReason) "Причина" else "Причина (необязательно)",
                value = decision.reason,
                onChange = {
                    decision.reason = it
                    feedback.changed("reason")
                },
                error = feedback.fields["reason"],
                enabled = !state.pending,
                multiline = true,
            )
        }
    }
    OperationError(feedback, { state.detail(decision.tender.id) })
    Button(
        { state.decide(decision) },
        modifier = Modifier.fillMaxWidth(),
        enabled = !state.pending && feedback.failure?.uncertain != true,
    ) { Text(if (state.pending) "Сохраняем решение…" else action.title) }
}

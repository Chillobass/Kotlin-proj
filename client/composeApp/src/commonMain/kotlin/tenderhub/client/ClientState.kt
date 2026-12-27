package tenderhub.client

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.time.Duration.Companion.days

internal class Feedback {
    var failure by mutableStateOf<ApiFailure?>(null)
        private set
    var fields by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    fun show(failure: ApiFailure) {
        this.failure = failure
        fields = failure.fields + when (failure.code) {
            "EMAIL_TAKEN" -> mapOf("email" to failure.message.orEmpty())
            "WEIGHTS_SUM_NOT_100" -> mapOf("weights" to failure.message.orEmpty())
            "DEADLINE_TOO_CLOSE", "DEADLINE_TOO_EARLY", "DEADLINE_TOO_LATE" ->
                mapOf("deadline" to failure.message.orEmpty())
            "PRICE_ABOVE_MAX" -> mapOf("price" to failure.message.orEmpty())
            else -> emptyMap()
        }
    }

    fun validate(errors: Map<String, String>): Boolean {
        fields = errors
        if (failure?.uncertain != true) failure = null
        return fields.isEmpty()
    }

    fun changed(name: String) {
        fields = fields - name
    }

    fun clear() {
        fields = emptyMap()
        failure = null
    }
}

internal class LoginDraft(defaultServer: String) {
    var server by mutableStateOf(defaultServer)
    var email by mutableStateOf("")
    var password by mutableStateOf("")
    var displayName by mutableStateOf("")
    var register by mutableStateOf(false)
    val feedback = Feedback()
}

internal class TenderDraft(tender: Tender?) {
    val id = tender?.id
    var title by mutableStateOf(tender?.title.orEmpty())
    var description by mutableStateOf(tender?.description.orEmpty())
    var category by mutableStateOf(tender?.category ?: Category.SUPPLIES)
    var price by mutableStateOf(tender?.maxPrice?.content.orEmpty())
    private val zone = TimeZone.currentSystemDefault()
    private val initial = (tender?.deadline?.let(Instant::parse) ?: (Clock.System.now() + 2.days))
        .toLocalDateTime(zone)
    var date by mutableStateOf(initial.date.toString())
    var time by mutableStateOf(initial.time.toString().take(5))
    private val originalDeadline = tender?.deadline
    var priceWeight by mutableStateOf(tender?.weights?.price?.toString() ?: "60")
    var deliveryWeight by mutableStateOf(tender?.weights?.delivery?.toString() ?: "30")
    var warrantyWeight by mutableStateOf(tender?.weights?.warranty?.toString() ?: "10")
    val feedback = Feedback()

    fun body(): JsonObject? {
        val deadline = runCatching {
            val parsed = LocalDateTime.parse("${date.trim()}T${time.trim()}").toInstant(zone)
            if (date == initial.date.toString() && time == initial.time.toString().take(5) && originalDeadline != null) {
                Instant.parse(originalDeadline)
            } else {
                parsed
            }
        }.getOrNull()
        val p = priceWeight.toIntOrNull()
        val d = deliveryWeight.toIntOrNull()
        val w = warrantyWeight.toIntOrNull()
        val errors = buildMap {
            if (title.trim().length !in 3..200) put("title", "От 3 до 200 символов.")
            if (description.trim().length !in 1..5000) put("description", "От 1 до 5000 символов.")
            if (cents(price) == null) put("maxPrice", "Укажите положительную цену до 15 цифр и двух знаков после запятой.")
            if (deadline == null || deadline <= Clock.System.now()) {
                put("deadline", "Введите будущую дату ГГГГ-ММ-ДД и время ЧЧ:ММ.")
            }
            if (p == null || d == null || w == null || listOf(p, d, w).any { it !in 0..100 } || p + d + w != 100) {
                put("weights", "Введите целые веса от 0 до 100. Их сумма должна равняться 100.")
            }
        }
        if (!feedback.validate(errors)) return null
        return buildJsonObject {
            put("title", title.trim())
            put("description", description.trim())
            put("category", category.name)
            put("maxPrice", decimal(price))
            put("deadline", checkNotNull(deadline).toString())
            put(
                "weights",
                buildJsonObject {
                    put("price", checkNotNull(p))
                    put("delivery", checkNotNull(d))
                    put("warranty", checkNotNull(w))
                },
            )
        }
    }
}

internal class BidDraft(val tender: Tender) {
    var price by mutableStateOf("")
    var delivery by mutableStateOf("")
    var warranty by mutableStateOf("0")
    var comment by mutableStateOf("")
    val feedback = Feedback()

    fun body(): JsonObject? {
        val cost = cents(price)
        val ceiling = cents(tender.maxPrice.content)
        val days = delivery.toIntOrNull()
        val months = warranty.toIntOrNull()
        val errors = buildMap {
            if (cost == null || (ceiling != null && cost > ceiling)) {
                put("price", "Укажите цену от 0,01 до ${money(tender.maxPrice.content)} с точностью до копеек.")
            }
            if (days == null || days !in 1..3650) put("deliveryDays", "От 1 до 3650 дней.")
            if (months == null || months !in 0..600) put("warrantyMonths", "От 0 до 600 месяцев.")
            if (comment.length > 2000) put("comment", "До 2000 символов.")
        }
        if (!feedback.validate(errors)) return null
        return buildJsonObject {
            put("price", decimal(price))
            put("deliveryDays", checkNotNull(days))
            put("warrantyMonths", checkNotNull(months))
            if (comment.isNotBlank()) put("comment", comment.trim())
        }
    }
}

internal enum class TenderAction(
    val title: String,
    val path: String,
    val admin: Boolean = false,
    val requiresReason: Boolean = false,
) {
    APPROVE("Опубликовать тендер", "approve", admin = true),
    REJECT("Отклонить тендер", "reject", admin = true, requiresReason = true),
    CANCEL_OWNER("Отменить тендер", "cancel"),
    CANCEL_ADMIN("Отменить тендер", "cancel", admin = true, requiresReason = true),
    RESUBMIT("Отправить на модерацию", "resubmit"),
}

internal sealed interface Screen {
    data class Home(val tab: Tab) : Screen
    data class Detail(val id: String) : Screen
    data class Rating(val id: String) : Screen
    class Editor(val draft: TenderDraft) : Screen
    class Offer(val draft: BidDraft) : Screen
    class Decision(val tender: Tender, val action: TenderAction) : Screen {
        var reason by mutableStateOf("")
        val feedback = Feedback()
    }
    data object Profile : Screen
}

internal class ClientState(defaultServer: String, val api: TenderApi) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val stack = mutableStateListOf<Screen>(Screen.Home(Tab.CATALOG))
    val screen: Screen get() = stack.last()
    val activeTab: Tab get() = (stack.first() as Screen.Home).tab
    val canGoBack: Boolean get() = stack.size > 1

    val login = LoginDraft(defaultServer)
    var access by mutableStateOf<Access?>(null)
        private set
    var user by mutableStateOf<User?>(null)
        private set
    var pending by mutableStateOf(false)
        private set
    var revision by mutableStateOf(0)
        private set
    var notice by mutableStateOf<String?>(null)
        private set

    var status by mutableStateOf(Status.OPEN)
    var searchDraft by mutableStateOf("")
    var search by mutableStateOf("")
    private val pages = mutableStateOf<Map<Tab, Int>>(emptyMap())

    fun page(tab: Tab) = pages.value[tab] ?: 0

    fun setPage(tab: Tab, page: Int) {
        pages.value = pages.value + (tab to page.coerceAtLeast(0))
    }

    fun open(screen: Screen) {
        if (!pending) stack.add(screen)
    }

    fun tab(tab: Tab) {
        if (!pending && screen != Screen.Home(tab)) resetNavigation(tab)
    }

    fun back() {
        if (!pending && canGoBack) stack.removeAt(stack.lastIndex)
    }

    fun detail(id: String) {
        open(Screen.Detail(id))
    }

    fun refresh() {
        revision++
    }

    fun dismissNotice() {
        notice = null
    }

    fun signIn() {
        if (pending) return
        val base = serverUrl(login.server)
        val email = login.email.trim().lowercase()
        val errors = buildMap {
            if (base == null) put("server", "Введите полный адрес, например http://192.168.1.5:8080.")
            if (!EMAIL.matches(email) || email.length > 254 || ':' in email) put("email", "Введите корректный email.")
            if (login.password.isBlank()) put("password", "Введите пароль.")
            if (login.register) {
                if (login.displayName.trim().length !in 1..100) put("displayName", "От 1 до 100 символов.")
                val password = login.password
                if (password.length < 8 ||
                    password.encodeToByteArray().size > 72 ||
                    password.none { it.isLetter() } ||
                    password.none { it.isDigit() }
                ) {
                    put("password", "От 8 символов и до 72 байт, с буквами и цифрами.")
                }
            }
        }
        if (!login.feedback.validate(errors)) return
        val credentials = Access(checkNotNull(base), email, login.password)
        if (login.register) {
            val name = login.displayName.trim()
            val password = login.password
            perform(login.feedback, { api.register(credentials, password, name) }) {
                login.register = false
                login.password = ""
                login.displayName = ""
                notice = "Аккаунт создан. Войдите с новым паролем."
            }
        } else {
            perform(login.feedback, { api.login(credentials) }) { profile ->
                user = profile
                access = credentials
                login.password = ""
                notice = null
                resetNavigation(Tab.CATALOG)
            }
        }
    }

    fun signOut() {
        if (pending) return
        access = null
        user = null
        login.password = ""
        login.feedback.clear()
        search = ""
        searchDraft = ""
        status = Status.OPEN
        pages.value = emptyMap()
        dismissNotice()
        resetNavigation(Tab.CATALOG)
    }

    fun save(draft: TenderDraft) {
        val session = access ?: return
        val body = draft.body() ?: return
        perform(draft.feedback, { api.saveTender(session, draft.id, body) }) { tender ->
            notice = if (draft.id == null) "Тендер отправлен на модерацию." else "Условия тендера сохранены."
            stack.removeAt(stack.lastIndex)
            if (draft.id == null) {
                resetNavigation(Tab.TENDERS)
                setPage(Tab.TENDERS, 0)
                stack.add(Screen.Detail(tender.id))
            }
            refresh()
        }
    }

    fun submit(draft: BidDraft, body: JsonObject) {
        val session = access ?: return
        perform(draft.feedback, { api.submitBid(session, draft.tender.id, body) }) {
            notice = "Сервер принял заявку. Она доступна в разделе «Мои заявки»."
            stack.removeAt(stack.lastIndex)
            refresh()
        }
    }

    fun decide(decision: Screen.Decision) {
        val session = access ?: return
        val reason = decision.reason.trim()
        val invalid = when {
            decision.action.requiresReason && reason.isBlank() -> "Укажите причину."
            reason.length > 1000 -> "До 1000 символов."
            else -> null
        }
        if (!decision.feedback.validate(invalid?.let { mapOf("reason" to it) }.orEmpty())) return
        perform(decision.feedback, { api.tenderAction(session, decision.tender.id, decision.action, reason) }) {
            notice = when (decision.action) {
                TenderAction.APPROVE -> "Тендер опубликован."
                TenderAction.REJECT -> "Тендер отклонён."
                TenderAction.CANCEL_OWNER, TenderAction.CANCEL_ADMIN -> "Тендер отменён."
                TenderAction.RESUBMIT -> "Тендер снова на модерации."
            }
            stack.removeAt(stack.lastIndex)
            refresh()
        }
    }

    fun closeExpired(feedback: Feedback) {
        val session = access ?: return
        perform(feedback, { api.closeExpired(session) }) {
            notice = if (it.closed == 0) "Просроченных тендеров для закрытия нет." else "Закрыто тендеров: ${it.closed}."
            refresh()
        }
    }

    fun markRead(feedback: Feedback, id: String?) {
        val session = access ?: return
        perform(feedback, {
            if (id == null) api.markAllRead(session) else api.markRead(session, id)
        }) {
            notice = "Отметка о прочтении сохранена."
            refresh()
        }
    }

    fun close() {
        scope.cancel()
        api.close()
    }

    private fun resetNavigation(tab: Tab) {
        stack.clear()
        stack.add(Screen.Home(tab))
    }

    private fun <T> perform(feedback: Feedback, request: suspend () -> T, success: (T) -> Unit) {
        if (pending) return
        feedback.clear()
        notice = null
        pending = true
        scope.launch {
            try {
                success(request())
            } catch (failure: ApiFailure) {
                feedback.show(failure)
            } finally {
                pending = false
            }
        }
    }

    private companion object {
        val EMAIL = Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")
    }
}

internal fun isBeforeDeadline(deadline: String): Boolean = runCatching { Clock.System.now() < Instant.parse(deadline) }.getOrDefault(false)

internal fun displayDate(value: String): String = runCatching {
    val time = Instant.parse(value).toLocalDateTime(TimeZone.currentSystemDefault())
    "${time.date} · ${time.time.toString().take(5)}"
}.getOrDefault(value)

private val MONEY = Regex("[0-9]{1,15}(\\.[0-9]{1,2})?")
private fun decimal(input: String) = input.trim().replace(',', '.')

private fun cents(input: String): Long? {
    val value = decimal(input)
    if (!MONEY.matches(value)) return null
    val whole = value.substringBefore('.').toLong()
    val fractional = value.substringAfter('.', "").padEnd(2, '0').toLong()
    return (whole * 100 + fractional).takeIf { it > 0 }
}

internal fun money(value: String): String {
    val whole = value.substringBefore('.')
    val formatted = whole.reversed().chunked(3).joinToString(" ").reversed()
    val fraction = value.substringAfter('.', "").trimEnd('0')
    return if (fraction.isEmpty()) "$formatted ₽" else "$formatted,$fraction ₽"
}

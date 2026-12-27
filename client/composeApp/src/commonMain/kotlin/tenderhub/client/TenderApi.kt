package tenderhub.client

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.accept
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.contentType
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

internal enum class Tab(val title: String) {
    CATALOG("Каталог"),
    TENDERS("Мои тендеры"),
    BIDS("Мои заявки"),
    REVIEW("Модерация"),
}

@Serializable
internal enum class Role { USER, ADMIN }

@Serializable
internal data class User(val id: String, val displayName: String, val email: String, val role: Role, val blocked: Boolean)

@Serializable
internal enum class Status(val title: String) {
    ON_REVIEW("На модерации"),
    REJECTED("Отклонён"),
    OPEN("Приём заявок"),
    CANCELLED("Отменён"),
    COMPLETED("Завершён"),
    FAILED("Не состоялся"),
}

@Serializable
internal enum class Category(val title: String) {
    IT("ИТ"),
    CONSTRUCTION("Строительство"),
    SUPPLIES("Поставки"),
    SERVICES("Услуги"),
    LOGISTICS("Логистика"),
    OTHER("Прочее"),
}

@Serializable
internal data class Weights(val price: Int, val delivery: Int, val warranty: Int)

@Serializable
internal data class Tender(
    val id: String,
    val ownerId: String,
    val title: String,
    val description: String,
    val category: Category,
    val maxPrice: JsonPrimitive,
    val deadline: String,
    val weights: Weights,
    val status: Status,
    val statusReason: String? = null,
    val activeBids: Int,
    val resultsAvailable: Boolean,
)

@Serializable
internal data class Bid(
    val tenderId: String,
    val tenderTitle: String,
    val tenderStatus: Status,
    val price: JsonPrimitive,
    val deliveryDays: Int,
    val warrantyMonths: Int,
    val comment: String? = null,
    val status: String,
    val place: Int? = null,
    val score: JsonPrimitive? = null,
)

@Serializable
internal data class RankingEntry(
    val place: Int,
    val score: JsonPrimitive,
    val participantName: String,
    val price: JsonPrimitive,
    val deliveryDays: Int,
    val warrantyMonths: Int,
    val comment: String? = null,
)

@Serializable
internal data class Results(val title: String, val status: Status, val rating: List<RankingEntry>)

@Serializable
internal data class Notice(
    val id: String,
    val type: String,
    val tenderId: String? = null,
    val message: String,
    val createdAt: String,
    val read: Boolean,
)

@Serializable
internal data class Page<T>(val items: List<T>, val page: Int, val totalPages: Int, val total: Long)

@Serializable
internal data class Closed(val closed: Int)

@Serializable
internal data class Marked(val marked: Int)

@Serializable
private data class UnreadCount(val unread: Long)

@Serializable
private data class Problem(
    val detail: String? = null,
    val code: String? = null,
    val errors: List<FieldIssue> = emptyList(),
)

@Serializable
private data class FieldIssue(val field: String, val message: String)

internal class ApiFailure(
    message: String,
    val code: String? = null,
    val fields: Map<String, String> = emptyMap(),
    val uncertain: Boolean = false,
) : Exception(message)

internal class Access(val baseUrl: String, val email: String, private val password: String) {
    @OptIn(ExperimentalEncodingApi::class)
    fun authorization(): String = "Basic " + Base64.encode("$email:$password".encodeToByteArray())
}

internal fun serverUrl(raw: String): String? {
    val value = raw.trim()
    if (!value.startsWith("http://") && !value.startsWith("https://")) return null
    val authority = value.substringAfter("://").substringBefore('/')
    if (authority.isBlank() || '@' in authority) return null
    val url = runCatching { Url(value) }.getOrNull() ?: return null
    if (url.protocol !in listOf(URLProtocol.HTTP, URLProtocol.HTTPS) ||
        url.host.isBlank() ||
        url.user != null ||
        url.password != null ||
        '?' in value ||
        '#' in value ||
        value.any { it.isWhitespace() }
    ) {
        return null
    }
    return value.trimEnd('/').removeSuffix("/api/v1")
}

internal class TenderApi(private val engine: HttpClientEngine) {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = HttpClient(engine) {
        expectSuccess = false
        followRedirects = false
        install(HttpTimeout) {
            connectTimeoutMillis = 5_000
            requestTimeoutMillis = 12_000
            socketTimeoutMillis = 12_000
        }
    }

    fun close() {
        client.close()
        engine.close()
    }

    suspend fun login(access: Access): User = get(access, "/users/me")

    suspend fun register(access: Access, password: String, displayName: String): User = request(
        access,
        "/auth/register",
        HttpMethod.Post,
        buildJsonObject {
            put("email", access.email)
            put("password", password)
            put("displayName", displayName)
        },
        authenticate = false,
    )

    suspend fun catalogue(access: Access, status: Status, query: String, page: Int): Page<Tender> = get(access, "/tenders", mapOf("status" to status.name, "q" to query, "page" to page))

    suspend fun mine(access: Access, page: Int): Page<Tender> = get(access, "/tenders/my", mapOf("page" to page))

    suspend fun review(access: Access, page: Int): Page<Tender> = get(access, "/admin/tenders/review-queue", mapOf("page" to page))

    suspend fun tender(access: Access, id: String): Tender = get(access, "/tenders/$id")

    suspend fun ownBid(access: Access, id: String): Bid? = try {
        get(access, "/tenders/$id/bids/my")
    } catch (e: ApiFailure) {
        if (e.code == "BID_NOT_FOUND") null else throw e
    }

    suspend fun results(access: Access, id: String): Results = get(access, "/tenders/$id/results")

    suspend fun bids(access: Access, page: Int): Page<Bid> = get(access, "/bids/my", mapOf("page" to page))

    suspend fun inbox(access: Access, unread: Boolean, page: Int): Page<Notice> = get(access, "/notifications", mapOf("unreadOnly" to unread, "page" to page))

    suspend fun unreadCount(access: Access): Long = get<UnreadCount>(access, "/notifications/unread-count").unread

    suspend fun markRead(access: Access, id: String): Notice = request(access, "/notifications/$id/read", HttpMethod.Post)

    suspend fun markAllRead(access: Access): Marked = request(access, "/notifications/read-all", HttpMethod.Post)

    suspend fun saveTender(access: Access, id: String?, draft: JsonObject): Tender = if (id == null) {
        request(access, "/tenders", HttpMethod.Post, draft)
    } else {
        request(access, "/tenders/$id", HttpMethod.Put, draft)
    }

    suspend fun tenderAction(access: Access, id: String, action: TenderAction, reason: String): Tender {
        val root = if (action.admin) "/admin/tenders" else "/tenders"
        val body = reason.takeIf { it.isNotBlank() }?.let { buildJsonObject { put("reason", it.trim()) } }
        return request(access, "$root/$id/${action.path}", HttpMethod.Post, body)
    }

    suspend fun submitBid(access: Access, id: String, draft: JsonObject): Bid = request(access, "/tenders/$id/bids", HttpMethod.Post, draft)

    suspend fun closeExpired(access: Access): Closed = request(access, "/admin/tenders/close-expired", HttpMethod.Post)

    private suspend inline fun <reified T> get(access: Access, path: String, query: Map<String, Any> = emptyMap()): T = request(access, path, HttpMethod.Get, query = query)

    private suspend inline fun <reified T> request(
        access: Access,
        path: String,
        verb: HttpMethod,
        body: JsonObject? = null,
        query: Map<String, Any> = emptyMap(),
        authenticate: Boolean = true,
    ): T {
        val write = verb != HttpMethod.Get
        val (status, responseText) = try {
            val response = client.request("${access.baseUrl}/api/v1$path") {
                method = verb
                accept(ContentType.Application.Json)
                if (authenticate) header(HttpHeaders.Authorization, access.authorization())
                for ((name, value) in query) parameter(name, value)
                if (body != null) {
                    contentType(ContentType.Application.Json)
                    setBody(body.toString())
                }
            }
            response.status.value to response.bodyAsText()
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpRequestTimeoutException) {
            throw ApiFailure("Сервер слишком долго отвечает.", uncertain = write)
        } catch (e: Exception) {
            throw ApiFailure("Связь с сервером недоступна. Проверьте адрес и подключение.", uncertain = write)
        }

        if (status !in 200..299) {
            val problem = runCatching { json.decodeFromString<Problem>(responseText) }.getOrNull()
            val message = when {
                status == 401 -> "Сервер отклонил учётные данные. Проверьте почту и пароль."
                status >= 500 -> "На сервере произошла ошибка. Попробуйте проверить состояние позже."
                status in 300..399 -> "Сервер перенаправил запрос. Укажите конечный адрес API."
                else -> problem?.detail ?: "Сервер отклонил запрос (HTTP $status)."
            }
            throw ApiFailure(
                message,
                problem?.code,
                problem?.errors.orEmpty().associate { it.field to it.message },
                uncertain = write && status >= 500,
            )
        }

        return try {
            json.decodeFromString<T>(responseText)
        } catch (e: SerializationException) {
            throw ApiFailure("Ответ сервера имеет неожиданный формат. Проверьте адрес и версию API.", uncertain = write)
        } catch (e: IllegalArgumentException) {
            throw ApiFailure("Сервер вернул неполные данные.", uncertain = write)
        }
    }
}

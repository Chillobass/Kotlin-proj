package tenderhub.app.notifications

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.context.SmartLifecycle
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.stereotype.Component
import tenderhub.common.TransactionRunner
import java.util.UUID
import java.util.concurrent.TimeUnit

@Component
@ConditionalOnProperty(prefix = "tenderhub.outbox", name = ["enabled"], matchIfMissing = true)
class OutboxRelay(
    private val jdbc: JdbcClient,
    private val tx: TransactionRunner,
    private val kafka: KafkaTemplate<String, ByteArray>,
    private val legacy: LegacyNotificationImport,
    @Value("\${tenderhub.notifications.topic}") private val topic: String,
) : SmartLifecycle {
    private val log = LoggerFactory.getLogger(javaClass)
    private var scope: CoroutineScope? = null

    override fun isRunning() = scope != null

    override fun start() {
        if (scope != null) return
        val worker = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope = worker
        worker.launch {
            while (isActive) {
                try {
                    legacy.enqueueNextPage()
                    var remaining = 20
                    while (isActive && remaining-- > 0 && publishNext()) {
                        // Each row has its own transaction so concurrent relays can make progress.
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    log.warn("Notification outbox cycle failed", e)
                }
                delay(500)
            }
        }
    }

    override fun stop() {
        val worker = scope ?: return
        scope = null
        worker.cancel()
        val job = worker.coroutineContext[kotlinx.coroutines.Job]!!
        runBlocking { withTimeoutOrNull(12_000) { job.join() } }
    }

    override fun getPhase(): Int = 0

    private fun publishNext(): Boolean = tx.inTransaction {
        val item = jdbc.sql(
            """
            SELECT id, payload, attempts FROM notification_outbox
            WHERE available_at <= now()
            ORDER BY available_at, created_at, id
            LIMIT 1 FOR UPDATE SKIP LOCKED
            """.trimIndent(),
        ).query { row, _ ->
            OutboxItem(row.getObject("id", UUID::class.java), row.getBytes("payload"), row.getInt("attempts"))
        }.optional().orElse(null) ?: return@inTransaction false
        try {
            kafka.send(topic, item.id.toString(), item.payload).get(6, TimeUnit.SECONDS)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw e
        } catch (e: Exception) {
            val retrySeconds = 1 shl item.attempts.coerceAtMost(6)
            jdbc.sql(
                """
                UPDATE notification_outbox
                SET attempts = attempts + 1, available_at = now() + :seconds * interval '1 second'
                WHERE id = :id
                """.trimIndent(),
            ).param("seconds", retrySeconds).param("id", item.id).update()
            log.warn("Kafka delivery failed for outbox item {}. Retry in {} seconds", item.id, retrySeconds, e)
            return@inTransaction true
        }
        jdbc.sql("DELETE FROM notification_outbox WHERE id = :id").param("id", item.id).update()
        true
    }

    private data class OutboxItem(val id: UUID, val payload: ByteArray, val attempts: Int)
}

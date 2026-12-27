package tenderhub.app.notifications

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Component
import tenderhub.common.TransactionRunner
import tenderhub.contracts.notifications.v1.Notice
import java.time.OffsetDateTime
import java.util.UUID

@Component
class LegacyNotificationImport(
    private val jdbc: JdbcClient,
    private val tx: TransactionRunner,
    private val outbox: NotificationOutbox,
) {
    fun enqueueNextPage() = tx.inTransaction {
        val cursor = jdbc.sql(
            "SELECT last_id FROM notification_import WHERE NOT completed FOR UPDATE",
        ).query { row, _ -> Cursor(row.getObject("last_id", UUID::class.java)) }.optional().orElse(null)
            ?: return@inTransaction
        val batch = jdbc.sql(
            """
            SELECT * FROM notifications
            WHERE CAST(:lastId AS uuid) IS NULL OR id > CAST(:lastId AS uuid)
            ORDER BY id LIMIT 100
            """.trimIndent(),
        ).param("lastId", cursor.lastId).query { row, _ ->
            Notice.newBuilder()
                .setId(row.getString("id"))
                .setRecipientId(row.getString("recipient_id"))
                .setType(row.getString("type"))
                .setMessage(row.getString("message"))
                .setCreatedAt(row.getObject("created_at", OffsetDateTime::class.java).toInstant().toString())
                .apply {
                    row.getString("tender_id")?.let(::setTenderId)
                    row.getObject("read_at", OffsetDateTime::class.java)?.let { setReadAt(it.toInstant().toString()) }
                }.build()
        }.list()
        outbox.enqueue(batch)
        jdbc.sql("UPDATE notification_import SET last_id = :lastId, completed = :done")
            .param("lastId", batch.lastOrNull()?.let { UUID.fromString(it.id) } ?: cursor.lastId)
            .param("done", batch.size < 100)
            .update()
        Unit
    }

    private data class Cursor(val lastId: UUID?)
}

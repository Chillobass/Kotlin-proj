package tenderhub.app.notifications

import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Component
import tenderhub.contracts.notifications.v1.Notice
import tenderhub.contracts.notifications.v1.NotificationBatch
import java.util.UUID

@Component
class NotificationOutbox(private val jdbc: JdbcClient) {
    fun enqueue(notices: List<Notice>) {
        notices.chunked(100).forEach(::enqueueBatch)
    }

    private fun enqueueBatch(notices: List<Notice>) {
        jdbc.sql("INSERT INTO notification_outbox (id, payload) VALUES (:id, :payload)")
            .param("id", UUID.randomUUID())
            .param("payload", NotificationBatch.newBuilder().addAllNotices(notices).build().toByteArray())
            .update()
    }
}

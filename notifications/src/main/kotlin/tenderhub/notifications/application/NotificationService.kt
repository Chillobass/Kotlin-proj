package tenderhub.notifications.application

import tenderhub.common.NotFoundException
import tenderhub.common.Page
import tenderhub.common.PageRequest
import tenderhub.common.TransactionRunner
import tenderhub.notifications.domain.Notification
import java.time.Clock
import java.util.UUID

interface NotificationRepository {
    fun insertAll(notifications: List<Notification>)

    fun update(notification: Notification)

    fun findById(id: UUID): Notification?

    fun findByRecipient(recipientId: UUID, unreadOnly: Boolean, page: PageRequest): Page<Notification>

    fun countUnread(recipientId: UUID): Long

    fun markAllRead(recipientId: UUID, now: java.time.Instant): Int
}

class NotificationService(
    private val notifications: NotificationRepository,
    private val tx: TransactionRunner,
    private val clock: Clock,
) {

    fun deliver(batch: List<Notification>) = tx.inTransaction { notifications.insertAll(batch) }

    fun list(recipientId: UUID, unreadOnly: Boolean, page: PageRequest): Page<Notification> = tx.readOnly { notifications.findByRecipient(recipientId, unreadOnly, page) }

    fun unreadCount(recipientId: UUID): Long = tx.readOnly { notifications.countUnread(recipientId) }

    fun markRead(recipientId: UUID, id: UUID): Notification = tx.inTransaction {
        val notification = notifications.findById(id)?.takeIf { it.recipientId == recipientId }
            ?: throw NotFoundException("NOTIFICATION_NOT_FOUND", "Уведомление $id не найдено")
        notification.markRead(clock.instant())
        notifications.update(notification)
        notification
    }

    fun markAllRead(recipientId: UUID): Int = tx.inTransaction { notifications.markAllRead(recipientId, clock.instant()) }
}

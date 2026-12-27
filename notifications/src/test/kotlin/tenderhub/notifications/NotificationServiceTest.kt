package tenderhub.notifications

import io.grpc.ManagedChannelBuilder
import io.grpc.ServerBuilder
import io.grpc.Status
import io.grpc.StatusRuntimeException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import tenderhub.common.InPlaceTransactionRunner
import tenderhub.common.MutableClock
import tenderhub.common.Page
import tenderhub.common.PageRequest
import tenderhub.contracts.notifications.v1.ListNotificationsRequest
import tenderhub.contracts.notifications.v1.MarkReadRequest
import tenderhub.contracts.notifications.v1.NotificationsGrpc
import tenderhub.notifications.adapter.grpc.NotificationGrpcEndpoint
import tenderhub.notifications.application.NotificationRepository
import tenderhub.notifications.application.NotificationService
import tenderhub.notifications.domain.Notification
import tenderhub.notifications.domain.NotificationType
import java.time.Instant
import java.util.UUID
import java.util.concurrent.TimeUnit

class NotificationServiceTest {
    private val clock = MutableClock()
    private val repo = InMemoryNotificationRepository()
    private val service = NotificationService(repo, InPlaceTransactionRunner, clock)
    private val recipient = UUID.randomUUID()
    private val notice = Notification.create(recipient, NotificationType.BID_RESULT, UUID.randomUUID(), "Результат", clock.instant())

    @Test
    fun `a delivered notification can be read through grpc only by its recipient`() {
        service.deliver(listOf(notice))
        val server = ServerBuilder.forPort(0).addService(NotificationGrpcEndpoint(service)).build().start()
        val channel = ManagedChannelBuilder.forAddress("localhost", server.port).usePlaintext().build()
        try {
            val stub = NotificationsGrpc.newBlockingStub(channel)
            val listing = ListNotificationsRequest.newBuilder()
                .setRecipientId(recipient.toString()).setUnreadOnly(true).setSize(20).build()
            val response = stub.withDeadlineAfter(2, TimeUnit.SECONDS).listNotifications(listing)
            assertEquals(1L, response.total)
            assertEquals(notice.tenderId.toString(), response.getItems(0).tenderId)
            assertFalse(response.getItems(0).hasReadAt())

            val mark = MarkReadRequest.newBuilder().setNoticeId(notice.id.toString())
            val failure = assertThrows<StatusRuntimeException> {
                stub.withDeadlineAfter(2, TimeUnit.SECONDS).markRead(mark.setRecipientId(UUID.randomUUID().toString()).build())
            }
            assertEquals(Status.Code.NOT_FOUND, failure.status.code)
            assertTrue(stub.withDeadlineAfter(2, TimeUnit.SECONDS).markRead(mark.setRecipientId(recipient.toString()).build()).hasReadAt())
            assertEquals(0L, stub.withDeadlineAfter(2, TimeUnit.SECONDS).listNotifications(listing).total)
        } finally {
            channel.shutdownNow()
            server.shutdownNow()
        }
    }

    @Test
    fun `redelivery keeps the original read status`() {
        val replay = Notification(notice.id, recipient, notice.type, notice.tenderId, notice.message, notice.createdAt, null)
        service.deliver(listOf(notice))
        service.markRead(recipient, notice.id)
        service.deliver(listOf(replay))
        assertEquals(1, repo.rows.size)
        assertTrue(repo.rows.getValue(notice.id).isRead)
    }
}

class InMemoryNotificationRepository : NotificationRepository {
    val rows = linkedMapOf<UUID, Notification>()

    override fun insertAll(notifications: List<Notification>) {
        notifications.forEach { rows.putIfAbsent(it.id, it) }
    }

    override fun update(notification: Notification) {
        rows[notification.id] = notification
    }

    override fun findById(id: UUID) = rows[id]

    override fun findByRecipient(recipientId: UUID, unreadOnly: Boolean, page: PageRequest): Page<Notification> {
        val found = rows.values.filter { it.recipientId == recipientId && (!unreadOnly || !it.isRead) }
        return Page.of(found, page, found.size.toLong())
    }

    override fun countUnread(recipientId: UUID) = rows.values.count { it.recipientId == recipientId && !it.isRead }.toLong()

    override fun markAllRead(recipientId: UUID, now: Instant): Int {
        val unread = rows.values.filter { it.recipientId == recipientId && !it.isRead }
        unread.forEach { it.markRead(now) }
        return unread.size
    }
}

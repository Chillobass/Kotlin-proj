package tenderhub.app.notifications

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import tenderhub.common.Actor
import tenderhub.common.Page
import tenderhub.common.PageRequest
import tenderhub.contracts.notifications.v1.ListNotificationsRequest
import tenderhub.contracts.notifications.v1.MarkReadRequest
import tenderhub.contracts.notifications.v1.Notice
import tenderhub.contracts.notifications.v1.RecipientRequest
import java.time.Instant
import java.util.UUID

data class NotificationResponse(
    val id: UUID,
    val type: String,
    val tenderId: UUID?,
    val message: String,
    val createdAt: Instant,
    val read: Boolean,
)

data class UnreadCountResponse(val unread: Long)

data class MarkedReadResponse(val marked: Int)

@RestController
@RequestMapping("/api/v1/notifications")
class NotificationController(private val notifications: NotificationClient) {
    @GetMapping
    fun list(
        actor: Actor,
        @RequestParam(defaultValue = "false") unreadOnly: Boolean,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
    ): Page<NotificationResponse> {
        val requestedPage = PageRequest(page, size)
        val reply = notifications.call {
            it.listNotifications(
                ListNotificationsRequest.newBuilder().setRecipientId(actor.userId.toString())
                    .setUnreadOnly(unreadOnly).setPage(page).setSize(size).build(),
            )
        }
        return Page.of(reply.itemsList.map(Notice::toResponse), requestedPage, reply.total)
    }

    @GetMapping("/unread-count")
    fun unreadCount(actor: Actor) = UnreadCountResponse(notifications.call { it.countUnread(actor.recipient()) }.unread)

    @PostMapping("/{id}/read")
    fun markRead(actor: Actor, @PathVariable id: UUID): NotificationResponse = notifications.call {
        it.markRead(MarkReadRequest.newBuilder().setRecipientId(actor.userId.toString()).setNoticeId(id.toString()).build())
    }.toResponse()

    @PostMapping("/read-all")
    fun markAllRead(actor: Actor) = MarkedReadResponse(notifications.call { it.markAllRead(actor.recipient()) }.marked)
}

private fun Actor.recipient() = RecipientRequest.newBuilder().setRecipientId(userId.toString()).build()

private fun Notice.toResponse() = NotificationResponse(
    id = UUID.fromString(id),
    type = type,
    tenderId = if (hasTenderId()) UUID.fromString(tenderId) else null,
    message = message,
    createdAt = Instant.parse(createdAt),
    read = hasReadAt(),
)

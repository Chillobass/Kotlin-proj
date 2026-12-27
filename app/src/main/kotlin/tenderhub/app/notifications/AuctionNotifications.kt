package tenderhub.app.notifications

import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import tenderhub.bidding.api.BidderDirectory
import tenderhub.bidding.api.TenderResultsPublished
import tenderhub.contracts.notifications.v1.Notice
import tenderhub.tenders.api.TenderApproved
import tenderhub.tenders.api.TenderCancelled
import tenderhub.tenders.api.TenderRejected
import tenderhub.tenders.api.TenderSubmitted
import tenderhub.tenders.domain.TenderStatus
import tenderhub.users.api.UserDirectory
import java.time.Clock
import java.util.UUID

@Component
class AuctionNotifications(
    private val users: UserDirectory,
    private val bidders: BidderDirectory,
    private val outbox: NotificationOutbox,
    private val clock: Clock,
) {
    private enum class Type {
        TENDER_SUBMITTED_FOR_REVIEW,
        TENDER_APPROVED,
        TENDER_REJECTED,
        TENDER_CANCELLED,
        TENDER_FAILED,
        TENDER_COMPLETED,
        BID_RESULT,
    }

    @EventListener
    fun onTenderSubmitted(event: TenderSubmitted) = send(
        users.adminIds(),
        Type.TENDER_SUBMITTED_FOR_REVIEW,
        event.tenderId,
        "Новый тендер на модерации: «${event.title}»",
    )

    @EventListener
    fun onTenderApproved(event: TenderApproved) = send(
        listOf(event.ownerId),
        Type.TENDER_APPROVED,
        event.tenderId,
        "Тендер «${event.title}» одобрен и опубликован. Приём заявок до ${event.deadline}",
    )

    @EventListener
    fun onTenderRejected(event: TenderRejected) = send(
        listOf(event.ownerId),
        Type.TENDER_REJECTED,
        event.tenderId,
        "Тендер «${event.title}» отклонён модератором. Причина: ${event.reason}",
    )

    @EventListener
    fun onTenderCancelled(event: TenderCancelled) {
        val message = "Тендер «${event.title}» отменён. Причина: ${event.reason}"
        val recipients = bidders.activeParticipantIds(event.tenderId) + if (event.byAdmin) listOf(event.ownerId) else emptyList()
        send(recipients, Type.TENDER_CANCELLED, event.tenderId, message)
    }

    @EventListener
    fun onResultsPublished(event: TenderResultsPublished) {
        if (event.status == TenderStatus.FAILED) {
            send(
                listOf(event.ownerId),
                Type.TENDER_FAILED,
                event.tenderId,
                "Тендер «${event.title}» завершён без заявок и признан несостоявшимся",
            )
            return
        }
        send(
            listOf(event.ownerId),
            Type.TENDER_COMPLETED,
            event.tenderId,
            "Тендер «${event.title}» завершён, получено заявок: ${event.standings.size}. Рейтинг опубликован",
        )
        val total = event.standings.size
        val perParticipant = event.standings.map { standing ->
            val text = if (standing.place == 1) {
                "Ваша заявка победила в тендере «${event.title}» (балл ${standing.score})"
            } else {
                "Тендер «${event.title}» завершён: ваша заявка на ${standing.place}-м месте из $total (балл ${standing.score})"
            }
            notice(standing.participantId, Type.BID_RESULT, event.tenderId, text)
        }
        outbox.enqueue(perParticipant)
    }

    private fun send(recipients: Collection<UUID>, type: Type, tenderId: UUID, message: String) {
        outbox.enqueue(recipients.distinct().map { notice(it, type, tenderId, message) })
    }

    private fun notice(recipientId: UUID, type: Type, tenderId: UUID, message: String): Notice = Notice.newBuilder()
        .setId(UUID.randomUUID().toString())
        .setRecipientId(recipientId.toString())
        .setType(type.name)
        .setTenderId(tenderId.toString())
        .setMessage(message)
        .setCreatedAt(clock.instant().toString())
        .build()
}

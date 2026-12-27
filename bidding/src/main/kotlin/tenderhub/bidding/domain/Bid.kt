package tenderhub.bidding.domain

import tenderhub.common.ConflictException
import java.time.Instant
import java.util.UUID

enum class BidStatus { ACTIVE, WITHDRAWN }

class Bid private constructor(
    val id: UUID,
    val tenderId: UUID,
    val participantId: UUID,
    val offer: BidOffer,
    status: BidStatus,
    val submittedAt: Instant,
    val createdAt: Instant,
    result: BidResult?,
    version: Long,
) {
    var status: BidStatus = status
        private set
    var result: BidResult? = result
        private set
    var version: Long = version
        private set

    val isActive: Boolean get() = status == BidStatus.ACTIVE

    fun withdraw() {
        requireActive()
        status = BidStatus.WITHDRAWN
    }

    fun assignResult(result: BidResult) {
        requireActive()
        if (this.result != null) throw ConflictException("RESULT_ALREADY_FIXED", "Результат заявки уже зафиксирован")
        this.result = result
    }

    internal fun incrementVersion() {
        version++
    }

    private fun requireActive() {
        if (!isActive) throw ConflictException("BID_WITHDRAWN", "Заявка отозвана")
    }

    companion object {
        fun place(id: UUID, tenderId: UUID, participantId: UUID, offer: BidOffer, now: Instant) = Bid(id, tenderId, participantId, offer, BidStatus.ACTIVE, now, now, null, 0)

        fun restore(
            id: UUID,
            tenderId: UUID,
            participantId: UUID,
            offer: BidOffer,
            status: BidStatus,
            submittedAt: Instant,
            createdAt: Instant,
            result: BidResult?,
            version: Long,
        ) = Bid(id, tenderId, participantId, offer, status, submittedAt, createdAt, result, version)
    }
}

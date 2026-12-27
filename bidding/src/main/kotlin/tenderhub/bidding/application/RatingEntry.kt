package tenderhub.bidding.application

import tenderhub.bidding.domain.BidOffer
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class RatingEntry(
    val place: Int,
    val score: BigDecimal,
    val bidId: UUID,
    val participantId: UUID,
    val participantName: String,
    val offer: BidOffer,
    val submittedAt: Instant,
)

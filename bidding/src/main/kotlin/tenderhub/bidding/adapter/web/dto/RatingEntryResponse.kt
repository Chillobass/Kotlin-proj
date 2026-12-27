package tenderhub.bidding.adapter.web.dto

import tenderhub.bidding.application.RatingEntry
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class RatingEntryResponse(
    val place: Int,
    val score: BigDecimal,
    val bidId: UUID,
    val participantId: UUID,
    val participantName: String,
    val price: BigDecimal,
    val deliveryDays: Int,
    val warrantyMonths: Int,
    val comment: String?,
    val submittedAt: Instant,
) {
    companion object {
        fun from(entry: RatingEntry) = RatingEntryResponse(
            place = entry.place,
            score = entry.score,
            bidId = entry.bidId,
            participantId = entry.participantId,
            participantName = entry.participantName,
            price = entry.offer.price,
            deliveryDays = entry.offer.deliveryDays,
            warrantyMonths = entry.offer.warrantyMonths,
            comment = entry.offer.comment,
            submittedAt = entry.submittedAt,
        )
    }
}

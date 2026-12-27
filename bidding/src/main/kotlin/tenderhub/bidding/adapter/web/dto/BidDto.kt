package tenderhub.bidding.adapter.web.dto

import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
import tenderhub.bidding.application.BidView
import tenderhub.bidding.domain.BidOffer
import tenderhub.bidding.domain.BidStatus
import tenderhub.tenders.domain.TenderStatus
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class BidRequest(
    @field:DecimalMin(value = "0", inclusive = false) val price: BigDecimal,
    @field:Min(1) val deliveryDays: Int,
    @field:Min(0) val warrantyMonths: Int,
    @field:Size(max = 2000) val comment: String? = null,
) {
    fun toOffer() = BidOffer(price, deliveryDays, warrantyMonths, comment?.trim()?.takeIf { it.isNotEmpty() })
}

data class BidResponse(
    val id: UUID,
    val tenderId: UUID,
    val tenderTitle: String,
    val tenderStatus: TenderStatus,
    val price: BigDecimal,
    val deliveryDays: Int,
    val warrantyMonths: Int,
    val comment: String?,
    val status: BidStatus,
    val submittedAt: Instant,
    val createdAt: Instant,
    val place: Int?,
    val score: BigDecimal?,
) {
    companion object {
        fun from(view: BidView): BidResponse {
            val bid = view.bid
            return BidResponse(
                id = bid.id,
                tenderId = bid.tenderId,
                tenderTitle = view.tenderTitle,
                tenderStatus = view.tenderStatus,
                price = bid.offer.price,
                deliveryDays = bid.offer.deliveryDays,
                warrantyMonths = bid.offer.warrantyMonths,
                comment = bid.offer.comment,
                status = bid.status,
                submittedAt = bid.submittedAt,
                createdAt = bid.createdAt,
                place = bid.result?.place,
                score = bid.result?.score,
            )
        }
    }
}

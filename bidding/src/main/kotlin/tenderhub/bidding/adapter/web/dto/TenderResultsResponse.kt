package tenderhub.bidding.adapter.web.dto

import tenderhub.bidding.application.TenderResults
import tenderhub.tenders.domain.TenderStatus
import java.util.UUID

data class TenderResultsResponse(
    val tenderId: UUID,
    val title: String,
    val status: TenderStatus,
    val winner: RatingEntryResponse?,
    val rating: List<RatingEntryResponse>,
) {
    companion object {
        fun from(results: TenderResults): TenderResultsResponse {
            val rating = results.rating.map(RatingEntryResponse::from)
            return TenderResultsResponse(results.tenderId, results.title, results.status, rating.firstOrNull(), rating)
        }
    }
}

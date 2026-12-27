package tenderhub.bidding.application

import tenderhub.tenders.domain.TenderStatus
import java.util.UUID

data class TenderResults(
    val tenderId: UUID,
    val title: String,
    val status: TenderStatus,
    val rating: List<RatingEntry>,
) {
    val winner: RatingEntry? get() = rating.firstOrNull()
}

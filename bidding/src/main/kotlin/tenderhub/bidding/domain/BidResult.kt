package tenderhub.bidding.domain

import java.math.BigDecimal

data class BidResult(val place: Int, val score: BigDecimal)

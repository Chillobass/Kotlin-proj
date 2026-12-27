package tenderhub.bidding.domain

import tenderhub.common.validate
import java.math.BigDecimal

data class BidOffer(
    val price: BigDecimal,
    val deliveryDays: Int,
    val warrantyMonths: Int,
    val comment: String?,
) {
    init {
        validate(price.signum() > 0, "price", "INVALID_PRICE") { "Цена должна быть больше нуля" }
        validate(price.scale() <= 2, "price", "INVALID_PRICE") { "Цена указывается с точностью до копеек" }
        validate(deliveryDays in 1..MAX_DELIVERY_DAYS, "deliveryDays", "INVALID_DELIVERY_DAYS") {
            "Срок выполнения — от 1 до $MAX_DELIVERY_DAYS дней"
        }
        validate(warrantyMonths in 0..MAX_WARRANTY_MONTHS, "warrantyMonths", "INVALID_WARRANTY") {
            "Гарантия — от 0 до $MAX_WARRANTY_MONTHS месяцев"
        }
        validate(comment == null || comment.length <= 2000, "comment", "COMMENT_TOO_LONG") {
            "Комментарий не длиннее 2000 символов"
        }
    }

    companion object {
        const val MAX_DELIVERY_DAYS = 3650
        const val MAX_WARRANTY_MONTHS = 600
    }
}

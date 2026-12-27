package tenderhub.bidding.adapter.web

import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import tenderhub.bidding.adapter.web.dto.ClosingRunResponse
import tenderhub.bidding.application.TenderClosingService
import tenderhub.common.Actor

@RestController
@RequestMapping("/api/v1/admin/tenders")
class ClosingAdminController(private val closingService: TenderClosingService) {
    @PostMapping("/close-expired")
    fun closeExpired(actor: Actor): ClosingRunResponse = ClosingRunResponse(closingService.closeExpired(actor))
}

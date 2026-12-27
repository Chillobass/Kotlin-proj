package tenderhub.bidding.adapter.web

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import tenderhub.bidding.adapter.web.dto.BidRequest
import tenderhub.bidding.adapter.web.dto.BidResponse
import tenderhub.bidding.adapter.web.dto.TenderResultsResponse
import tenderhub.bidding.application.BidService
import tenderhub.bidding.application.ResultsService
import tenderhub.common.Actor
import tenderhub.common.Page
import tenderhub.common.PageRequest
import java.util.UUID

@RestController
@RequestMapping("/api/v1")
class BidController(
    private val bidService: BidService,
    private val resultsService: ResultsService,
) {
    @PostMapping("/tenders/{tenderId}/bids")
    @ResponseStatus(HttpStatus.CREATED)
    fun submit(actor: Actor, @PathVariable tenderId: UUID, @Valid @RequestBody request: BidRequest): BidResponse = BidResponse.from(bidService.submit(actor, tenderId, request.toOffer()))

    @GetMapping("/tenders/{tenderId}/bids/my")
    fun myBidForTender(actor: Actor, @PathVariable tenderId: UUID): BidResponse = BidResponse.from(bidService.myBidForTender(actor, tenderId))

    @GetMapping("/tenders/{tenderId}/results")
    fun results(actor: Actor, @PathVariable tenderId: UUID): TenderResultsResponse = TenderResultsResponse.from(resultsService.results(actor, tenderId))

    @GetMapping("/bids/my")
    fun myBids(
        actor: Actor,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int,
    ): Page<BidResponse> = bidService.myBids(actor, PageRequest(page, size)).map(BidResponse::from)
}

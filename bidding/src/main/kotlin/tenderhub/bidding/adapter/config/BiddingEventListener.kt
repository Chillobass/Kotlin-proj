package tenderhub.bidding.adapter.config

import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import tenderhub.bidding.application.BidService
import tenderhub.users.api.UserBlocked

@Component
class BiddingEventListener(private val bidService: BidService) {
    @EventListener
    fun onUserBlocked(event: UserBlocked) {
        bidService.withdrawAllOfBlockedParticipant(event.userId)
    }
}

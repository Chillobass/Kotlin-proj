package tenderhub.bidding.adapter.config

import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import tenderhub.bidding.application.TenderClosingService

@Component
@ConditionalOnProperty(prefix = "tenderhub.closing", name = ["enabled"], havingValue = "true", matchIfMissing = true)
class TenderClosingScheduler(private val closingService: TenderClosingService) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Scheduled(
        fixedDelayString = "\${tenderhub.closing.poll-interval-ms:10000}",
        initialDelayString = "\${tenderhub.closing.poll-interval-ms:10000}",
    )
    fun run() {
        try {
            val closed = closingService.closeExpired()
            if (closed > 0) log.info("Closing job: {} tender(s) closed", closed)
        } catch (e: Exception) {
            log.error("Closing job failed", e)
        }
    }
}

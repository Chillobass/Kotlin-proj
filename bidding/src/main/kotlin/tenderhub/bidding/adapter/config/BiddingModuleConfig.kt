package tenderhub.bidding.adapter.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import tenderhub.bidding.application.BidQueries
import tenderhub.bidding.application.BidRepository
import tenderhub.bidding.application.BidService
import tenderhub.bidding.application.ResultsService
import tenderhub.bidding.application.TenderClosingService
import tenderhub.common.EventPublisher
import tenderhub.common.TransactionRunner
import tenderhub.tenders.api.TenderCatalog
import tenderhub.users.api.UserDirectory
import java.time.Clock

@ConfigurationProperties("tenderhub.closing")
data class ClosingProperties(
    val enabled: Boolean = true,
    val pollIntervalMs: Long = 10_000,
    val batchSize: Int = 100,
)

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ClosingProperties::class)
class BiddingModuleConfig {
    @Bean
    fun bidQueries(bids: BidRepository, tx: TransactionRunner) = BidQueries(bids, tx)

    @Bean
    fun bidService(bids: BidRepository, tenders: TenderCatalog, tx: TransactionRunner, clock: Clock) = BidService(bids, tenders, tx, clock)

    @Bean
    fun resultsService(bids: BidRepository, tenders: TenderCatalog, users: UserDirectory, tx: TransactionRunner) = ResultsService(bids, tenders, users, tx)

    @Bean
    fun tenderClosingService(
        bids: BidRepository,
        tenders: TenderCatalog,
        tx: TransactionRunner,
        events: EventPublisher,
        clock: Clock,
        properties: ClosingProperties,
    ) = TenderClosingService(bids, tenders, tx, events, clock, properties.batchSize)
}

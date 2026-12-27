package tenderhub.app.infrastructure

import org.springframework.context.ApplicationEventPublisher
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.transaction.PlatformTransactionManager
import tenderhub.common.EventPublisher
import tenderhub.common.TransactionRunner
import java.time.Clock

@Configuration(proxyBeanMethods = false)
class PlatformConfig {
    @Bean
    fun clock(): Clock = Clock.systemUTC()

    @Bean
    fun transactionRunner(transactionManager: PlatformTransactionManager): TransactionRunner = SpringTransactionRunner(transactionManager)

    @Bean
    fun eventPublisher(publisher: ApplicationEventPublisher): EventPublisher = SpringEventPublisher(publisher)
}

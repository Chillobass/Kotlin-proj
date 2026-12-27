package tenderhub.notifications.adapter.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import tenderhub.common.TransactionRunner
import tenderhub.notifications.application.NotificationRepository
import tenderhub.notifications.application.NotificationService
import java.time.Clock

@Configuration(proxyBeanMethods = false)
class NotificationsModuleConfig {
    @Bean
    fun notificationService(repository: NotificationRepository, manager: PlatformTransactionManager): NotificationService {
        val writes = TransactionTemplate(manager)
        val reads = TransactionTemplate(manager).apply { isReadOnly = true }
        val transactions = object : TransactionRunner {
            @Suppress("UNCHECKED_CAST")
            override fun <T> inTransaction(block: () -> T): T = writes.execute { block() } as T

            @Suppress("UNCHECKED_CAST")
            override fun <T> readOnly(block: () -> T): T = reads.execute { block() } as T
        }
        return NotificationService(repository, transactions, Clock.systemUTC())
    }
}

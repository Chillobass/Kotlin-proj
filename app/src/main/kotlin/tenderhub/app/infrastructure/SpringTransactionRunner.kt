package tenderhub.app.infrastructure

import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import tenderhub.common.TransactionRunner

class SpringTransactionRunner(transactionManager: PlatformTransactionManager) : TransactionRunner {
    private val readWrite = TransactionTemplate(transactionManager)
    private val readOnlyTemplate = TransactionTemplate(transactionManager).apply { isReadOnly = true }

    @Suppress("UNCHECKED_CAST")
    override fun <T> inTransaction(block: () -> T): T = readWrite.execute { block() } as T

    @Suppress("UNCHECKED_CAST")
    override fun <T> readOnly(block: () -> T): T = readOnlyTemplate.execute { block() } as T
}

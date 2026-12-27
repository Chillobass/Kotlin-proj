package tenderhub.app.notifications

import io.grpc.ManagedChannel
import io.grpc.ManagedChannelBuilder
import io.grpc.Status
import io.grpc.StatusRuntimeException
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import tenderhub.common.NotFoundException
import tenderhub.contracts.notifications.v1.NotificationsGrpc
import java.util.concurrent.TimeUnit

@Component
class NotificationClient(
    @Value("\${tenderhub.notifications.grpc-host}") host: String,
    @Value("\${tenderhub.notifications.grpc-port}") port: Int,
    @Value("\${tenderhub.notifications.grpc-timeout-ms}") private val timeoutMs: Long,
) : AutoCloseable {
    private val channel: ManagedChannel =
        ManagedChannelBuilder.forAddress(host, port).usePlaintext()
            .defaultServiceConfig(
                mapOf(
                    "methodConfig" to listOf(
                        mapOf(
                            "name" to listOf("ListNotifications", "CountUnread").map {
                                mapOf("service" to NotificationsGrpc.SERVICE_NAME, "method" to it)
                            },
                            "retryPolicy" to mapOf(
                                "maxAttempts" to 3.0,
                                "initialBackoff" to "0.1s",
                                "maxBackoff" to "0.3s",
                                "backoffMultiplier" to 2.0,
                                "retryableStatusCodes" to listOf("UNAVAILABLE"),
                            ),
                        ),
                    ),
                ),
            ).enableRetry().build()

    fun <T> call(request: (NotificationsGrpc.NotificationsBlockingStub) -> T): T {
        val stub = NotificationsGrpc.newBlockingStub(channel).withDeadlineAfter(timeoutMs, TimeUnit.MILLISECONDS)
        return try {
            request(stub)
        } catch (e: StatusRuntimeException) {
            when (e.status.code) {
                Status.Code.NOT_FOUND -> throw NotFoundException("NOTIFICATION_NOT_FOUND", "Уведомление не найдено")
                Status.Code.DEADLINE_EXCEEDED, Status.Code.UNAVAILABLE -> throw NotificationBackendException(e, e.status.code)
                else -> throw NotificationBackendException(e, Status.Code.INTERNAL)
            }
        }
    }

    override fun close() {
        channel.shutdown()
        try {
            if (!channel.awaitTermination(5, TimeUnit.SECONDS)) channel.shutdownNow()
        } catch (_: InterruptedException) {
            channel.shutdownNow()
            Thread.currentThread().interrupt()
        }
    }
}

class NotificationBackendException(cause: Throwable, val status: Status.Code) : RuntimeException(cause)

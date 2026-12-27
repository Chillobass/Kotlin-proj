package tenderhub.app.notifications

import io.grpc.ServerBuilder
import io.grpc.Status
import io.grpc.stub.StreamObserver
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import tenderhub.contracts.notifications.v1.ListNotificationsRequest
import tenderhub.contracts.notifications.v1.MarkedCount
import tenderhub.contracts.notifications.v1.NotificationPage
import tenderhub.contracts.notifications.v1.NotificationsGrpc
import tenderhub.contracts.notifications.v1.RecipientRequest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class NotificationClientTest {
    @Test
    fun `transient reads retry while writes return unavailable on the first failure`() {
        val reads = AtomicInteger()
        val writes = AtomicInteger()
        val endpoint = object : NotificationsGrpc.NotificationsImplBase() {
            override fun listNotifications(
                request: ListNotificationsRequest,
                observer: StreamObserver<NotificationPage>,
            ) {
                if (reads.incrementAndGet() == 1) {
                    observer.onError(Status.UNAVAILABLE.asRuntimeException())
                } else {
                    observer.onNext(NotificationPage.getDefaultInstance())
                    observer.onCompleted()
                }
            }

            override fun markAllRead(request: RecipientRequest, observer: StreamObserver<MarkedCount>) {
                writes.incrementAndGet()
                observer.onError(Status.UNAVAILABLE.asRuntimeException())
            }
        }
        withServer(endpoint, 3_000) { client ->
            assertEquals(0L, client.call { it.listNotifications(ListNotificationsRequest.getDefaultInstance()) }.total)
            assertEquals(2, reads.get())
            val failure = assertThrows<NotificationBackendException> {
                client.call { it.markAllRead(RecipientRequest.getDefaultInstance()) }
            }
            assertEquals(Status.Code.UNAVAILABLE, failure.status)
            assertEquals(1, writes.get())
        }
    }

    @Test
    fun `a grpc call without a response expires at its deadline`() {
        val endpoint = object : NotificationsGrpc.NotificationsImplBase() {
            override fun listNotifications(
                request: ListNotificationsRequest,
                observer: StreamObserver<NotificationPage>,
            ) = Unit
        }
        withServer(endpoint, 200) { client ->
            val failure = assertThrows<NotificationBackendException> {
                client.call { it.listNotifications(ListNotificationsRequest.getDefaultInstance()) }
            }
            assertEquals(Status.Code.DEADLINE_EXCEEDED, failure.status)
        }
    }

    private fun withServer(
        endpoint: NotificationsGrpc.NotificationsImplBase,
        timeoutMs: Long,
        test: (NotificationClient) -> Unit,
    ) {
        val server = ServerBuilder.forPort(0).addService(endpoint).build().start()
        try {
            NotificationClient("localhost", server.port, timeoutMs).use(test)
        } finally {
            server.shutdownNow().awaitTermination(2, TimeUnit.SECONDS)
        }
    }
}

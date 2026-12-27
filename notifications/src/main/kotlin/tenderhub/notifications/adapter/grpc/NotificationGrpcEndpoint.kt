package tenderhub.notifications.adapter.grpc

import io.grpc.Status
import io.grpc.stub.StreamObserver
import org.slf4j.LoggerFactory
import org.springframework.dao.DataAccessResourceFailureException
import org.springframework.dao.QueryTimeoutException
import org.springframework.stereotype.Component
import org.springframework.transaction.CannotCreateTransactionException
import tenderhub.common.NotFoundException
import tenderhub.common.PageRequest
import tenderhub.common.ValidationException
import tenderhub.contracts.notifications.v1.ListNotificationsRequest
import tenderhub.contracts.notifications.v1.MarkReadRequest
import tenderhub.contracts.notifications.v1.MarkedCount
import tenderhub.contracts.notifications.v1.Notice
import tenderhub.contracts.notifications.v1.NotificationPage
import tenderhub.contracts.notifications.v1.NotificationsGrpc
import tenderhub.contracts.notifications.v1.RecipientRequest
import tenderhub.contracts.notifications.v1.UnreadCount
import tenderhub.notifications.application.NotificationService
import tenderhub.notifications.domain.Notification
import java.util.UUID

@Component
class NotificationGrpcEndpoint(private val service: NotificationService) : NotificationsGrpc.NotificationsImplBase() {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun listNotifications(request: ListNotificationsRequest, observer: StreamObserver<NotificationPage>) = respond(observer) {
        val page = service.list(UUID.fromString(request.recipientId), request.unreadOnly, PageRequest(request.page, request.size))
        NotificationPage.newBuilder().setTotal(page.total).addAllItems(page.items.map(Notification::toNotice)).build()
    }

    override fun countUnread(request: RecipientRequest, observer: StreamObserver<UnreadCount>) = respond(observer) {
        UnreadCount.newBuilder().setUnread(service.unreadCount(UUID.fromString(request.recipientId))).build()
    }

    override fun markRead(request: MarkReadRequest, observer: StreamObserver<Notice>) = respond(observer) {
        service.markRead(UUID.fromString(request.recipientId), UUID.fromString(request.noticeId)).toNotice()
    }

    override fun markAllRead(request: RecipientRequest, observer: StreamObserver<MarkedCount>) = respond(observer) {
        MarkedCount.newBuilder().setMarked(service.markAllRead(UUID.fromString(request.recipientId))).build()
    }

    private fun <T> respond(observer: StreamObserver<T>, operation: () -> T) {
        try {
            observer.onNext(operation())
            observer.onCompleted()
        } catch (_: NotFoundException) {
            observer.onError(Status.NOT_FOUND.asRuntimeException())
        } catch (_: ValidationException) {
            observer.onError(Status.INVALID_ARGUMENT.asRuntimeException())
        } catch (_: IllegalArgumentException) {
            observer.onError(Status.INVALID_ARGUMENT.asRuntimeException())
        } catch (_: QueryTimeoutException) {
            observer.onError(Status.DEADLINE_EXCEEDED.asRuntimeException())
        } catch (_: CannotCreateTransactionException) {
            observer.onError(Status.UNAVAILABLE.asRuntimeException())
        } catch (_: DataAccessResourceFailureException) {
            observer.onError(Status.UNAVAILABLE.asRuntimeException())
        } catch (e: Exception) {
            log.error("Notification RPC failed", e)
            observer.onError(Status.INTERNAL.asRuntimeException())
        }
    }
}

private fun Notification.toNotice(): Notice {
    val builder = Notice.newBuilder().setId(id.toString()).setRecipientId(recipientId.toString())
        .setType(type.name).setMessage(message).setCreatedAt(createdAt.toString())
    tenderId?.let { builder.setTenderId(it.toString()) }
    readAt?.let { builder.setReadAt(it.toString()) }
    return builder.build()
}

package tenderhub.notifications.adapter.kafka

import com.google.protobuf.InvalidProtocolBufferException
import org.apache.kafka.clients.admin.NewTopic
import org.apache.kafka.clients.consumer.ConsumerRecord
import org.apache.kafka.common.TopicPartition
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer
import org.springframework.kafka.listener.DefaultErrorHandler
import org.springframework.stereotype.Component
import org.springframework.util.backoff.FixedBackOff
import tenderhub.contracts.notifications.v1.NotificationBatch
import tenderhub.notifications.application.NotificationService
import tenderhub.notifications.domain.Notification
import tenderhub.notifications.domain.NotificationType
import java.time.Instant
import java.time.format.DateTimeParseException
import java.util.UUID

@Component
class NotificationConsumer(private val service: NotificationService) {
    @KafkaListener(topics = ["\${tenderhub.notifications.topic}"])
    fun consume(record: ConsumerRecord<String, ByteArray>) {
        val batch = try {
            NotificationBatch.parseFrom(record.value()).noticesList.map {
                Notification(
                    id = UUID.fromString(it.id),
                    recipientId = UUID.fromString(it.recipientId),
                    type = NotificationType.valueOf(it.type),
                    tenderId = if (it.hasTenderId()) UUID.fromString(it.tenderId) else null,
                    message = it.message,
                    createdAt = Instant.parse(it.createdAt),
                    readAt = if (it.hasReadAt()) Instant.parse(it.readAt) else null,
                )
            }
        } catch (e: InvalidProtocolBufferException) {
            throw InvalidNotificationBatch(e)
        } catch (e: IllegalArgumentException) {
            throw InvalidNotificationBatch(e)
        } catch (e: DateTimeParseException) {
            throw InvalidNotificationBatch(e)
        }
        service.deliver(batch)
    }
}

class InvalidNotificationBatch(cause: Exception) : RuntimeException(cause)

@Configuration(proxyBeanMethods = false)
class NotificationKafkaConfiguration(
    @Value("\${tenderhub.notifications.topic}") private val topic: String,
) {
    @Bean
    fun notificationTopic() = NewTopic(topic, 1, 1.toShort())

    @Bean
    fun invalidNotificationTopic() = NewTopic("$topic.DLT", 1, 1.toShort())

    @Bean
    fun kafkaErrorHandler(kafka: KafkaTemplate<String, ByteArray>): DefaultErrorHandler {
        val recoverer = DeadLetterPublishingRecoverer(kafka) { record, _ -> TopicPartition("$topic.DLT", record.partition()) }
        recoverer.setFailIfSendResultIsError(true)
        return DefaultErrorHandler(recoverer, FixedBackOff(1_000, FixedBackOff.UNLIMITED_ATTEMPTS)).apply {
            addNotRetryableExceptions(InvalidNotificationBatch::class.java)
        }
    }
}

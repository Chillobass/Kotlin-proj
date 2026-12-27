package tenderhub.app.infrastructure

import org.springframework.context.ApplicationEventPublisher
import tenderhub.common.DomainEvent
import tenderhub.common.EventPublisher

class SpringEventPublisher(private val publisher: ApplicationEventPublisher) : EventPublisher {
    override fun publish(event: DomainEvent) = publisher.publishEvent(event)
}

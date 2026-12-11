package com.platform.orderservice.infrastructure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.annotation.RetryableTopic;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Component;

/**
 * Sample Kafka consumer illustrating non-blocking retries and dead-letter topic (DLT) handling.
 */
@Component
public class OrderEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(OrderEventConsumer.class);

    @RetryableTopic(
            attempts = "3",
            backoff = @Backoff(delay = 1000, multiplier = 2.0),
            autoCreateTopics = "true"
    )
    @KafkaListener(
            topics = "${app.kafka.topics.orders-events:orders.events}",
            groupId = "${spring.kafka.consumer.group-id:order-service}"
    )
    public void onOrderEvent(
            String payload,
            @Header(name = "eventType", required = false) String eventType,
            @Header(name = KafkaHeaders.RECEIVED_KEY, required = false) String key
    ) {
        log.info("Consumed Kafka event [type={}, key={}]: {}", eventType, key, payload);
    }

    @DltHandler
    public void onDeadLetter(
            String payload,
            @Header(name = KafkaHeaders.RECEIVED_TOPIC, required = false) String topic
    ) {
        log.error("Routed message to DLT [topic={}]: {}", topic, payload);
    }
}

package com.platform.orderservice.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.framework.error.ConflictException;
import com.platform.framework.error.ResourceNotFoundException;
import com.platform.framework.outbox.OutboxEvent;
import com.platform.framework.outbox.OutboxEventRepository;
import com.platform.framework.web.CorrelationIdFilter;
import com.platform.orderservice.domain.Order;
import com.platform.orderservice.domain.OrderRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final OutboxEventRepository outboxEventRepository;
    private final InventoryGateway inventoryGateway;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;
    private final String ordersTopic;
    private final Counter createdOrdersCounter;

    public OrderService(
            OrderRepository orderRepository,
            OutboxEventRepository outboxEventRepository,
            InventoryGateway inventoryGateway,
            TransactionTemplate transactionTemplate,
            ObjectMapper objectMapper,
            MeterRegistry meterRegistry,
            @Value("${app.kafka.topics.orders-events:orders.events}") String ordersTopic
    ) {
        this.orderRepository = orderRepository;
        this.outboxEventRepository = outboxEventRepository;
        this.inventoryGateway = inventoryGateway;
        this.transactionTemplate = transactionTemplate;
        this.objectMapper = objectMapper;
        this.ordersTopic = ordersTopic;
        this.createdOrdersCounter = Counter.builder("orders.created.total")
                .description("Total number of orders created")
                .register(meterRegistry);
    }

    public Order createOrder(String customerId, String sku, int quantity, BigDecimal unitPrice) {
        // Perform remote inventory check outside the database transaction to avoid holding DB connections during HTTP I/O.
        if (!inventoryGateway.isInStock(sku, quantity)) {
            throw new ConflictException("OUT_OF_STOCK", "Insufficient inventory for SKU: " + sku);
        }

        Order saved = transactionTemplate.execute(status -> {
            Order order = Order.create(customerId, sku, quantity, unitPrice);
            Order persisted = orderRepository.save(order);
            recordOutboxEvent(persisted, "ORDER_CREATED");
            return persisted;
        });

        createdOrdersCounter.increment();
        return saved;
    }

    public Order getOrder(UUID orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
    }

    public Page<Order> listOrders(String customerId, Pageable pageable) {
        if (customerId != null && !customerId.isBlank()) {
            return orderRepository.findByCustomerId(customerId, pageable);
        }
        return orderRepository.findAll(pageable);
    }

    public Order cancelOrder(UUID orderId) {
        return transactionTemplate.execute(status -> {
            Order order = orderRepository.findById(orderId)
                    .orElseThrow(() -> new ResourceNotFoundException("Order", orderId));
            order.cancel();
            Order persisted = orderRepository.save(order);
            recordOutboxEvent(persisted, "ORDER_CANCELLED");
            return persisted;
        });
    }

    private void recordOutboxEvent(Order order, String eventType) {
        OrderEventPayload payload = new OrderEventPayload(
                order.getId(),
                order.getCustomerId(),
                order.getSku(),
                order.getQuantity(),
                order.getTotalAmount(),
                order.getStatus().name(),
                Instant.now()
        );
        try {
            String json = objectMapper.writeValueAsString(payload);
            OutboxEvent event = OutboxEvent.pending(
                    "Order",
                    order.getId().toString(),
                    eventType,
                    ordersTopic,
                    json,
                    MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY)
            );
            outboxEventRepository.save(event);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize outbox payload for order " + order.getId(), ex);
        }
    }
}

package com.platform.orderservice.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.platform.framework.error.ConflictException;
import com.platform.framework.outbox.OutboxEvent;
import com.platform.framework.outbox.OutboxEventRepository;
import com.platform.orderservice.domain.Order;
import com.platform.orderservice.domain.OrderRepository;
import com.platform.orderservice.domain.OrderStatus;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private InventoryGateway inventoryGateway;

    @Mock
    private TransactionTemplate transactionTemplate;

    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(
                orderRepository,
                outboxEventRepository,
                inventoryGateway,
                transactionTemplate,
                new ObjectMapper().findAndRegisterModules(),
                new SimpleMeterRegistry(),
                "orders.events"
        );
    }

    @Test
    void createOrder_persistsOrderAndOutboxEvent_whenInventoryAvailable() {
        when(inventoryGateway.isInStock("SKU-1", 2)).thenReturn(true);
        when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(org.mockito.Mockito.mock(TransactionStatus.class));
        });
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order result = orderService.createOrder("cust-1", "SKU-1", 2, new BigDecimal("19.50"));

        assertThat(result.getCustomerId()).isEqualTo("cust-1");
        assertThat(result.getTotalAmount()).isEqualByComparingTo("39.00");
        assertThat(result.getStatus()).isEqualTo(OrderStatus.CREATED);

        ArgumentCaptor<OutboxEvent> outboxCaptor = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(outboxCaptor.capture());
        assertThat(outboxCaptor.getValue().getEventType()).isEqualTo("ORDER_CREATED");
        assertThat(outboxCaptor.getValue().getTopic()).isEqualTo("orders.events");
    }

    @Test
    void createOrder_throwsConflict_whenOutOfStock() {
        when(inventoryGateway.isInStock("SKU-1", 5)).thenReturn(false);

        assertThatThrownBy(() -> orderService.createOrder("cust-1", "SKU-1", 5, BigDecimal.TEN))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("SKU-1");

        verifyNoInteractions(orderRepository, outboxEventRepository);
    }

    @Test
    void cancelOrder_updatesStatusAndRecordsOutboxEvent() {
        Order order = Order.create("cust-1", "SKU-1", 1, BigDecimal.TEN);
        UUID id = order.getId();
        when(transactionTemplate.execute(any())).thenAnswer(invocation -> {
            TransactionCallback<?> callback = invocation.getArgument(0);
            return callback.doInTransaction(org.mockito.Mockito.mock(TransactionStatus.class));
        });
        when(orderRepository.findById(id)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order cancelled = orderService.cancelOrder(id);

        assertThat(cancelled.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        verify(outboxEventRepository).save(any(OutboxEvent.class));
    }
}

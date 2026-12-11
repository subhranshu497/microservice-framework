package com.platform.orderservice.api;

import com.platform.framework.web.PageResponse;
import com.platform.orderservice.application.OrderService;
import com.platform.orderservice.domain.Order;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Orders", description = "Order lifecycle management API")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @Operation(summary = "Create a new order")
    public ResponseEntity<OrderResponse> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        Order created = orderService.createOrder(
                request.customerId(),
                request.sku(),
                request.quantity(),
                request.unitPrice()
        );
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.getId())
                .toUri();
        return ResponseEntity.created(location).body(OrderResponse.from(created));
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "Retrieve an order by ID")
    public ResponseEntity<OrderResponse> getOrder(@PathVariable UUID orderId) {
        return ResponseEntity.ok(OrderResponse.from(orderService.getOrder(orderId)));
    }

    @GetMapping
    @Operation(summary = "List orders with pagination and optional customerId filter")
    public ResponseEntity<PageResponse<OrderResponse>> listOrders(
            @RequestParam(required = false) String customerId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        Page<Order> page = orderService.listOrders(customerId, pageable);
        return ResponseEntity.ok(PageResponse.from(page, OrderResponse::from));
    }

    @PostMapping("/{orderId}/cancel")
    @Operation(summary = "Cancel an existing order")
    public ResponseEntity<OrderResponse> cancelOrder(@PathVariable UUID orderId) {
        return ResponseEntity.ok(OrderResponse.from(orderService.cancelOrder(orderId)));
    }
}

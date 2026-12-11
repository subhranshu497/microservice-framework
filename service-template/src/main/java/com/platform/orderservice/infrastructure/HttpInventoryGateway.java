package com.platform.orderservice.infrastructure;

import com.platform.orderservice.application.InventoryGateway;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class HttpInventoryGateway implements InventoryGateway {

    private static final Logger log = LoggerFactory.getLogger(HttpInventoryGateway.class);

    private final RestClient inventoryRestClient;
    private final boolean stubEnabled;

    public HttpInventoryGateway(
            RestClient inventoryRestClient,
            @Value("${app.clients.inventory.stub-enabled:false}") boolean stubEnabled
    ) {
        this.inventoryRestClient = inventoryRestClient;
        this.stubEnabled = stubEnabled;
    }

    @Override
    @CircuitBreaker(name = "inventoryService", fallbackMethod = "fallbackStockCheck")
    @Retry(name = "inventoryService")
    public boolean isInStock(String sku, int quantity) {
        if (stubEnabled) {
            log.debug("Inventory stub enabled; returning in-stock=true for sku={}, quantity={}", sku, quantity);
            return !"OUT_OF_STOCK_SKU".equalsIgnoreCase(sku);
        }

        StockAvailabilityResponse response = inventoryRestClient.get()
                .uri("/api/v1/inventory/{sku}?quantity={quantity}", sku, quantity)
                .retrieve()
                .body(StockAvailabilityResponse.class);

        return response != null && response.available();
    }

    @SuppressWarnings("unused")
    private boolean fallbackStockCheck(String sku, int quantity, Throwable throwable) {
        log.warn("Inventory check fallback triggered for sku={}, quantity={}: {}", sku, quantity, throwable.getMessage());
        // Fail closed for stock reservations when downstream inventory is unavailable.
        return false;
    }

    private record StockAvailabilityResponse(String sku, boolean available) {
    }
}

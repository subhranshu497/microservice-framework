package com.platform.orderservice.application;

/**
 * Outbound port for checking downstream inventory availability.
 */
public interface InventoryGateway {

    boolean isInStock(String sku, int quantity);
}

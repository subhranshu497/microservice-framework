package com.platform.orderservice.api;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.platform.framework.error.ResourceNotFoundException;
import com.platform.orderservice.application.OrderService;
import com.platform.orderservice.domain.Order;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(OrderController.class)
class OrderControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private OrderService orderService;

    @MockitoBean
    private JwtDecoder jwtDecoder;

    @Test
    void createOrder_returns401_whenUnauthenticated() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":"cust-1","sku":"SKU-1","quantity":2,"unitPrice":10.00}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createOrder_returns201AndCorrelationHeader_whenAuthenticatedAndValid() throws Exception {
        Order created = Order.create("cust-1", "SKU-1", 2, new BigDecimal("10.00"));
        when(orderService.createOrder(eq("cust-1"), eq("SKU-1"), eq(2), any(BigDecimal.class)))
                .thenReturn(created);

        mockMvc.perform(post("/api/v1/orders")
                        .with(jwt())
                        .header("X-Correlation-Id", "corr-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":"cust-1","sku":"SKU-1","quantity":2,"unitPrice":10.00}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-Correlation-Id", "corr-123"))
                .andExpect(jsonPath("$.customerId").value("cust-1"))
                .andExpect(jsonPath("$.totalAmount").value(20.00))
                .andExpect(jsonPath("$.status").value("CREATED"));
    }

    @Test
    void createOrder_returnsRfc9457ProblemDetail_whenValidationFails() throws Exception {
        mockMvc.perform(post("/api/v1/orders")
                        .with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"customerId":"","sku":"SKU-1","quantity":0,"unitPrice":-1}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.errors").isArray())
                .andExpect(jsonPath("$.correlationId").isNotEmpty());
    }

    @Test
    void getOrder_returns404ProblemDetail_whenMissing() throws Exception {
        UUID id = UUID.randomUUID();
        when(orderService.getOrder(id)).thenThrow(new ResourceNotFoundException("Order", id));

        mockMvc.perform(get("/api/v1/orders/{id}", id).with(jwt()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.status").value(404));
    }
}

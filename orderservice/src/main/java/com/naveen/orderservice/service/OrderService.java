package com.naveen.orderservice.service;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import com.naveen.orderservice.dto.OrderRequest;
import com.naveen.orderservice.dto.ProductStockInfo;
import com.naveen.orderservice.entity.Order;
import com.naveen.orderservice.entity.OrderItem;
import com.naveen.orderservice.exception.InsufficientStockException;
import com.naveen.orderservice.exception.ServiceUnavailableException;
import com.naveen.orderservice.repository.OrderRepo;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class OrderService {

	private final OrderRepo repository; 
	private final RestTemplate restTemplate;

	public OrderService(OrderRepo repository, RestTemplate restTemplate) {
		this.repository = repository;
		this.restTemplate = restTemplate;
	}

	@CircuitBreaker(name = "productService", fallbackMethod = "fallbackGetPrice")
	private ProductStockInfo checkInventoryAndGetPrice(Long productId, int quantity) {
	    String url = "http://PRODUCT-SERVICE/product/getstock?productId=" + productId + "&quantity=" + quantity;

	    try {
	        // Execute the RestTemplate call
	        ResponseEntity<ProductStockInfo> response = restTemplate.getForEntity(url, ProductStockInfo.class);

	        // Your existing status check
	        if (response.getStatusCode() != HttpStatus.OK || response.getBody() == null) {
	            throw new InsufficientStockException("Inventory check failed for product: " + productId);
	        }
	        
	        return response.getBody(); // Return the DTO directly
	        
	    } catch (HttpClientErrorException e) {
	        log.error("Stock check failed: {}", e.getResponseBodyAsString());
	        // Translate 4xx errors into your business exception
	        throw new InsufficientStockException("Inventory check failed: " + e.getResponseBodyAsString());
	    }
	}

	private ProductStockInfo fallbackGetPrice(Long productId, int quantity, Throwable t) {
	    // Log the failure and the cause (e.g., connection issue or circuit open)
	    log.error("Circuit breaker is open or call failed for product {}. Cause: {}", productId, t.getMessage());
	    
	    // Crucially, throw a specific exception that triggers the overall order rollback
	    throw new ServiceUnavailableException("Cannot place order. Product service is currently unavailable.");
	}

	@Transactional
	public Long placeOrder(OrderRequest request) {
	    Order order = new Order();
	    order.setUserId(request.getUserId());

	    log.info("Inside place order service");

	    List<OrderItem> orderItems = request.getItems().stream().map(itemDto -> {
	        // 1. Call the resilient method
	        ProductStockInfo stockInfo = checkInventoryAndGetPrice(
	            itemDto.getProductId(), 
	            itemDto.getQuantity()
	        );
	        
	        // 2. Map the results
	        OrderItem item = new OrderItem();
	        item.setOrder(order);
	        item.setProductId(itemDto.getProductId());
	        item.setQuantity(itemDto.getQuantity());
	        item.setPrice(stockInfo.getPrice()); 
	        
	        return item;
	    }).collect(Collectors.toList());

	    // 3. Finalize and Save
	    order.setItems(orderItems);
	    double totalAmount = orderItems.stream().mapToDouble(item -> item.getPrice() * item.getQuantity()).sum();
	    order.setTotalAmount(totalAmount);

	    Order savedOrder = repository.save(order);
	    return savedOrder.getOrderId();
	}
	
}
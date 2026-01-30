package com.naveen.orderservice.listener;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import com.naveen.orderservice.dto.StockConfirmedEvent;
import com.naveen.orderservice.repository.OrderRepo;

import jakarta.transaction.Transactional;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class OrderStatusListener {

    private final OrderRepo repository;

    public OrderStatusListener(OrderRepo repository) {
        this.repository = repository;
    }

    @KafkaListener(topics = "stock-confirmed", groupId = "order-group")
    @Transactional
    public void handleStockResponse(StockConfirmedEvent response) {
        log.info("Received stock status for Order: {} - Status: {}", 
                 response.getOrderId(), response.getStatus());

        repository.findById(response.getOrderId()).ifPresent(order -> {
            if ("SUCCESS".equals(response.getStatus())) {
                order.setStatus("COMPLETED");
            } else {
                order.setStatus("CANCELLED");
            }
            repository.save(order);
            log.info("Order {} status updated to {}", order.getOrderId(), order.getStatus());
        });
    }
}

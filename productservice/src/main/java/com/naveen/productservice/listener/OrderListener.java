package com.naveen.productservice.listener;

import java.util.List;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import com.naveen.productservice.entity.Product;
import com.naveen.productservice.entity.dto.OrderPlacedEvent;
import com.naveen.productservice.repository.ProductRepo;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class OrderListener {
	// "topics" must match the name you used in OrderService
	// "groupId" tells Kafka which group this listener belongs to
	@Autowired
	private ProductRepo repository;

	@KafkaListener(topics = "order-placed", groupId = "product-group")
	public void handleOrderPlaced(OrderPlacedEvent event) {
		log.info("Processing inventory for Order ID: {}", event.getOrderId());

		// 1. Get all IDs to avoid N+1 database calls
		List<Long> productIds = event.getItems().stream().map(item -> item.getProductId()).collect(Collectors.toList());

		// 2. Fetch all products in one go
		List<Product> products = repository.findAllById(productIds);

		// 3. Map events to the products for easy lookup
		event.getItems().forEach(item -> {
			products.stream().filter(p -> p.getId() == item.getProductId()).findFirst().ifPresentOrElse(product -> {
				log.info("Deducting {} from product {}", item.getQuantity(), product.getId());
				product.setQuantity(product.getQuantity() - item.getQuantity());
			}, () -> log.warn("Product {} not found!", item.getProductId()));
		});

		// 4. Batch save all updates
		repository.saveAll(products);
	}
}

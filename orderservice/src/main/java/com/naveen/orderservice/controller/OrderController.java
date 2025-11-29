package com.naveen.orderservice.controller;

import org.apache.hc.core5.http.HttpStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.mysql.cj.log.Log;
import com.naveen.orderservice.dto.OrderRequest;
import com.naveen.orderservice.service.OrderService;

import lombok.extern.slf4j.Slf4j;

@RestController
@RequestMapping("/order")
@Slf4j
public class OrderController {

	@Autowired
	private OrderService service;

	@PostMapping("/placeorder")
	public ResponseEntity<String> placeOrder(@RequestBody OrderRequest request) {
		try {
			log.info("Placing order for "+request.getUserId());
			long orderId = service.placeOrder(request);
			return ResponseEntity.ok("Order " + orderId + " placed successfully ");
		} catch (Exception e) {
			return ResponseEntity.badRequest().build();
		}
	}

}

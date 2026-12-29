package com.snapbuy.modules.order.controller;

import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.order.service.OrderService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class OrderController {
    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping("/user/orders")
    public Views.OrderPage<Views.OrderView> orders(@jakarta.validation.Valid @RequestBody(required = false) Requests.OrderFilter filter) {
        return service.orders(filter);
    }

    @PostMapping("/admin/orders")
    public Views.OrderPage<Views.AdminOrderView> adminOrders(@RequestBody(required = false) Requests.AdminOrderFilter filter) {
        return service.adminOrders(filter);
    }
}

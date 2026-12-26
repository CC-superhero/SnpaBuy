package com.snapbuy.controller;

import com.snapbuy.dto.Requests;
import com.snapbuy.dto.Views;
import com.snapbuy.service.OrderService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class OrderController {
    private final OrderService service;

    public OrderController(OrderService service) {
        this.service = service;
    }

    @PostMapping("/user/orders")
    public List<Views.OrderView> orders() {
        return service.orders();
    }

    @PostMapping("/admin/orders")
    public List<Views.AdminOrderView> adminOrders(@RequestBody(required = false) Requests.AdminOrderFilter filter) {
        return service.adminOrders(filter);
    }
}

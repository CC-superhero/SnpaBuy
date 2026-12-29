package com.snapbuy.modules.warehouse.controller;

import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.warehouse.service.WarehouseService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class WarehouseController {
    private final WarehouseService service;

    public WarehouseController(WarehouseService service) {
        this.service = service;
    }

    @PostMapping("/user/warehouse")
    public Views.WarehousePage warehouse(@RequestBody(required = false) Requests.WarehouseFilter body) {
        return service.warehouse(body == null ? new Requests.WarehouseFilter("", null, null, null, 1, 10) : body);
    }

    @PostMapping("/user/inventory/list")
    public Views.InventoryView listInventory(@Valid @RequestBody Requests.Target<Requests.Listing> request) {
        return service.listInventory(request.id(), request.data());
    }

    @PostMapping("/user/inventory/unlist")
    public Views.InventoryView unlistInventory(@Valid @RequestBody Requests.Id request) {
        return service.unlistInventory(request.id());
    }

    @PostMapping("/admin/users/inventory")
    public List<Views.InventoryView> userInventory(@Valid @RequestBody Requests.Id request) {
        return service.userInventory(request.id());
    }

    @PostMapping("/admin/inventory/transfer")
    public Map<String, Boolean> transfer(@Valid @RequestBody Requests.Target<Requests.Transfer> request) {
        service.transfer(request.id(), request.data());
        return Map.of("success", true);
    }

    @PostMapping("/admin/inventory/quantity")
    public Views.InventoryView adjust(@Valid @RequestBody Requests.Target<Requests.InventoryAdjustment> request) {
        return service.adjust(request.id(), request.data());
    }

    @PostMapping("/admin/inventory/list")
    public Views.InventoryView forceList(@Valid @RequestBody Requests.Id request) {
        return service.forceListing(request.id(), true);
    }

    @PostMapping("/admin/inventory/unlist")
    public Views.InventoryView forceUnlist(@Valid @RequestBody Requests.Id request) {
        return service.forceListing(request.id(), false);
    }

    @PostMapping("/admin/inventory/delete")
    public Map<String, Boolean> removeInventory(@Valid @RequestBody Requests.Id request) {
        service.removeInventory(request.id());
        return Map.of("success", true);
    }
}

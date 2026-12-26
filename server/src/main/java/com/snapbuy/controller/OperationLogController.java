package com.snapbuy.controller;

import com.snapbuy.dto.Views;
import com.snapbuy.service.OperationLogService;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class OperationLogController {
    private final OperationLogService service;

    public OperationLogController(OperationLogService service) {
        this.service = service;
    }

    @PostMapping("/admin/operations")
    public List<Views.OperationView> operations() {
        return service.operations();
    }
}

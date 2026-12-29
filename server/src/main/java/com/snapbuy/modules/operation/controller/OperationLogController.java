package com.snapbuy.modules.operation.controller;

import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.operation.service.OperationLogService;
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

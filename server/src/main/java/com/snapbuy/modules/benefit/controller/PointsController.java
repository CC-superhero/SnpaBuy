package com.snapbuy.modules.benefit.controller;

import com.snapbuy.modules.auth.dto.AuthDtos;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.benefit.service.PointsService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class PointsController {
    private final PointsService service;

    public PointsController(PointsService service) {
        this.service = service;
    }

    @PostMapping("/user/points")
    public List<Views.LedgerView> points() {
        return service.ledger();
    }

    @PostMapping("/admin/users/points")
    public AuthDtos.UserView grantPoints(@Valid @RequestBody Requests.Target<Requests.Grant> request) {
        return service.grantPoints(request.id(), request.data());
    }
}

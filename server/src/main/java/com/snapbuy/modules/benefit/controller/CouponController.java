package com.snapbuy.modules.benefit.controller;

import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.benefit.service.CouponService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class CouponController {
    private final CouponService service;

    public CouponController(CouponService service) {
        this.service = service;
    }

    @PostMapping("/user/coupons")
    public List<Views.CouponView> coupons() {
        return service.coupons();
    }

    @PostMapping("/admin/users/coupons")
    public Views.CouponView grantCoupon(@Valid @RequestBody Requests.Target<Requests.CouponGrant> request) {
        return service.grantCoupon(request.id(), request.data());
    }
}

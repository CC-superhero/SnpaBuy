package com.snapbuy.modules.trade.controller;

import com.snapbuy.common.BusinessException;
import com.snapbuy.common.dto.Requests;
import com.snapbuy.core.Codes.OrderKind;
import com.snapbuy.core.secure.utils.SecureUtil;
import org.springframework.http.HttpStatus;
import com.snapbuy.modules.trade.service.PaymentService;
import com.snapbuy.modules.trade.service.PaymentService.Payment;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user/payments")
public class PaymentController {
    private final PaymentService service;

    public PaymentController(PaymentService service) { this.service = service; }

    @PostMapping("/reserve")
    public Payment reserve(@Valid @RequestBody PaymentService.Reserve request) {
        if (request.orderType() == OrderKind.MARKETPLACE && !SecureUtil.permitted("member:Market"))
            throw new BusinessException("未开通闲置好物权限", HttpStatus.FORBIDDEN);
        return service.reserve(request);
    }

    @PostMapping("/status")
    public Payment status(@Valid @RequestBody PaymentService.Lookup request) { return service.status(request); }

    @PostMapping("/pending")
    public List<Payment> pending() { return service.pending(); }

    @PostMapping("/pay")
    public Payment pay(@Valid @RequestBody Requests.Id request) { return service.pay(request.id()); }

    @PostMapping("/cancel")
    public Payment cancel(@Valid @RequestBody Requests.Id request) { return service.cancel(request.id()); }
}

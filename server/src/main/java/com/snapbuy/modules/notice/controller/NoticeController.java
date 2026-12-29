package com.snapbuy.modules.notice.controller;

import com.snapbuy.common.dto.Requests;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.notice.service.NoticeService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class NoticeController {
    private final NoticeService service;

    public NoticeController(NoticeService service) {
        this.service = service;
    }

    @PostMapping("/user/messages")
    public List<Views.NoticeView> messages() {
        return service.notices();
    }

    @PostMapping("/user/messages/read")
    public java.util.Map<String, Boolean> markRead(@Valid @RequestBody Requests.Id request) {
        service.markNoticeRead(request.id());
        return java.util.Map.of("success", true);
    }
}

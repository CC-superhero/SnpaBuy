package com.snapbuy.modules.log.controller;

import com.snapbuy.modules.system.dto.SystemDtos.Key;
import com.snapbuy.modules.log.service.LogQueryService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/system")
public class LogQueryController {
    private final LogQueryService service;
    public LogQueryController(LogQueryService service) { this.service = service; }

    @PostMapping("/login-logs/page")
    public LogQueryService.Result login(@Valid @RequestBody LogQueryService.Query query) {
        return service.page("login", query);
    }

    @PostMapping("/logs/{type:api|business|error}/page")
    public LogQueryService.Result page(@PathVariable String type, @Valid @RequestBody LogQueryService.Query query) {
        return service.page(type, query);
    }

    @PostMapping("/logs/{type:api|business|error}/detail")
    public LogQueryService.Entry detail(@PathVariable String type, @Valid @RequestBody Key key) {
        return service.detail(type, key.id());
    }
}

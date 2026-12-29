package com.snapbuy.modules.auth.controller;

import com.snapbuy.modules.auth.dto.AuthDtos.*;
import com.snapbuy.modules.auth.service.SessionService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class SessionController {
    private final SessionService sessions;
    private final com.snapbuy.modules.auth.service.LoginEventService events;

    private final com.snapbuy.modules.auth.AccessEvents accessEvents;

    public SessionController(com.snapbuy.modules.auth.service.LoginEventService events, SessionService sessions,
                             com.snapbuy.modules.auth.AccessEvents accessEvents) {
        this.events = events;
        this.sessions = sessions;
        this.accessEvents = accessEvents;
    }

    @PostMapping(value = "/auth/access-events", produces = "text/event-stream")
    public org.springframework.web.servlet.mvc.method.annotation.SseEmitter subscribe(jakarta.servlet.http.HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Accel-Buffering", "no");
        return accessEvents.subscribe();
    }

    @PostMapping("/auth/context")
    public Context context() { return sessions.context(); }

    @PostMapping("/auth/refresh")
    public AuthResult refresh(@Valid @RequestBody Refresh request,
                              @RequestHeader(value = "X-Real-IP", required = false) String ip) {
        try {
            return sessions.refresh(request.refreshToken(), ip);
        } catch (com.snapbuy.common.BusinessException ex) {
            events.failure(null, ip != null && ip.matches("[0-9a-fA-F:.]{1,45}") ? ip : null, 3, ex.getStatus().value());
            throw ex;
        }
    }

    @PostMapping("/auth/logout")
    public void logout(@RequestHeader(value = "Authorization", required = false) String header) {
        sessions.logout(header);
    }

    @PostMapping("/admin/system/sessions/revoke")
    public int revoke(@Valid @RequestBody Revoke request) { return sessions.revoke(request); }
}

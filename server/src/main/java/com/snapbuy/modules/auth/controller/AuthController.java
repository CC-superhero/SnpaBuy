package com.snapbuy.modules.auth.controller;

import com.snapbuy.modules.auth.dto.AuthDtos;
import com.snapbuy.modules.auth.service.AuthService;
import com.snapbuy.modules.auth.service.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    private final CurrentUserService current;
    private final com.snapbuy.modules.auth.service.LoginEventService events;

    public AuthController(com.snapbuy.modules.auth.service.LoginEventService events, AuthService auth, CurrentUserService current) { this.events = events; this.auth = auth; this.current = current; }
    @PostMapping("/verification-code")
    public Map<String, Object> code(@Valid @RequestBody AuthDtos.CodeRequest body) {
        return auth.verificationCode(body.phone());
    }
    @PostMapping(value = "/register", consumes = "application/json")
    public AuthDtos.AuthResult register(@Valid @RequestBody AuthDtos.RegisterRequest body) { return auth.register(body); }
    @PostMapping(value = "/register", consumes = "multipart/form-data")
    public AuthDtos.AuthResult register(@Valid @RequestPart("profile") AuthDtos.RegisterRequest body,
                                        @RequestParam Map<String, MultipartFile> files) {
        return auth.register(body, files);
    }
    @PostMapping("/login")
    public AuthDtos.AuthResult login(@Valid @RequestBody AuthDtos.LoginRequest body,
                                     @RequestHeader(value = "X-Real-IP", required = false) String clientIp,
                                     jakarta.servlet.http.HttpServletRequest http) {
        String address = clientIp != null && clientIp.matches("[0-9a-fA-F:.]{1,45}") ? clientIp : http.getRemoteAddr();
        try {
            events.check(body.phone(), address);
            return auth.login(body, clientIp);
        } catch (com.snapbuy.common.BusinessException ex) {
            events.failure(body.phone(), address, 1, ex.getStatus().value());
            throw ex;
        }
    }
    @PostMapping("/me") public AuthDtos.UserView me() { return AuthDtos.UserView.from(current.current()); }
}

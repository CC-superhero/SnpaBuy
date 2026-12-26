package com.snapbuy.controller;

import com.snapbuy.dto.AuthDtos;
import com.snapbuy.service.AuthService;
import com.snapbuy.service.CurrentUserService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth;
    private final CurrentUserService current;
    public AuthController(AuthService auth, CurrentUserService current) { this.auth = auth; this.current = current; }
    @PostMapping("/verification-code") public Map<String, String> code() { return auth.verificationCode(); }
    @PostMapping(value = "/register", consumes = "application/json")
    public AuthDtos.AuthResult register(@Valid @RequestBody AuthDtos.RegisterRequest body) { return auth.register(body); }
    @PostMapping(value = "/register", consumes = "multipart/form-data")
    public AuthDtos.AuthResult register(@Valid @RequestPart("profile") AuthDtos.RegisterRequest body,
                                        @RequestParam Map<String, MultipartFile> files) {
        return auth.register(body, files);
    }
    @PostMapping("/login")
    public AuthDtos.AuthResult login(@Valid @RequestBody AuthDtos.LoginRequest body,
                                     @RequestHeader(value = "X-Real-IP", required = false) String clientIp) {
        return auth.login(body, clientIp);
    }
    @PostMapping("/me") public AuthDtos.UserView me() { return AuthDtos.UserView.from(current.current()); }
}

package com.snapbuy.modules.auth.service;

import com.snapbuy.modules.auth.dto.AuthDtos;
import java.util.Map;
import org.springframework.web.multipart.MultipartFile;

public interface AuthService {
    Map<String, Object> verificationCode(String phone);

    AuthDtos.AuthResult register(AuthDtos.RegisterRequest input);

    AuthDtos.AuthResult register(AuthDtos.RegisterRequest input, Map<String, MultipartFile> files);

    AuthDtos.AuthResult login(AuthDtos.LoginRequest input, String clientIp);

    AuthDtos.UserView me(String id);
}

package com.snapbuy.service;

import com.snapbuy.dto.AuthDtos;
import java.util.Map;
import org.springframework.web.multipart.MultipartFile;

public interface AuthService {
    Map<String, String> verificationCode();

    AuthDtos.AuthResult register(AuthDtos.RegisterRequest input);

    AuthDtos.AuthResult register(AuthDtos.RegisterRequest input, Map<String, MultipartFile> files);

    AuthDtos.AuthResult login(AuthDtos.LoginRequest input, String clientIp);

    AuthDtos.UserView me(Long id);
}

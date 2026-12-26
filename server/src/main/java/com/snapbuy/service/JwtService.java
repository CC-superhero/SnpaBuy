package com.snapbuy.service;

public interface JwtService {
    String issue(Long userId);

    Long parseUserId(String token);
}

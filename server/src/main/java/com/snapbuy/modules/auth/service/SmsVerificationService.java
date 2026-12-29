package com.snapbuy.modules.auth.service;

import java.util.Map;

public interface SmsVerificationService {
    Map<String, Object> send(String phone);
    void verify(String phone, String code);
}

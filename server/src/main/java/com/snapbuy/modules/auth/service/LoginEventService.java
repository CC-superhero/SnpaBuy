package com.snapbuy.modules.auth.service;

public interface LoginEventService {
    void check(String account, String address);
    void failure(String account, String address, int event, int status);
}

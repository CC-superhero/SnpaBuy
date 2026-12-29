package com.snapbuy.modules.auth.service.impl;

import com.snapbuy.common.BusinessException;
import com.snapbuy.modules.auth.entity.LoginLog;
import com.snapbuy.modules.auth.mapper.LoginLogRepository;
import com.snapbuy.modules.auth.service.LoginEventService;
import java.util.HashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoginEventServiceImpl implements LoginEventService {
    private final LoginLogRepository logs;
    private final Map<String, Integer> attempts = new HashMap<>();
    private long minute;
    private final int accountLimit;
    private final int addressLimit;

    public LoginEventServiceImpl(LoginLogRepository logs, @Value("${snapbuy.session.login-per-account}") int accountLimit,
                                 @Value("${snapbuy.session.login-per-ip}") int addressLimit) {
        this.logs = logs;
        this.accountLimit = accountLimit;
        this.addressLimit = addressLimit;
    }

    @Override
    public synchronized void check(String account, String address) {
        long window = System.currentTimeMillis() / 60000;
        if (minute != window) {
            attempts.clear();
            minute = window;
        }
        if (attempts.size() >= 100000 || attempts.merge("ip:" + address, 1, Integer::sum) > addressLimit
                || attempts.merge("user:" + account.trim(), 1, Integer::sum) > accountLimit)
            throw new BusinessException("登录过于频繁，请稍后重试", HttpStatus.TOO_MANY_REQUESTS);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void failure(String account, String address, int event, int status) {
        var row = new LoginLog();
        row.accountMask = account != null && account.matches("[0-9]{11}")
                ? account.substring(0, 3) + "****" + account.substring(7) : null;
        row.event = event;
        row.result = 0;
        row.ip = address;
        row.reasonCode = "HTTP_" + status;
        row.traceId = org.slf4j.MDC.get("traceId");
        logs.insert(row);
    }
}

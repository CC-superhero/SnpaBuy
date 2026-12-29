package com.snapbuy.modules.auth.service.impl;

import com.aliyun.dysmsapi20170525.Client;
import com.aliyun.dysmsapi20170525.models.SendSmsRequest;
import com.aliyun.teaopenapi.models.Config;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.snapbuy.common.BusinessException;
import com.snapbuy.modules.auth.config.SmsProperties;
import com.snapbuy.modules.auth.service.SmsVerificationService;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@EnableConfigurationProperties(SmsProperties.class)
public class SmsVerificationServiceImpl implements SmsVerificationService {
    private final SmsProperties settings;
    private final Client client;
    private final ObjectMapper json;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Challenge> codes = new HashMap<>();
    private final Set<String> sending = new HashSet<>();
    private final ArrayDeque<Long> recentSends = new ArrayDeque<>();

    private record Challenge(String code, long expires, long retryAt, int attemptsLeft) { }

    @Autowired
    public SmsVerificationServiceImpl(SmsProperties settings, ObjectMapper json) throws Exception {
        this(settings, json, Clock.systemUTC(), settings.mode() == SmsProperties.Mode.LOCAL ? null :
                new Client(new Config().setAccessKeyId(settings.aliyun().accessKeyId())
                        .setAccessKeySecret(settings.aliyun().accessKeySecret())
                        .setEndpoint(settings.aliyun().endpoint()).setConnectTimeout(3000).setReadTimeout(5000)));
    }

    SmsVerificationServiceImpl(SmsProperties settings, ObjectMapper json, Clock clock, Client client) {
        this.settings = settings;
        this.json = json;
        this.clock = clock;
        this.client = client;
    }

    @Override
    public Map<String, Object> send(String phone) {
        if (phone == null || !phone.matches("1[3-9][0-9]{9}")) throw new BusinessException("请输入正确的手机号");
        if (settings.mode() == SmsProperties.Mode.LOCAL) return Map.of("developmentCode", settings.localCode());

        reserve(phone);
        try {
            StringBuilder digits = new StringBuilder();
            for (int i = 0; i < settings.codeLength(); i++) digits.append(random.nextInt(10));
            String code = digits.toString();
            // 网络请求期间只占用该手机号，其他用户仍可发送或校验。
            sendAliyun(phone, code);
            synchronized (this) {
                long now = clock.millis();
                codes.put(phone, new Challenge(code, now + settings.ttlSeconds() * 1000L,
                        now + settings.resendSeconds() * 1000L, settings.maxAttempts()));
            }
            return Map.of("retryAfterSeconds", settings.resendSeconds());
        } finally {
            synchronized (this) { sending.remove(phone); }
        }
    }

    private synchronized void reserve(String phone) {
        long now = clock.millis();
        codes.values().removeIf(c -> now >= c.expires() && now >= c.retryAt());
        while (!recentSends.isEmpty() && recentSends.peekFirst() <= now - 60_000) recentSends.removeFirst();
        Challenge last = codes.get(phone);
        if (recentSends.size() >= settings.maxSendsPerMinute() || (last != null && now < last.retryAt())
                || !sending.add(phone))
            throw new BusinessException("验证码发送过于频繁，请稍后再试", HttpStatus.TOO_MANY_REQUESTS);
        recentSends.addLast(now);
    }

    private void sendAliyun(String phone, String code) {
        var sms = settings.aliyun();
        try {
            var response = client.sendSms(new SendSmsRequest().setPhoneNumbers(phone)
                    .setSignName(sms.signName()).setTemplateCode(sms.templateCode())
                    .setTemplateParam(json.writeValueAsString(Map.of(sms.codeParam(), code))));
            if (response != null && response.getBody() != null && "OK".equals(response.getBody().getCode())) return;
        } catch (Exception ex) {
            // SDK 异常可能包含发送参数，不向客户端返回原始异常。
            throw new BusinessException("短信服务暂不可用，请稍后重试", HttpStatus.BAD_GATEWAY);
        }
        throw new BusinessException("短信发送失败，请稍后重试", HttpStatus.BAD_GATEWAY);
    }

    @Override
    public synchronized void verify(String phone, String code) {
        if (settings.mode() == SmsProperties.Mode.LOCAL) {
            if (!settings.localCode().equals(code)) throw new BusinessException("验证码不正确");
            return;
        }
        if (sending.contains(phone)) throw new BusinessException("验证码正在发送，请稍后重试");
        Challenge current = codes.get(phone);
        if (current == null || clock.millis() >= current.expires() || current.attemptsLeft() == 0)
            throw new BusinessException("请重新获取验证码");
        boolean valid = current.code().equals(code);
        int left = valid ? 0 : current.attemptsLeft() - 1;
        // 成功或次数耗尽时清除验证码，保留重发冷却时间。
        codes.put(phone, new Challenge(left == 0 ? null : current.code(), current.expires(), current.retryAt(), left));
        if (!valid) throw new BusinessException(left == 0 ? "验证码已失效，请重新获取" : "验证码不正确");
    }
}

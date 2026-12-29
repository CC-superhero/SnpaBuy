package com.snapbuy.modules.auth.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("snapbuy.sms")
public record SmsProperties(@NotNull Mode mode, String localCode, @Min(6) @Max(8) int codeLength,
                            @Min(1) int ttlSeconds, @Min(1) int resendSeconds,
                            @Min(1) int maxAttempts, @Min(1) int maxSendsPerMinute, Aliyun aliyun) {
    public enum Mode { ALIYUN, LOCAL }
    public record Aliyun(String endpoint, String accessKeyId, String accessKeySecret, String signName,
                         String templateCode, String codeParam) {
        @Override public String toString() { return "Aliyun[redacted]"; }
    }

    public SmsProperties {
        if (mode == Mode.LOCAL && !StringUtils.hasText(localCode))
            throw new IllegalStateException("本地测试需要配置 snapbuy.sms.local-code");
        if (mode == Mode.ALIYUN && (aliyun == null || !StringUtils.hasText(aliyun.endpoint())
                || !StringUtils.hasText(aliyun.accessKeyId()) || !StringUtils.hasText(aliyun.accessKeySecret())
                || !StringUtils.hasText(aliyun.signName()) || !StringUtils.hasText(aliyun.templateCode())
                || !StringUtils.hasText(aliyun.codeParam())))
            throw new IllegalStateException("请补齐 snapbuy.sms.aliyun 的端点、AccessKey、短信签名、模板编号和验证码参数名");
    }
}

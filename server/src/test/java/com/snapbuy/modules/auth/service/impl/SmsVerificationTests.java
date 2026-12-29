package com.snapbuy.modules.auth.service.impl;

import com.aliyun.dysmsapi20170525.Client;
import com.aliyun.dysmsapi20170525.models.SendSmsRequest;
import com.aliyun.dysmsapi20170525.models.SendSmsResponse;
import com.aliyun.dysmsapi20170525.models.SendSmsResponseBody;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.snapbuy.common.BusinessException;
import com.snapbuy.modules.auth.config.SmsProperties;
import java.time.Clock;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class SmsVerificationTests {
    private static final String PHONE = "13912345678";
    private final Client client = mock(Client.class);
    private final Clock clock = mock(Clock.class);
    private final ObjectMapper json = new ObjectMapper();
    private final SmsProperties.Aliyun cloud = new SmsProperties.Aliyun(
            "dysmsapi.aliyuncs.com", "test-id", "test-secret", "测试签名", "SMS_TEST", "otp");
    private final SmsProperties config = new SmsProperties(SmsProperties.Mode.ALIYUN, "123456", 6, 300, 60, 5, 2, cloud);
    private final SmsVerificationServiceImpl service = new SmsVerificationServiceImpl(config, json, clock, client);
    private String sent;

    @BeforeEach
    void mockDelivery() throws Exception {
        when(client.sendSms(any())).thenAnswer(call -> {
            SendSmsRequest request = call.getArgument(0);
            assertThat(request.getPhoneNumbers()).isEqualTo(PHONE);
            assertThat(request.getSignName()).isEqualTo("测试签名");
            assertThat(request.getTemplateCode()).isEqualTo("SMS_TEST");
            sent = json.readTree(request.getTemplateParam()).get("otp").asText();
            assertThat(sent).matches("[0-9]{6}");
            return new SendSmsResponse().setBody(new SendSmsResponseBody().setCode("OK"));
        });
    }

    @Test
    void onlyOneConcurrentRegistrationCanUseTheCode() {
        assertThat(service.send(PHONE)).containsOnly(entry("retryAfterSeconds", 60));
        assertThatThrownBy(() -> service.verify("13912345679", sent)).isInstanceOf(BusinessException.class);
        AtomicInteger successful = new AtomicInteger();
        IntStream.range(0, 16).parallel().forEach(i -> {
            try {
                service.verify(PHONE, sent);
                successful.incrementAndGet();
            } catch (BusinessException ignored) { }
        });
        assertThat(successful.get()).isOne();
        assertThatThrownBy(() -> service.send(PHONE)).hasMessageContaining("频繁");
    }

    @Test
    void fiveFailuresInvalidateCodeAndResendHasANewExpiry() {
        service.send(PHONE);
        for (int i = 0; i < 5; i++)
            assertThatThrownBy(() -> service.verify(PHONE, "wrong")).isInstanceOf(BusinessException.class);
        assertThatThrownBy(() -> service.verify(PHONE, sent)).hasMessageContaining("重新获取");
        when(clock.millis()).thenReturn(59_999L);
        assertThatThrownBy(() -> service.send(PHONE)).hasMessageContaining("频繁");
        when(clock.millis()).thenReturn(60_000L);
        service.send(PHONE);
        when(clock.millis()).thenReturn(360_000L);
        assertThatThrownBy(() -> service.verify(PHONE, sent)).hasMessageContaining("重新获取");
    }

    @Test
    void failedDeliveriesDoNotEnableLocalCodeOrInvalidatePreviousSms() throws Exception {
        assertThatThrownBy(() -> service.send("invalid")).hasMessageContaining("手机号");
        assertThatThrownBy(() -> service.verify(PHONE, "123456")).hasMessageContaining("重新获取");
        service.send(PHONE);
        String original = sent;
        when(clock.millis()).thenReturn(60_000L);
        doReturn(new SendSmsResponse().setBody(new SendSmsResponseBody().setCode("isv.INVALID_PARAMETERS")))
                .doThrow(new Exception("provider detail")).when(client).sendSms(any());
        assertThatThrownBy(() -> service.send(PHONE)).hasMessageContaining("发送失败");
        assertThatThrownBy(() -> service.send(PHONE)).hasMessageNotContaining("provider detail");
        assertThatThrownBy(() -> service.send("13912345679")).hasMessageContaining("频繁");
        service.verify(PHONE, original);
    }

    @Test
    void localModeOnlyUsesConfiguredCode() {
        var local = new SmsProperties(SmsProperties.Mode.LOCAL, "001234", 6, 300, 60, 5, 2, null);
        var test = new SmsVerificationServiceImpl(local, json, clock, client);
        assertThat(test.send(PHONE)).containsOnly(entry("developmentCode", "001234"));
        assertThatThrownBy(() -> test.verify(PHONE, "123456")).isInstanceOf(BusinessException.class);
        test.verify(PHONE, "001234");
        verifyNoInteractions(client);
    }
}

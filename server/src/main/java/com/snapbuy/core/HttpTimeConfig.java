package com.snapbuy.core;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.module.SimpleModule;
import java.io.IOException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoField;
import java.util.List;
import java.util.function.Function;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class HttpTimeConfig implements WebMvcConfigurer {
    private final ZoneId zone = ZoneId.systemDefault();

    @Override
    public void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
        // 只调整 HTTP 契约，诊断日志补写文件中的 LocalDateTime 仍是 UTC 原值。
        var times = new SimpleModule("business-http-time");
        times.addSerializer(LocalDateTime.class, encode(value -> value.atZone(zone)));
        times.addSerializer(Instant.class, encode(value -> value.atZone(zone)));
        times.addDeserializer(LocalDateTime.class, decode(LocalDateTime.class, ZonedDateTime::toLocalDateTime));
        times.addDeserializer(Instant.class, decode(Instant.class, ZonedDateTime::toInstant));
        for (var converter : converters) {
            if (converter instanceof MappingJackson2HttpMessageConverter json)
                json.setObjectMapper(json.getObjectMapper().copy().registerModule(times));
        }
    }

    private <T> JsonSerializer<T> encode(Function<T, ZonedDateTime> convert) {
        return new JsonSerializer<>() {
            @Override
            public void serialize(T value, JsonGenerator out, SerializerProvider provider) throws IOException {
                out.writeString(convert.apply(value).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
            }
        };
    }

    private <T> JsonDeserializer<T> decode(Class<T> type, Function<ZonedDateTime, T> convert) {
        return new JsonDeserializer<>() {
            @Override
            public T deserialize(JsonParser parser, DeserializationContext context) throws IOException {
                String text = parser.getValueAsString();
                if (text == null) return context.reportInputMismatch(type, "日期时间必须为字符串");
                if (text.isEmpty()) return null;
                try {
                    var parsed = DateTimeFormatter.ISO_DATE_TIME.parse(text);
                    if (parsed.isSupported(ChronoField.OFFSET_SECONDS))
                        return convert.apply(OffsetDateTime.from(parsed).atZoneSameInstant(zone));
                    // 页面时间选择器及旧客户端提交的是业务时区的本地时间。
                    var local = LocalDateTime.from(parsed);
                    if (zone.getRules().getValidOffsets(local).isEmpty())
                        return context.reportInputMismatch(type, "该时间在业务时区内不存在");
                    return convert.apply(local.atZone(zone));
                } catch (DateTimeException ex) {
                    return context.reportInputMismatch(type, "日期时间格式无效");
                }
            }
        };
    }
}

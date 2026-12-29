package com.snapbuy.core;

import com.fasterxml.jackson.databind.cfg.*;
import com.fasterxml.jackson.core.*;
import com.fasterxml.jackson.databind.*;
import com.fasterxml.jackson.databind.module.SimpleModule;
import java.io.IOException;
import com.fasterxml.jackson.databind.type.LogicalType;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class JsonContract {
    @Bean
    SimpleModule numericFlags() {
        var module = new SimpleModule("numeric-flags");
        var encode = new JsonSerializer<Boolean>() {
            @Override
            public void serialize(Boolean value, JsonGenerator out, SerializerProvider provider) throws IOException {
                out.writeNumber(value ? 1 : 0);
            }
        };
        var decode = new JsonDeserializer<Boolean>() {
            @Override
            public Boolean deserialize(JsonParser parser, DeserializationContext context) throws IOException {
                if (parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
                    int code = parser.getIntValue();
                    if (code == 0 || code == 1) return code == 1;
                }
                return context.reportInputMismatch(Boolean.class, "状态必须为数字 0 或 1");
            }
        };
        for (Class<Boolean> type : java.util.List.of(boolean.class, Boolean.class)) {
            module.addSerializer(type, encode);
            module.addDeserializer(type, decode);
        }
        return module;
    }

    @Bean
    Jackson2ObjectMapperBuilderCustomizer strictStrings() {
        return builder -> builder.postConfigurer(mapper -> {
            var strings = mapper.coercionConfigFor(LogicalType.Textual);
            for (var type : new CoercionInputShape[]{CoercionInputShape.Integer, CoercionInputShape.Float, CoercionInputShape.Boolean})
                strings.setCoercion(type, CoercionAction.Fail);
        });
    }
}

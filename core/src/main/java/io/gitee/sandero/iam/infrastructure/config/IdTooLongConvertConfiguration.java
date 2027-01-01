// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.config;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;

import java.io.IOException;

/**
 * <p>
 * 解决Long类型ID过长无法解析的问题
 * </p>
 *
 * @author sander 2024/06/27
 */
@Configuration
@ConditionalOnProperty(name = "io.gitee.sandero.iam.longNumber.enabled", havingValue = "true")
public class IdTooLongConvertConfiguration {

    private static final long MAX = (long) Math.pow(2, 53) - 1;

    /**
     * 解决前端无法处理大数字丢失精度问题，将Long和BigInteger转换成string
     *
     * @return MappingJackson2HttpMessageConverter
     */
    @Bean
    public MappingJackson2HttpMessageConverter mappingJackson2HttpMessageConverter(@Autowired ObjectMapper springObjectMapper) {
        // 在 Spring Boot 已自动配置好（含 JavaTimeModule 等）的 ObjectMapper 上复制并追加 Long 序列化器，
        // 避免 new ObjectMapper() 丢失 JavaTimeModule 导致 LocalDateTime 等类型无法序列化
        ObjectMapper objectMapper = springObjectMapper.copy();
        SimpleModule simpleModule = new SimpleModule();
        // 序列换成json时,将所有的long变成string 因为js中得数字类型会转换成BigNumber2(5,14)
        simpleModule.addSerializer(Long.TYPE, LongToStringSerializer.instance);
        simpleModule.addSerializer(Long.class, LongToStringSerializer.instance);
        objectMapper.registerModule(simpleModule);
        MappingJackson2HttpMessageConverter jackson2HttpMessageConverter = new MappingJackson2HttpMessageConverter();
        jackson2HttpMessageConverter.setObjectMapper(objectMapper);
        return jackson2HttpMessageConverter;
    }

    public static class LongToStringSerializer extends JsonSerializer<Long> {

        public static final LongToStringSerializer instance = new LongToStringSerializer();

        private LongToStringSerializer() {
        }

        @Override
        public void serialize(Long value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
            if (value == null) {
                return;
            }

            if (value >= MAX) {
                gen.writeString(value.toString());
            } else {
                gen.writeNumber(value);
            }
        }
    }

}

package com.snapbuy.core;

import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/** 在日志、调度器和连接池初始化之前，为整个服务设定业务时区。 */
public final class BusinessTimeZone implements EnvironmentPostProcessor {
    @Override
    public void postProcessEnvironment(ConfigurableEnvironment env, SpringApplication app) {
        String name = env.getRequiredProperty("snapbuy.time-zone");
        if (!ZoneId.getAvailableZoneIds().contains(name))
            throw new IllegalArgumentException("snapbuy.time-zone 必须是有效的 IANA 时区名：" + name);
        ZoneId zone = ZoneId.of(name);
        TimeZone.setDefault(TimeZone.getTimeZone(zone));

        // JDBC 驱动的时区不决定数据库 CURRENT_TIMESTAMP 所用的会话时区。
        String url = env.getRequiredProperty("spring.datasource.url");
        String sql;
        if (url.startsWith("jdbc:mysql:")) {
            var now = Instant.now();
            // 无后续时钟切换的地区可直接用偏移，避免要求 MySQL 安装时区表。
            String session = zone.getRules().nextTransition(now) == null
                    ? zone.getRules().getOffset(now).getId().replace("Z", "+00:00") : name;
            sql = "SET time_zone = '" + session + "'";
        } else if (url.startsWith("jdbc:h2:")) {
            sql = "SET TIME ZONE '" + name + "'";
        } else return;
        env.getPropertySources().addLast(new MapPropertySource("businessTimeZone",
                Map.of("spring.datasource.hikari.connection-init-sql", sql)));
    }
}

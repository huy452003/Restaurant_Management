package com.app.config;

import com.zaxxer.hikari.HikariDataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.util.StringUtils;

import javax.sql.DataSource;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * Providers such as Render expose the database as
 * {@code postgresql://user:password@host:port/dbname} (via DATABASE_URL or
 * DB_JDBC_URL), while JDBC requires {@code jdbc:postgresql://host:port/dbname}
 * plus separate credentials. Normalize both forms here.
 */
@Configuration
public class DataSourceConfig {

    record Parsed(String jdbcUrl, String username, String password) {
    }

    @Bean
    public DataSource dataSource(
            Environment env,
            @Value("${spring.datasource.url:}") String url,
            @Value("${spring.datasource.username:}") String username,
            @Value("${spring.datasource.password:}") String password,
            @Value("${spring.datasource.driver-class-name:org.postgresql.Driver}") String driverClassName,
            @Value("${spring.datasource.hikari.connection-timeout:30000}") long connectionTimeout,
            @Value("${spring.datasource.hikari.minimum-idle:5}") int minimumIdle,
            @Value("${spring.datasource.hikari.maximum-pool-size:10}") int maximumPoolSize,
            @Value("${spring.datasource.hikari.idle-timeout:300000}") long idleTimeout,
            @Value("${spring.datasource.hikari.max-lifetime:600000}") long maxLifetime) {
        String databaseUrl = firstPresent(env.getProperty("DATABASE_URL"), System.getenv("DATABASE_URL"));
        String resolvedUrl = firstPresent(databaseUrl, url);
        String resolvedUsername = username;
        String resolvedPassword = password;

        if (resolvedUrl != null && !resolvedUrl.startsWith("jdbc:")) {
            Parsed parsed = parse(resolvedUrl);
            resolvedUrl = parsed.jdbcUrl();
            if (!StringUtils.hasText(resolvedUsername)) {
                resolvedUsername = parsed.username();
            }
            if (!StringUtils.hasText(resolvedPassword)) {
                resolvedPassword = parsed.password();
            }
        }

        HikariDataSource dataSource = new HikariDataSource();
        dataSource.setJdbcUrl(resolvedUrl);
        dataSource.setUsername(resolvedUsername);
        dataSource.setPassword(resolvedPassword);
        dataSource.setDriverClassName(driverClassName);
        dataSource.setConnectionTimeout(connectionTimeout);
        dataSource.setMinimumIdle(minimumIdle);
        dataSource.setMaximumPoolSize(maximumPoolSize);
        dataSource.setIdleTimeout(idleTimeout);
        dataSource.setMaxLifetime(maxLifetime);
        return dataSource;
    }

    static Parsed parse(String rawUrl) {
        URI uri = URI.create(rawUrl.trim());
        StringBuilder jdbcUrl = new StringBuilder("jdbc:postgresql://");
        jdbcUrl.append(uri.getHost());
        jdbcUrl.append(':').append(uri.getPort() > 0 ? uri.getPort() : 5432);
        jdbcUrl.append(uri.getPath());
        if (uri.getQuery() != null && !uri.getQuery().isEmpty()) {
            jdbcUrl.append('?').append(uri.getQuery());
        }

        String username = null;
        String password = null;
        String userInfo = uri.getUserInfo();
        if (userInfo != null) {
            int separator = userInfo.indexOf(':');
            if (separator >= 0) {
                username = decode(userInfo.substring(0, separator));
                password = decode(userInfo.substring(separator + 1));
            } else {
                username = decode(userInfo);
            }
        }
        return new Parsed(jdbcUrl.toString(), username, password);
    }

    private static String firstPresent(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }

    private static String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}

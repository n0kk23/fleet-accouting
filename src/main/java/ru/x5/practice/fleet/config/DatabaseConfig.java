package ru.x5.practice.fleet.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration
public class DatabaseConfig {

    private static final String DEFAULT_URL = "postgresql://app:app@localhost:5432/app";

    @Bean
    public DataSource dataSource(Environment env) {
        var url = URI.create(env.getProperty("DATABASE_URL", DEFAULT_URL));
        var config = new HikariConfig();
        config.setJdbcUrl(jdbcUrl(url));

        var userInfo = url.getUserInfo();
        if (userInfo != null) {
            var colon = userInfo.indexOf(':');
            config.setUsername(colon < 0 ? userInfo : userInfo.substring(0, colon));
            if (colon >= 0) {
                config.setPassword(userInfo.substring(colon + 1));
            }
        }

        config.setConnectionTimeout(5_000);
        return new HikariDataSource(config);
    }

    private static String jdbcUrl(URI url) {
        var host = url.getHost() == null ? "localhost" : url.getHost();
        var port = url.getPort() < 0 ? 5432 : url.getPort();
        var query = url.getRawQuery() == null ? "" : "?" + url.getRawQuery();
        return "jdbc:postgresql://" + host + ":" + port + url.getRawPath() + query;
    }
}

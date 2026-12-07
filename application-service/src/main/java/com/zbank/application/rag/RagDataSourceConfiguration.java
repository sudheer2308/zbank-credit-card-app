package com.zbank.application.rag;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import javax.sql.DataSource;

@Configuration
@ConditionalOnProperty(name = "rag.enabled", havingValue = "true", matchIfMissing = true)
public class RagDataSourceConfiguration {
    @Bean(name = "ragJdbcTemplate")
    JdbcTemplate ragJdbcTemplate(
            @Value("${rag.datasource.url}") String url,
            @Value("${rag.datasource.username}") String username,
            @Value("${rag.datasource.password}") String password) {
        DriverManagerDataSource dataSource = new DriverManagerDataSource();
        dataSource.setDriverClassName("org.postgresql.Driver");
        dataSource.setUrl(url);
        dataSource.setUsername(username);
        dataSource.setPassword(password);
        return new JdbcTemplate(dataSource);
    }

    @Bean(name = "ragTransactionManager")
    PlatformTransactionManager ragTransactionManager(@Qualifier("ragJdbcTemplate") JdbcTemplate template) {
        return new DataSourceTransactionManager(template.getDataSource());
    }
}

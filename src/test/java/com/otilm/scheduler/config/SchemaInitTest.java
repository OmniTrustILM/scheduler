package com.otilm.scheduler.config;

import java.sql.DriverManager;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SchemaInitTest {

    @Test
    void schemaOwnerCanReuseItsSchemaWithoutPermissionToCreateSchemas() throws SQLException {
        String url = "jdbc:h2:mem:restricted;MODE=PostgreSQL";
        try (var admin = DriverManager.getConnection(url, "sa", ""); var statement = admin.createStatement()) {
            statement.execute("CREATE USER app PASSWORD ''");
            statement.execute("CREATE SCHEMA custom_scheduler AUTHORIZATION app");
            var app = new DriverManagerDataSource(url, "app", "");

            var existing = new SchemaInit.SchemaInitBean(app, "custom_scheduler");
            assertDoesNotThrow(existing::afterPropertiesSet);

            var missing = new SchemaInit.SchemaInitBean(app, "missing");
            var failure = assertThrows(RuntimeException.class, missing::afterPropertiesSet);
            assertInstanceOf(SQLException.class, failure.getCause());
        }
    }

    @Test
    void createsTheConfiguredSchemaOnFirstStartup() throws SQLException {
        var dataSource = new DriverManagerDataSource("jdbc:h2:mem:fresh;MODE=PostgreSQL", "sa", "");
        try (var conn = dataSource.getConnection(); var statement = conn.createStatement()) {
            new SchemaInit.SchemaInitBean(dataSource, "custom_scheduler").afterPropertiesSet();

            assertDoesNotThrow(() -> statement.execute("CREATE TABLE custom_scheduler.jobs (id INT)"));
        }
    }
}

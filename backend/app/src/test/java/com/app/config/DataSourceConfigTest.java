package com.app.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class DataSourceConfigTest {

    @Test
    void parsesRenderPostgresUrl() {
        DataSourceConfig.Parsed parsed = DataSourceConfig.parse(
                "postgresql://restaurent_management_db_user:secret%40pass@dpg-example-a:5432/restaurent_management_db?sslmode=require");

        assertEquals(
                "jdbc:postgresql://dpg-example-a:5432/restaurent_management_db?sslmode=require",
                parsed.jdbcUrl());
        assertEquals("restaurent_management_db_user", parsed.username());
        assertEquals("secret@pass", parsed.password());
    }

    @Test
    void usesDefaultPostgresPortWhenOmitted() {
        DataSourceConfig.Parsed parsed = DataSourceConfig.parse("postgresql://user:pass@db.example.com/mydb");

        assertEquals("jdbc:postgresql://db.example.com:5432/mydb", parsed.jdbcUrl());
        assertEquals("user", parsed.username());
        assertEquals("pass", parsed.password());
    }

    @Test
    void allowsUrlWithoutCredentials() {
        DataSourceConfig.Parsed parsed = DataSourceConfig.parse("postgres://db.example.com/mydb");

        assertEquals("jdbc:postgresql://db.example.com:5432/mydb", parsed.jdbcUrl());
        assertNull(parsed.username());
        assertNull(parsed.password());
    }
}

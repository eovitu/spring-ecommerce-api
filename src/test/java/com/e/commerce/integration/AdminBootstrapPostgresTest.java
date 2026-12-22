package com.e.commerce.integration;

import com.e.commerce.config.AdminBootstrap;
import com.e.commerce.repository.UserRepository;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
        "spring.rabbitmq.dynamic=false",
        "jobs.stock-expiration.initial-delay=3600000",
        "jobs.outbox.initial-delay=3600000",
        "ADMIN_EMAIL=admin@example.com",
        "ADMIN_PASSWORD=Admin@Test123"
})
@Testcontainers
class AdminBootstrapPostgresTest {
    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("security.jwt.secret-key", () -> "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");
        registry.add("security.webhook.secret", () -> "integration-webhook-secret");
        registry.add("spring.rabbitmq.password", () -> "integration-rabbit-password");
        registry.add("spring.rabbitmq.port", () -> "1");
    }

    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AdminBootstrap adminBootstrap;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private Validator validator;

    @BeforeEach
    void removeUsers() {
        jdbcTemplate.update("DELETE FROM tb_user");
    }

    @Test
    void createsOneAdminEvenWhenRunTwice() {
        adminBootstrap.run(null);
        adminBootstrap.run(null);

        assertEquals(1, count("SELECT COUNT(*) FROM tb_user WHERE role = 'ADMIN'"));
        assertEquals(1, count("SELECT COUNT(*) FROM tb_user"));
        String hash = jdbcTemplate.queryForObject("SELECT password FROM tb_user", String.class);
        assertTrue(passwordEncoder.matches("Admin@Test123", hash));
    }

    @Test
    void neverPromotesAnExistingAccount() {
        jdbcTemplate.update("INSERT INTO tb_user(id,name,email,password,role,created_at,updated_at) "
                + "VALUES (?,?,?,?,?,now(),now())", UUID.randomUUID(), "Cliente", "admin@example.com", "hash", "USER");

        adminBootstrap.run(null);

        assertEquals(0, count("SELECT COUNT(*) FROM tb_user WHERE role = 'ADMIN'"));
        assertEquals("hash", jdbcTemplate.queryForObject("SELECT password FROM tb_user", String.class));
    }

    @Test
    void doesNothingWithoutBothVariablesAndRejectsWeakPassword() {
        bootstrap("other@example.com", "").run(null);
        bootstrap("", "Admin@Test123").run(null);
        assertThrows(IllegalStateException.class, () -> bootstrap("other@example.com", "weak").run(null));

        assertEquals(0, count("SELECT COUNT(*) FROM tb_user"));
    }

    private AdminBootstrap bootstrap(String email, String password) {
        return new AdminBootstrap(userRepository, passwordEncoder, validator, email, password);
    }

    private int count(String sql) {
        return jdbcTemplate.queryForObject(sql, Integer.class);
    }
}

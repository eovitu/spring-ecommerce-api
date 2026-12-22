package com.e.commerce.integration;

import com.e.commerce.config.DemoDataSeeder;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.rabbitmq.dynamic=false",
        "jobs.stock-expiration.initial-delay=3600000",
        "jobs.outbox.initial-delay=3600000"
})
@ActiveProfiles("demo")
@Testcontainers
class DemoProfileHttpTest {
    private static final String LOGIN = "{\"email\":\"demo@example.com\",\"password\":\"Demo@2026\"}";

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine");

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
        registry.add("security.jwt.secret-key", () -> "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=");
        registry.add("security.webhook.secret", () -> "integration-webhook-secret");
        registry.add("RABBITMQ_URL", () -> "amqp://guest:guest@localhost:1");
    }

    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private DemoDataSeeder seeder;
    @LocalServerPort private int port;

    @Test
    void servesDocsWithoutLoginAndExplainsHowToTest() throws Exception {
        assertEquals(200, send("GET", "/swagger-ui/index.html", null, null).statusCode());
        var docs = send("GET", "/v3/api-docs", null, null);
        assertEquals(200, docs.statusCode());
        assertTrue(docs.body().contains("bearerAuth"));
        assertTrue(docs.body().contains("demo@example.com"));
        assertEquals(403, send("GET", "/orders", null, null).statusCode());
    }

    @Test
    void seedingAgainDoesNotDuplicateData() {
        seeder.run(null);

        assertEquals(1, count("SELECT COUNT(*) FROM tb_user WHERE email = 'demo@example.com' AND role = 'USER'"));
        assertEquals(4, count("SELECT COUNT(*) FROM product"));
        assertEquals(4, count("SELECT COUNT(*) FROM stock WHERE total_quantity = 100"));
    }

    @Test
    void visitorCanOrderButCannotChangeTheSharedAccount() throws Exception {
        String token = token();
        UUID product = jdbcTemplate.queryForObject("SELECT id FROM product LIMIT 1", UUID.class);
        UUID user = jdbcTemplate.queryForObject(
                "SELECT id FROM tb_user WHERE email = 'demo@example.com'", UUID.class);

        assertEquals(201, send("POST", "/orders",
                "{\"items\":[{\"productId\":\"" + product + "\",\"quantity\":2}]}", token).statusCode());
        assertEquals(2, count("SELECT SUM(reserved_quantity) FROM stock"));

        assertEquals(403, send("PUT", "/api/v1/users/" + user, "{\"name\":\"Outro\",\"email\":\"demo@example.com\","
                + "\"password\":\"Trocada@123\",\"currentPassword\":\"Demo@2026\"}", token).statusCode());
        assertEquals(200, send("POST", "/auth/login", LOGIN, null).statusCode());
        assertEquals(403, send("GET", "/api/v1/users", null, token).statusCode());
    }

    @Test
    void loginLimitUsesTheVisitorIpBehindCloudflare() throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/auth/login"))
                .header("Content-Type", "application/json")
                .header("X-Forwarded-For", "198.51.100.1, 203.0.113.9, 172.69.39.126, 10.0.0.1")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"email\":\"absent@example.com\",\"password\":\"Wrong@123\"}"))
                .build();

        assertEquals(401, HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString()).statusCode());

        assertEquals(1, attemptsFrom("203.0.113.9"));
        assertEquals(0, attemptsFrom("172.69.39.126"));
        assertEquals(0, attemptsFrom("198.51.100.1"));
    }

    private int attemptsFrom(String ip) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM login_attempt "
                + "WHERE key_hash = encode(sha256(convert_to('login:ip:' || ?, 'UTF8')), 'hex')", Integer.class, ip);
    }

    private String token() throws Exception {
        return send("POST", "/auth/login", LOGIN, null).body().replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
    }

    private HttpResponse<String> send(String method, String path, String body, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private int count(String sql) {
        return jdbcTemplate.queryForObject(sql, Integer.class);
    }
}

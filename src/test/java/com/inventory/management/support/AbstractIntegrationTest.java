package com.inventory.management.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;

import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base class for integration tests. A single PostgreSQL container is shared by all test classes
 * (singleton container pattern); the schema is created by Liquibase from a clean database, which
 * also verifies that all migrations apply. Tests isolate their data by creating fresh users and
 * businesses instead of truncating tables.
 */
@Tag("integration")
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest {

    protected static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("inventory")
            .withUsername("inventory")
            .withPassword("inventory");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    // ------------------------------------------------------------------ fixtures

    protected TestUser registerUser(String namePrefix) throws Exception {
        String email = namePrefix + "-" + UUID.randomUUID() + "@example.com";
        JsonNode body = call(post("/api/v1/auth/register"), null,
                Map.of("email", email, "password", "S3cure-password", "fullName", namePrefix), 201);
        return new TestUser(body.at("/user/id").asLong(), email, body.get("accessToken").asText());
    }

    protected Long createBusiness(TestUser manager, String name) throws Exception {
        return call(post("/api/v1/businesses"), manager, Map.of("name", name), 201).get("id").asLong();
    }

    protected void addMember(TestUser manager, Long businessId, TestUser member, String role) throws Exception {
        call(post("/api/v1/businesses/{id}/members", businessId), manager,
                Map.of("email", member.email(), "role", role), 201);
    }

    // ------------------------------------------------------------------ HTTP helpers

    protected JsonNode getJson(String url, TestUser user, int expectedStatus, Object... vars) throws Exception {
        return call(get(url, vars), user, null, expectedStatus);
    }

    protected JsonNode postJson(String url, TestUser user, Object body, int expectedStatus, Object... vars) throws Exception {
        return call(post(url, vars), user, body, expectedStatus);
    }

    protected JsonNode putJson(String url, TestUser user, Object body, int expectedStatus, Object... vars) throws Exception {
        return call(put(url, vars), user, body, expectedStatus);
    }

    protected JsonNode patchJson(String url, TestUser user, Object body, int expectedStatus, Object... vars) throws Exception {
        return call(patch(url, vars), user, body, expectedStatus);
    }

    protected JsonNode deleteJson(String url, TestUser user, int expectedStatus, Object... vars) throws Exception {
        return call(delete(url, vars), user, null, expectedStatus);
    }

    protected JsonNode call(MockHttpServletRequestBuilder request, TestUser user, Object body, int expectedStatus)
            throws Exception {
        if (user != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + user.token());
        }
        if (body != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsBytes(body));
        }
        MvcResult result = mockMvc.perform(request).andExpect(status().is(expectedStatus)).andReturn();
        String content = result.getResponse().getContentAsString();
        return content.isBlank() ? objectMapper.nullNode() : objectMapper.readTree(content);
    }

    public record TestUser(Long id, String email, String token) {
    }
}

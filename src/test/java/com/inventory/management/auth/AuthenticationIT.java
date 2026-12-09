package com.inventory.management.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.management.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class AuthenticationIT extends AbstractIntegrationTest {

    @Test
    void registerThenLoginReturnsUsableToken() throws Exception {
        TestUser user = registerUser("alice");

        JsonNode login = postJson("/api/v1/auth/login", null,
                Map.of("email", user.email().toUpperCase(), "password", "S3cure-password"), 200);

        assertThat(login.get("tokenType").asText()).isEqualTo("Bearer");
        TestUser loggedIn = new TestUser(user.id(), user.email(), login.get("accessToken").asText());
        JsonNode me = getJson("/api/v1/users/me", loggedIn, 200);
        assertThat(me.get("email").asText()).isEqualTo(user.email());
        assertThat(me.has("passwordHash")).isFalse();
    }

    @Test
    void duplicateEmailIsRejected() throws Exception {
        TestUser user = registerUser("bob");

        JsonNode error = postJson("/api/v1/auth/register", null,
                Map.of("email", user.email(), "password", "another-password", "fullName", "Bob"), 409);

        assertThat(error.get("code").asText()).isEqualTo("CONFLICT");
    }

    @Test
    void wrongPasswordAndUnknownEmailBothReturn401() throws Exception {
        TestUser user = registerUser("carol");

        JsonNode wrongPassword = postJson("/api/v1/auth/login", null,
                Map.of("email", user.email(), "password", "wrong-password"), 401);
        JsonNode unknownUser = postJson("/api/v1/auth/login", null,
                Map.of("email", "nobody-" + user.email(), "password", "wrong-password"), 401);

        assertThat(wrongPassword.get("code").asText()).isEqualTo("INVALID_CREDENTIALS");
        assertThat(unknownUser.get("message").asText()).isEqualTo(wrongPassword.get("message").asText());
    }

    @Test
    void invalidRegistrationPayloadReturnsFieldViolations() throws Exception {
        JsonNode error = postJson("/api/v1/auth/register", null,
                Map.of("email", "not-an-email", "password", "short", "fullName", ""), 400);

        assertThat(error.get("code").asText()).isEqualTo("VALIDATION_FAILED");
        assertThat(error.get("violations")).extracting(v -> v.get("field").asText())
                .contains("email", "password", "fullName");
    }
}

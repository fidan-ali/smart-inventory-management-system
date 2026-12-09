package com.inventory.management.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class JwtServiceTest {

    private static final String SECRET = "unit-test-secret-key-with-at-least-32-chars";

    private final Instant now = Instant.parse("2026-01-01T10:00:00Z");

    @Test
    void issuedTokenRoundTrips() {
        JwtService service = service(SECRET, "issuer", Duration.ofHours(1), now);

        var token = service.issue(42L, "a@b.com");

        assertThat(service.parse(token.token())).hasValueSatisfying(user -> {
            assertThat(user.id()).isEqualTo(42L);
            assertThat(user.email()).isEqualTo("a@b.com");
        });
        assertThat(token.expiresInSeconds()).isEqualTo(3600);
    }

    @Test
    void expiredTokenIsRejected() {
        String token = service(SECRET, "issuer", Duration.ofMinutes(5), now).issue(1L, "a@b.com").token();

        JwtService later = service(SECRET, "issuer", Duration.ofMinutes(5), now.plus(Duration.ofMinutes(6)));

        assertThat(later.parse(token)).isEmpty();
    }

    @Test
    void tokensFromAnotherKeyOrIssuerAreRejected() {
        String foreignKey = service("another-secret-key-with-at-least-32-chars!", "issuer", Duration.ofHours(1), now)
                .issue(1L, "a@b.com").token();
        String foreignIssuer = service(SECRET, "someone-else", Duration.ofHours(1), now).issue(1L, "a@b.com").token();
        JwtService service = service(SECRET, "issuer", Duration.ofHours(1), now);

        assertThat(service.parse(foreignKey)).isEmpty();
        assertThat(service.parse(foreignIssuer)).isEmpty();
        assertThat(service.parse("garbage")).isEmpty();
        assertThat(service.parse("")).isEmpty();
    }

    private JwtService service(String secret, String issuer, Duration ttl, Instant at) {
        return new JwtService(new JwtProperties(secret, ttl, issuer), Clock.fixed(at, ZoneOffset.UTC));
    }
}

package com.inventory.management.security;

/**
 * Principal stored in the security context for requests carrying a valid JWT.
 * Business-level roles are not part of the token: they are resolved per request from
 * business memberships, so revoking a membership takes effect immediately.
 */
public record AuthenticatedUser(Long id, String email) {
}

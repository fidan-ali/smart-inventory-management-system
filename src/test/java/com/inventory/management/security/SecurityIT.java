package com.inventory.management.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.management.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityIT extends AbstractIntegrationTest {

    @Test
    void protectedEndpointWithoutTokenReturns401() throws Exception {
        JsonNode error = getJson("/api/v1/businesses", null, 401);

        assertThat(error.get("code").asText()).isEqualTo("UNAUTHORIZED");
    }

    @Test
    void tamperedTokenReturns401() throws Exception {
        TestUser user = registerUser("mallory");
        TestUser forged = new TestUser(user.id(), user.email(), user.token() + "x");

        getJson("/api/v1/users/me", forged, 401);
    }

    @Test
    void creatorBecomesManagerAndEmployeeCannotPerformManagerActions() throws Exception {
        TestUser manager = registerUser("manager");
        TestUser employee = registerUser("employee");
        Long businessId = createBusiness(manager, "Corner Cafe");
        addMember(manager, businessId, employee, "EMPLOYEE");

        JsonNode asEmployee = getJson("/api/v1/businesses/{id}", employee, 200, businessId);
        assertThat(asEmployee.get("myRole").asText()).isEqualTo("EMPLOYEE");

        JsonNode error = putJson("/api/v1/businesses/{id}", employee, Map.of("name", "Hijacked"), 403, businessId);
        assertThat(error.get("code").asText()).isEqualTo("FORBIDDEN");
        postJson("/api/v1/businesses/{id}/members", employee,
                Map.of("email", employee.email(), "role", "MANAGER"), 403, businessId);
    }

    @Test
    void nonMemberCannotSeeOrJoinBusiness() throws Exception {
        TestUser owner = registerUser("owner");
        TestUser outsider = registerUser("outsider");
        Long businessId = createBusiness(owner, "Private Bakery");

        getJson("/api/v1/businesses/{id}", outsider, 403, businessId);
        getJson("/api/v1/businesses/{id}/members", outsider, 403, businessId);
        postJson("/api/v1/businesses/{id}/members", outsider,
                Map.of("email", outsider.email(), "role", "MANAGER"), 403, businessId);
        assertThat(getJson("/api/v1/businesses", outsider, 200)).isEmpty();
    }

    @Test
    void lastManagerCannotBeRemovedOrDemoted() throws Exception {
        TestUser manager = registerUser("solo-manager");
        Long businessId = createBusiness(manager, "Solo Diner");

        deleteJson("/api/v1/businesses/{id}/members/{userId}", manager, 422, businessId, manager.id());
        patchJson("/api/v1/businesses/{id}/members/{userId}", manager, Map.of("role", "EMPLOYEE"), 422,
                businessId, manager.id());
    }
}

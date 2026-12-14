package com.inventory.management.devtools;

import com.inventory.management.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

import java.util.Map;

/**
 * The sample data endpoint must not exist unless explicitly enabled.
 */
class SampleSalesDisabledIT extends AbstractIntegrationTest {

    @Test
    void endpointDoesNotExistByDefault() throws Exception {
        TestUser manager = registerUser("sample-disabled");
        Long businessId = createBusiness(manager, "Disabled Cafe");

        postJson("/api/v1/dev/businesses/{b}/sample-sales", manager, Map.of("days", 14), 404, businessId);
    }
}

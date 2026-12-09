package com.inventory.management.supplier;

import com.fasterxml.jackson.databind.JsonNode;
import com.inventory.management.support.InventoryFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SupplierIT extends InventoryFixtures {

    private TestUser manager;
    private TestUser employee;
    private Long businessId;

    @BeforeEach
    void setUp() throws Exception {
        manager = registerUser("supplier-manager");
        employee = registerUser("supplier-employee");
        businessId = createBusiness(manager, "Supplier Cafe");
        addMember(manager, businessId, employee, "EMPLOYEE");
    }

    @Test
    void supplierLifecycleAndProductAssociation() throws Exception {
        Long beans = createProduct(manager, businessId, "Coffee Beans", "g");
        JsonNode supplier = postJson("/api/v1/businesses/{b}/suppliers", manager, Map.of(
                "name", "Roasters Ltd", "contactPerson", "Aysel", "email", "orders@roasters.example",
                "phone", "+994501234567"), 201, businessId);
        Long supplierId = supplier.get("id").asLong();

        JsonNode linked = putJson("/api/v1/businesses/{b}/suppliers/{s}/products/{p}", manager, null, 200,
                businessId, supplierId, beans);
        assertThat(linked.at("/products/0/name").asText()).isEqualTo("Coffee Beans");

        JsonNode forProduct = getJson("/api/v1/businesses/{b}/products/{p}/suppliers", employee, 200, businessId, beans);
        assertThat(forProduct).hasSize(1);
        assertThat(forProduct.get(0).get("email").asText()).isEqualTo("orders@roasters.example");

        JsonNode updated = putJson("/api/v1/businesses/{b}/suppliers/{s}", manager,
                Map.of("name", "Roasters Ltd", "phone", "+994559999999"), 200, businessId, supplierId);
        assertThat(updated.get("phone").asText()).isEqualTo("+994559999999");
        assertThat(updated.has("email")).isFalse();

        deleteJson("/api/v1/businesses/{b}/suppliers/{s}/products/{p}", manager, 200, businessId, supplierId, beans);
        assertThat(getJson("/api/v1/businesses/{b}/products/{p}/suppliers", manager, 200, businessId, beans)).isEmpty();

        deleteJson("/api/v1/businesses/{b}/suppliers/{s}", manager, 204, businessId, supplierId);
        getJson("/api/v1/businesses/{b}/suppliers/{s}", manager, 404, businessId, supplierId);
    }

    @Test
    void employeesCanReadButNotModifySuppliers() throws Exception {
        postJson("/api/v1/businesses/{b}/suppliers", employee, Map.of("name", "Nope"), 403, businessId);
        postJson("/api/v1/businesses/{b}/suppliers", manager, Map.of("name", "Dairy Co"), 201, businessId);
        postJson("/api/v1/businesses/{b}/suppliers", manager, Map.of("name", "dairy co"), 409, businessId);

        assertThat(getJson("/api/v1/businesses/{b}/suppliers", employee, 200, businessId).get("totalElements").asInt())
                .isEqualTo(1);
    }

    @Test
    void suppliersAndProductsCannotBeMixedAcrossBusinesses() throws Exception {
        TestUser other = registerUser("other-supplier");
        Long otherBusiness = createBusiness(other, "Other Cafe");
        Long foreignProduct = createProduct(other, otherBusiness, "Foreign Sugar", "g");
        Long foreignSupplier = postJson("/api/v1/businesses/{b}/suppliers", other, Map.of("name", "Foreign Ltd"), 201,
                otherBusiness).get("id").asLong();
        Long mySupplier = postJson("/api/v1/businesses/{b}/suppliers", manager, Map.of("name", "Mine"), 201, businessId)
                .get("id").asLong();

        putJson("/api/v1/businesses/{b}/suppliers/{s}/products/{p}", manager, null, 404, businessId, mySupplier,
                foreignProduct);
        getJson("/api/v1/businesses/{b}/suppliers/{s}", manager, 404, businessId, foreignSupplier);
        getJson("/api/v1/businesses/{b}/suppliers", other, 403, businessId);
        deleteJson("/api/v1/businesses/{b}/suppliers/{s}", other, 403, businessId, mySupplier);
    }
}

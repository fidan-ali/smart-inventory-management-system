package com.inventory.management.devtools;

import com.inventory.management.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Development-only. The endpoint does not exist unless {@code app.dev.sample-data.enabled=true}
 * (environment variable {@code SAMPLE_DATA_ENABLED=true}).
 */
@RestController
@RequestMapping("/api/v1/dev/businesses/{businessId}")
@Tag(name = "Dev tools (sample data)")
@ConditionalOnProperty(prefix = "app.dev.sample-data", name = "enabled", havingValue = "true")
public class SampleSalesController {

    private final SampleSalesService service;

    public SampleSalesController(SampleSalesService service) {
        this.service = service;
    }

    @PostMapping("/sample-sales")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "DEV ONLY: generate months of back-dated sample sales (MANAGER)",
            description = "Creates sales for the past days through the normal sale and stock code, restocking and "
                    + "occasionally simulating stock-outs, then back-dates them. Generated sales and stock movements "
                    + "have sample=true and a SAMPLE note. Only allowed for a business that has no sales and no stock "
                    + "movements other than initial stock; alerts raised during generation are discarded.")
    public SampleSalesResponse generate(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                        @Valid @RequestBody(required = false) SampleSalesRequest request) {
        return service.generate(businessId, user.id(), request == null ? new SampleSalesRequest(null, null) : request);
    }
}

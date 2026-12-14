package com.inventory.management.business.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateBusinessRequest(@NotBlank @Size(max = 150) String name, @Size(max = 1000) String description,
                                    @Size(max = 64) String timeZone) {
}

package com.inventory.management.business.dto;

import com.inventory.management.business.BusinessRole;
import jakarta.validation.constraints.NotNull;

public record UpdateMemberRoleRequest(@NotNull BusinessRole role) {
}

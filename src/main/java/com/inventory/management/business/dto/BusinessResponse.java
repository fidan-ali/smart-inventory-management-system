package com.inventory.management.business.dto;

import com.inventory.management.business.BusinessRole;

import java.time.Instant;

public record BusinessResponse(Long id, String name, String description, String timeZone, BusinessRole myRole, Instant createdAt) {
}

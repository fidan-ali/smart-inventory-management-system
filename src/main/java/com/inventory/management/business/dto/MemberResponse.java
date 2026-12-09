package com.inventory.management.business.dto;

import com.inventory.management.business.BusinessRole;

import java.time.Instant;

public record MemberResponse(Long userId, String email, String fullName, BusinessRole role, Instant joinedAt) {
}

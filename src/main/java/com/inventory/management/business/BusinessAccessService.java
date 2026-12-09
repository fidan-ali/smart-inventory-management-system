package com.inventory.management.business;

import com.inventory.management.common.exception.ForbiddenException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Central tenant guard. Every service operating on business-owned data calls one of these
 * methods before touching the data, so isolation does not depend on controllers.
 * <p>
 * A non-member gets 403 regardless of whether the business exists, so business ids
 * cannot be probed.
 */
@Service
@Transactional(readOnly = true)
public class BusinessAccessService {

    private final BusinessMembershipRepository membershipRepository;

    public BusinessAccessService(BusinessMembershipRepository membershipRepository) {
        this.membershipRepository = membershipRepository;
    }

    public BusinessMembership requireMember(Long businessId, Long userId) {
        return membershipRepository.findByBusinessIdAndUserId(businessId, userId)
                .orElseThrow(() -> new ForbiddenException("You are not a member of this business"));
    }

    public BusinessMembership requireManager(Long businessId, Long userId) {
        BusinessMembership membership = requireMember(businessId, userId);
        if (!membership.isManager()) {
            throw new ForbiddenException("This operation requires the MANAGER role");
        }
        return membership;
    }
}

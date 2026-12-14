package com.inventory.management.business;

import com.inventory.management.business.dto.BusinessResponse;
import com.inventory.management.business.dto.MemberResponse;
import org.springframework.stereotype.Component;

@Component
public class BusinessMapper {

    public BusinessResponse toResponse(BusinessMembership membership) {
        Business business = membership.getBusiness();
        return new BusinessResponse(business.getId(), business.getName(), business.getDescription(),
                business.getTimeZone(), membership.getRole(), business.getCreatedAt());
    }

    public MemberResponse toMemberResponse(BusinessMembership membership) {
        return new MemberResponse(membership.getUser().getId(), membership.getUser().getEmail(),
                membership.getUser().getFullName(), membership.getRole(), membership.getCreatedAt());
    }
}

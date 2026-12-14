package com.inventory.management.business;

import com.inventory.management.auth.AuthService;
import com.inventory.management.business.dto.AddMemberRequest;
import com.inventory.management.business.dto.BusinessResponse;
import com.inventory.management.business.dto.CreateBusinessRequest;
import com.inventory.management.business.dto.MemberResponse;
import com.inventory.management.business.dto.UpdateBusinessRequest;
import com.inventory.management.common.exception.BusinessRuleException;
import com.inventory.management.common.exception.ConflictException;
import com.inventory.management.common.exception.ResourceNotFoundException;
import com.inventory.management.common.web.TimeZones;
import com.inventory.management.user.User;
import com.inventory.management.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BusinessService {

    private final BusinessRepository businessRepository;
    private final BusinessMembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final BusinessAccessService access;
    private final BusinessMapper mapper;

    public BusinessService(BusinessRepository businessRepository, BusinessMembershipRepository membershipRepository,
                           UserRepository userRepository, BusinessAccessService access, BusinessMapper mapper) {
        this.businessRepository = businessRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.access = access;
        this.mapper = mapper;
    }

    /**
     * Creates a business; the creator automatically becomes its first MANAGER.
     */
    @Transactional
    public BusinessResponse create(Long userId, CreateBusinessRequest request) {
        User creator = userRepository.findById(userId).orElseThrow(() -> ResourceNotFoundException.of("User", userId));
        Business business = businessRepository.save(new Business(request.name().trim(), request.description(), userId,
                TimeZones.parse(request.timeZone()).getId()));
        BusinessMembership membership = membershipRepository.save(
                new BusinessMembership(business, creator, BusinessRole.MANAGER));
        return mapper.toResponse(membership);
    }

    @Transactional(readOnly = true)
    public List<BusinessResponse> listMine(Long userId) {
        return membershipRepository.findAllByUserId(userId).stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public BusinessResponse get(Long businessId, Long userId) {
        return mapper.toResponse(access.requireMember(businessId, userId));
    }

    @Transactional
    public BusinessResponse update(Long businessId, Long userId, UpdateBusinessRequest request) {
        BusinessMembership membership = access.requireManager(businessId, userId);
        Business business = membership.getBusiness();
        business.setName(request.name().trim());
        business.setDescription(request.description());
        if (request.timeZone() != null && !request.timeZone().isBlank()) {
            business.setTimeZone(TimeZones.parse(request.timeZone()).getId());
        }
        businessRepository.flush();
        return mapper.toResponse(membership);
    }

    @Transactional(readOnly = true)
    public List<MemberResponse> listMembers(Long businessId, Long userId) {
        access.requireMember(businessId, userId);
        return membershipRepository.findAllByBusinessId(businessId).stream().map(mapper::toMemberResponse).toList();
    }

    /**
     * Adds an already registered user to the business. Users join by being invited by a manager;
     * nobody can add themselves to a business they do not manage.
     */
    @Transactional
    public MemberResponse addMember(Long businessId, Long userId, AddMemberRequest request) {
        BusinessMembership managerMembership = access.requireManager(businessId, userId);
        User user = userRepository.findByEmail(AuthService.normalizeEmail(request.email()))
                .orElseThrow(() -> new ResourceNotFoundException("No registered user with email " + request.email()));
        if (membershipRepository.findByBusinessIdAndUserId(businessId, user.getId()).isPresent()) {
            throw new ConflictException("User is already a member of this business");
        }
        BusinessMembership membership = membershipRepository.save(
                new BusinessMembership(managerMembership.getBusiness(), user, request.role()));
        return mapper.toMemberResponse(membership);
    }

    @Transactional
    public MemberResponse changeRole(Long businessId, Long userId, Long memberUserId, BusinessRole role) {
        access.requireManager(businessId, userId);
        BusinessMembership membership = findMembership(businessId, memberUserId);
        if (membership.isManager() && role != BusinessRole.MANAGER) {
            ensureAnotherManagerRemains(businessId);
        }
        membership.setRole(role);
        return mapper.toMemberResponse(membership);
    }

    @Transactional
    public void removeMember(Long businessId, Long userId, Long memberUserId) {
        access.requireManager(businessId, userId);
        BusinessMembership membership = findMembership(businessId, memberUserId);
        if (membership.isManager()) {
            ensureAnotherManagerRemains(businessId);
        }
        membershipRepository.delete(membership);
    }

    private BusinessMembership findMembership(Long businessId, Long memberUserId) {
        return membershipRepository.findByBusinessIdAndUserId(businessId, memberUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User " + memberUserId + " is not a member of this business"));
    }

    private void ensureAnotherManagerRemains(Long businessId) {
        if (membershipRepository.countByBusinessIdAndRole(businessId, BusinessRole.MANAGER) <= 1) {
            throw new BusinessRuleException("A business must keep at least one MANAGER");
        }
    }
}

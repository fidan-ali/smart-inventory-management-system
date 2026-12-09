package com.inventory.management.business;

import com.inventory.management.business.dto.AddMemberRequest;
import com.inventory.management.business.dto.BusinessResponse;
import com.inventory.management.business.dto.CreateBusinessRequest;
import com.inventory.management.business.dto.MemberResponse;
import com.inventory.management.business.dto.UpdateBusinessRequest;
import com.inventory.management.business.dto.UpdateMemberRoleRequest;
import com.inventory.management.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/businesses")
@Tag(name = "Businesses")
public class BusinessController {

    private final BusinessService businessService;

    public BusinessController(BusinessService businessService) {
        this.businessService = businessService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a business; the caller becomes its MANAGER")
    public BusinessResponse create(@AuthenticationPrincipal AuthenticatedUser user,
                                   @Valid @RequestBody CreateBusinessRequest request) {
        return businessService.create(user.id(), request);
    }

    @GetMapping
    @Operation(summary = "List businesses the caller belongs to")
    public List<BusinessResponse> listMine(@AuthenticationPrincipal AuthenticatedUser user) {
        return businessService.listMine(user.id());
    }

    @GetMapping("/{businessId}")
    public BusinessResponse get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId) {
        return businessService.get(businessId, user.id());
    }

    @PutMapping("/{businessId}")
    @Operation(summary = "Update business details (MANAGER)")
    public BusinessResponse update(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                   @Valid @RequestBody UpdateBusinessRequest request) {
        return businessService.update(businessId, user.id(), request);
    }

    @GetMapping("/{businessId}/members")
    public List<MemberResponse> members(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId) {
        return businessService.listMembers(businessId, user.id());
    }

    @PostMapping("/{businessId}/members")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Add a registered user to the business (MANAGER)")
    public MemberResponse addMember(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                    @Valid @RequestBody AddMemberRequest request) {
        return businessService.addMember(businessId, user.id(), request);
    }

    @PatchMapping("/{businessId}/members/{memberUserId}")
    @Operation(summary = "Change a member's role (MANAGER)")
    public MemberResponse changeRole(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                                     @PathVariable Long memberUserId, @Valid @RequestBody UpdateMemberRoleRequest request) {
        return businessService.changeRole(businessId, user.id(), memberUserId, request.role());
    }

    @DeleteMapping("/{businessId}/members/{memberUserId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Remove a member from the business (MANAGER)")
    public void removeMember(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long businessId,
                             @PathVariable Long memberUserId) {
        businessService.removeMember(businessId, user.id(), memberUserId);
    }
}

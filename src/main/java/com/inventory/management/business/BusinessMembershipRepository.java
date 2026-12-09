package com.inventory.management.business;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface BusinessMembershipRepository extends JpaRepository<BusinessMembership, Long> {

    @Query("select m from BusinessMembership m join fetch m.business where m.business.id = :businessId and m.user.id = :userId")
    Optional<BusinessMembership> findByBusinessIdAndUserId(Long businessId, Long userId);

    @Query("select m from BusinessMembership m join fetch m.business where m.user.id = :userId order by m.business.name")
    List<BusinessMembership> findAllByUserId(Long userId);

    @Query("select m from BusinessMembership m join fetch m.user where m.business.id = :businessId order by m.user.fullName")
    List<BusinessMembership> findAllByBusinessId(Long businessId);

    @Query("select m from BusinessMembership m join fetch m.user where m.business.id = :businessId and m.role = :role")
    List<BusinessMembership> findAllByBusinessIdAndRole(Long businessId, BusinessRole role);

    long countByBusinessIdAndRole(Long businessId, BusinessRole role);

    boolean existsByUserIdAndRole(Long userId, BusinessRole role);
}

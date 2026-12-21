package com.motorinsurance.claim.settlement.repository;

import com.motorinsurance.claim.settlement.entity.Settlement;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Database access for claim settlements.
 */
@Repository
public interface SettlementRepository extends JpaRepository<Settlement, Long> {

    Optional<Settlement> findByClaimId(Long claimId);

    boolean existsByClaimId(Long claimId);

    List<Settlement> findByClaimIdIn(Collection<Long> claimIds);
}

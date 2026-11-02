
package com.motorinsurance.claim.repository;

import com.motorinsurance.claim.entity.Claim;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ClaimRepository extends JpaRepository<Claim, Long> {

    Optional<Claim> findByClaimNumber(String claimNumber);

    // Checks whether a claim number already exists.
    boolean existsByClaimNumber(String claimNumber);

}

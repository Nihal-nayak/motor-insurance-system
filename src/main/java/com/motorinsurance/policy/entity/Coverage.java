
package com.motorinsurance.policy.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Represents an individual coverage included in an insurance policy.
 *
 * For example, a policy may include OWN_DAMAGE coverage with a
 * maximum limit and a deductible. Exclusions describe situations
 * or items that are not covered by the policy.
 */
@Entity
@Table(name = "coverages")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Coverage {

    /** Database-generated primary key for the coverage record. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** ID of the policy to which this coverage belongs. */
    @Column(name = "policy_id", nullable = false)
    private Long policyId;

    /** Type of coverage, such as OWN_DAMAGE or THIRD_PARTY. */
    @Column(name = "coverage_type", nullable = false)
    private String coverageType;

    /** Maximum amount payable under this coverage. */
    @Column(name = "limit_amount", precision = 12, scale = 2)
    private BigDecimal limitAmount;

    /** Amount the policyholder must bear for a covered claim. */
    @Column(name = "deductible_amount", precision = 12, scale = 2)
    private BigDecimal deductibleAmount;

    /**
     * JSON-formatted exclusions stored in the database.
     * String mapping keeps the current implementation simple;
     * structured JSON handling can be added later if required.
     */
    @Column(name = "exclusions_json", columnDefinition = "json")
    private String exclusionsJson;
}


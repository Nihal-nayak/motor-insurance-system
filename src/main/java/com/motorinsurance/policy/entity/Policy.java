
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

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Represents an insurance policy stored in the database.
 *
 * A policy connects a customer and a vehicle to a defined period
 * of insurance coverage. The actual coverage details are stored
 * separately in the coverages table.
 */
@Entity
@Table(name = "policies")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Policy {

    /** Database-generated primary key for the policy. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Unique policy reference, for example POL-1001. */
    @Column(name = "policy_number", nullable = false, unique = true)
    private String policyNumber;

    /** ID of the customer who owns this policy. */
    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    /** ID of the vehicle insured by this policy. */
    @Column(name = "vehicle_id", nullable = false)
    private Long vehicleId;

    /** First date on which the policy is valid. */
    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    /** Last date on which the policy is valid. */
    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    /** Current policy state, such as ACTIVE or EXPIRED. */
    @Column(name = "status", nullable = false)
    private String status;

    /** Currency used for monetary amounts, such as INR. */
    @Column(name = "currency_code", nullable = false)
    private String currencyCode;

    /** Timestamp when the policy record was created. */
    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Timestamp when the policy record was last updated. */
    @Column(name = "updated_at", insertable = false, updatable = false)
    private LocalDateTime updatedAt;
}

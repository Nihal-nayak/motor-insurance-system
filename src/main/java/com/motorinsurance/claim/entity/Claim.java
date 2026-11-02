package com.motorinsurance.claim.entity;

import com.motorinsurance.claim.enums.ClaimStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Represents a motor insurance claim.
 *
 * Maps the claims table and stores the claim's
 * registration, financial and lifecycle information.
 */
@Entity
@Table(name = "claims")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Claim {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "claim_number", nullable = false, unique = true)
    private String claimNumber;

    @Column(name = "policy_id", nullable = false)
    private Long policyId;

    @Column(name = "incident_date", nullable = false)
    private LocalDateTime incidentDate;

    @Column(name = "incident_location")
    private String incidentLocation;

    @Column(name = "incident_description")
    private String incidentDescription;

    @Column(name = "reported_loss", precision = 12, scale = 2)
    private BigDecimal reportedLoss;

    // Stores the claim lifecycle status as a readable database string.
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ClaimStatus status;

    // Nullable until an adjuster is assigned.
    @Column(name = "assigned_adjuster_id")
    private Long assignedAdjusterId;

    // Automatically records when the claim is created.
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    // Automatically updates when the claim is modified.
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Supports optimistic locking against concurrent updates.
    @Version
    @Column(name = "version")
    private Integer version;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }
}
package com.motorinsurance.audit.entity;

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

import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * Records a business action taken against a claim.
 *
 * Maps the existing audit_logs table. Details contain claim
 * identifiers and outcomes only, never passwords or tokens.
 */
@Entity
@Table(name = "audit_logs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Authenticated user who performed the action.
    @Column(name = "actor_id", nullable = false)
    private Long actorId;

    // Claim affected by the action.
    @Column(name = "claim_id", nullable = false)
    private Long claimId;

    // Short action name, such as CLAIM_ASSIGNED.
    @Column(name = "action", nullable = false, length = 40)
    private String action;

    // Small JSON object describing the outcome.
    @Column(name = "details_json", columnDefinition = "json")
    private String detailsJson;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}

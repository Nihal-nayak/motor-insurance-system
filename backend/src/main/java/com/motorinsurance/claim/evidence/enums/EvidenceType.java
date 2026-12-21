package com.motorinsurance.claim.evidence.enums;

/**
 * Defines the categories of evidence that can be attached to a claim.
 *
 * These values are stored as readable strings in the
 * claim_evidence.evidence_type VARCHAR(40) column.
 */
public enum EvidenceType {

    // Photograph taken at the accident scene.
    ACCIDENT_PHOTO,

    // Photograph showing damage to the insured vehicle.
    VEHICLE_DAMAGE_PHOTO,

    // Official police report related to the incident.
    POLICE_REPORT,

    // Workshop or insurer repair estimate document.
    REPAIR_ESTIMATE,

    // Any other supporting evidence document.
    OTHER
}

package com.motorinsurance.claim.assessment.enums;

/**
 * Damage severity levels returned by the AI assessment model.
 *
 * MINOR    - Small scratches or scuffs, cosmetic only.
 * MODERATE - Visible dents or panel damage, repairable.
 * SEVERE   - Major structural damage, expensive repair.
 * CRITICAL - Vehicle may be a total loss.
 * UNKNOWN  - Model could not determine severity reliably.
 */
public enum DamageSeverity {

    MINOR,
    MODERATE,
    SEVERE,
    CRITICAL,
    UNKNOWN
}

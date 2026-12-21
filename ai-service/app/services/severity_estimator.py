"""
Provisional Vehicle Damage Severity Estimation Component.

================================================================================
CRITICAL BUSINESS & REGULATORY DISCLAIMER:
================================================================================
The CarDD dataset and computer vision object detectors localize damage categories
(e.g., dent, scratch, crack). They do NOT provide ground-truth financial or structural
severity annotations.

This severity estimation module is an EXPERIMENTAL PROVISIONAL HEURISTIC designed
strictly to provide ADVISORY guidance to human insurance claims adjusters.

It MUST NEVER:
1. Automatically approve, reject, or settle insurance claims.
2. Override certified physical assessor appraisals.
3. Be represented as an actuarial or ground-truth assessment without independent
   validation on an insured motor claims severity loss dataset.
================================================================================
"""

import logging
from typing import Dict, List, Optional, Tuple

from app.schemas.assessment import DetectedDamage, Severity

logger = logging.getLogger(__name__)

# Base severity level associated with each CarDD damage category.
# Reflects standard automotive insurance triage norms:
# - Scratches are surface-level paint/clearcoat issues.
# - Dents/cracks require panel repair, filling, or replacement.
# - Lamps require assembly replacement and electrical alignment.
# - Glass shatter involves safety hazards and structural windshield integrity.
CATEGORY_BASE_SEVERITY: Dict[str, Severity] = {
    "scratch": Severity.MINOR,
    "dent": Severity.MODERATE,
    "crack": Severity.MODERATE,
    "lamp broken": Severity.MODERATE,
    "tire flat": Severity.MODERATE,
    "glass shatter": Severity.SEVERE,
}

# Severity rank ordering for comparisons (higher = more severe)
SEVERITY_RANK: Dict[Severity, int] = {
    Severity.UNKNOWN: 0,
    Severity.MINOR: 1,
    Severity.MODERATE: 2,
    Severity.SEVERE: 3,
    Severity.CRITICAL: 4,
}


class ProvisionalSeverityEstimator:
    """
    Heuristic rule-based engine for estimating vehicle damage severity.

    Combines:
    1. Category intrinsic severity (e.g. glass shatter vs superficial scratch).
    2. Spatial surface area impact ratio (damage pixels vs image dimensions).
    3. Compound multi-region accumulation rules.
    """

    # Area ratio threshold above which damage is considered spatially extensive
    EXTENSIVE_AREA_THRESHOLD: float = 0.15  # 15% of frame area

    # Area ratio threshold below which damage is considered small/superficial
    SUPERFICIAL_AREA_THRESHOLD: float = 0.03  # 3% of frame area

    @classmethod
    def estimate_severity(
        cls,
        detected_damages: List[DetectedDamage],
    ) -> Tuple[Severity, str, float]:
        """
        Estimate provisional damage severity from object detection predictions.

        Args:
            detected_damages: List of detected damage instances with categories and boxes.

        Returns:
            Tuple of:
                - overall_severity: Severity enum (MINOR, MODERATE, SEVERE, CRITICAL, UNKNOWN)
                - rationale: Human-readable explanation of the reasoning
                - confidence: Aggregate confidence in the severity estimate (0.0 to 1.0)
        """
        if not detected_damages:
            return (
                Severity.UNKNOWN,
                "No visible damage regions detected above the confidence threshold.",
                0.0,
            )

        # Compute aggregate metrics
        total_instances = len(detected_damages)
        total_area_ratio = sum(d.area_ratio for d in detected_damages)
        categories_detected = set(d.category.lower().strip() for d in detected_damages)
        avg_confidence = sum(d.confidence for d in detected_damages) / total_instances

        # Find the highest base category severity
        max_base_severity = Severity.UNKNOWN
        severe_count = 0
        moderate_count = 0
        minor_count = 0

        for damage in detected_damages:
            cat = damage.category.lower().strip()
            base_sev = CATEGORY_BASE_SEVERITY.get(cat)
            if base_sev is None:
                if "glass" in cat or "windscreen" in cat or "windshield" in cat:
                    base_sev = Severity.SEVERE
                elif "scratch" in cat or "scuff" in cat:
                    base_sev = Severity.MINOR
                else:
                    base_sev = Severity.MODERATE

            if SEVERITY_RANK[base_sev] > SEVERITY_RANK[max_base_severity]:
                max_base_severity = base_sev

            if base_sev in (Severity.SEVERE, Severity.CRITICAL):
                severe_count += 1
            elif base_sev == Severity.MODERATE:
                moderate_count += 1
            elif base_sev == Severity.MINOR:
                minor_count += 1

        # Determine estimated severity using compounding heuristics
        estimated_severity = max_base_severity
        reasons: List[str] = []

        # Rule 1: Multi-severe compounding
        # Shattered glass plus major body panel dent/crack suggests violent collision
        if "glass shatter" in categories_detected and (
            "dent" in categories_detected or "crack" in categories_detected
        ):
            estimated_severity = Severity.CRITICAL
            reasons.append("Structural hazard: combination of shattered glass and body panel deformation")

        # Rule 2: Multiple severe damages
        elif severe_count >= 2:
            estimated_severity = Severity.CRITICAL
            reasons.append(f"Multiple severe damage regions detected ({severe_count} severe instances)")

        # Rule 3: High area ratio (> 15% of frame)
        elif total_area_ratio >= cls.EXTENSIVE_AREA_THRESHOLD:
            if SEVERITY_RANK[estimated_severity] < SEVERITY_RANK[Severity.SEVERE]:
                estimated_severity = Severity.SEVERE
            reasons.append(
                f"Extensive impact zone: total damage area covers {total_area_ratio * 100:.1f}% of image"
            )

        # Rule 4: Multi-component accumulation (4+ distinct damage regions)
        elif total_instances >= 4 and moderate_count >= 2:
            if SEVERITY_RANK[estimated_severity] < SEVERITY_RANK[Severity.SEVERE]:
                estimated_severity = Severity.SEVERE
            reasons.append(
                f"Multi-panel accumulation: {total_instances} separate damage instances across vehicle"
            )

        # Rule 5: Purely minor superficial scratches
        elif total_instances == minor_count and total_area_ratio < cls.SUPERFICIAL_AREA_THRESHOLD:
            estimated_severity = Severity.MINOR
            reasons.append(
                f"Superficial damage only: {minor_count} minor scratches ({total_area_ratio * 100:.2f}% surface)"
            )

        # Default rationale
        if not reasons:
            reasons.append(
                f"Primary damage type is '{max_base_severity.value}' "
                f"across {total_instances} detected region(s) (approx. {total_area_ratio * 100:.1f}% area)"
            )

        full_rationale = (
            f"Provisional Severity: {estimated_severity.value}. "
            + "; ".join(reasons)
            + ". [Advisory heuristic only — subject to certified adjuster physical review]."
        )

        logger.info(
            "Estimated severity: %s (instances=%d, total_area=%.2f%%)",
            estimated_severity.value,
            total_instances,
            total_area_ratio * 100,
        )

        return estimated_severity, full_rationale, round(avg_confidence, 4)

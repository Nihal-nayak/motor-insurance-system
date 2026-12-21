/**
 * System-wide constants, enums, and storage keys.
 * 
 * Aligned with the Spring Boot backend enums:
 * - com.motorinsurance.user.enums.UserRole
 * - com.motorinsurance.claim.enums.ClaimStatus
 * - com.motorinsurance.claim.evidence.enums.EvidenceType
 * - com.motorinsurance.claim.assessment.enums.DamageSeverity
 * - com.motorinsurance.claim.assessment.enums.AssessmentStatus
 * - com.motorinsurance.claim.decision.enums.DecisionType
 */

// User roles configured in the backend SecurityConfig
export const USER_ROLES = Object.freeze({
  POLICYHOLDER: 'POLICYHOLDER',
  ADJUSTER: 'ADJUSTER',
  ADMIN: 'ADMIN',
});

// Supported coverage types configured in PremiumCalculationService
export const COVERAGE_TYPES = Object.freeze({
  COMPREHENSIVE: 'COMPREHENSIVE',
  THIRD_PARTY: 'THIRD_PARTY',
  ZERO_DEPRECIATION: 'ZERO_DEPRECIATION',
  OWN_DAMAGE: 'OWN_DAMAGE',
});

// Payment methods supported by PolicyPurchaseService
export const SIMULATED_PAYMENT_METHODS = Object.freeze({
  SIMULATED_NET_BANKING: {
    id: 'SIMULATED_NET_BANKING',
    label: 'Net Banking',
    subtitle: 'Major Indian retail & corporate banks',
    description: 'Simulated bank transfer via HDFC, ICICI, SBI, and Axis Bank. Demo environment: No real money is transferred.',
  },
  SIMULATED_UPI: {
    id: 'SIMULATED_UPI',
    label: 'UPI',
    subtitle: 'Instant VPA transfer',
    description: 'Simulated instant UPI payment via virtual payment address. Demo environment: No real money is transferred.',
  },
  SIMULATED_DEBIT_CARD: {
    id: 'SIMULATED_DEBIT_CARD',
    label: 'Debit Card',
    subtitle: 'RuPay, Visa, Mastercard',
    description: 'Simulated direct debit authorization with instant confirmation. Demo environment: No real money is transferred.',
  },
  SIMULATED_CREDIT_CARD: {
    id: 'SIMULATED_CREDIT_CARD',
    label: 'Credit Card',
    subtitle: 'Visa, Mastercard, Amex',
    description: 'Simulated card processing with test limit validation. Demo environment: No real money is transferred.',
  },
});

// Human-friendly coverage tier metadata aligned with PremiumCalculationService
export const COVERAGE_DETAILS = Object.freeze({
  COMPREHENSIVE: {
    id: 'COMPREHENSIVE',
    label: 'Comprehensive Cover',
    subtitle: 'Own damage + statutory third-party liability',
    description: 'Complete protection against accidental damage, third-party bodily injury, property loss, theft, and natural perils.',
    badge: 'Most Popular',
    basePremium: '₹3,500 baseline',
    odRate: '2.5% of IDV',
    discount: '10% online discount',
    deductible: '₹2,000 standard deductible',
  },
  THIRD_PARTY: {
    id: 'THIRD_PARTY',
    label: 'Third-Party Liability Only',
    subtitle: 'Statutory mandatory coverage',
    description: 'Mandatory coverage mandated by the Motor Vehicles Act covering third-party bodily injury and property damage up to ₹15 Lakhs.',
    badge: 'Statutory Minimum',
    basePremium: '₹2,500 baseline',
    odRate: 'Nil (0%)',
    discount: 'None',
    deductible: '₹1,000 standard deductible',
  },
  ZERO_DEPRECIATION: {
    id: 'ZERO_DEPRECIATION',
    label: 'Zero Depreciation',
    subtitle: 'Comprehensive with Nil Depreciation add-on',
    description: 'Full claim reimbursement on replaced parts (plastic, rubber, metal, glass) without factoring in age depreciation deductions.',
    badge: 'Maximum Protection',
    basePremium: '₹4,500 baseline',
    odRate: '3.2% of IDV',
    discount: '10% online discount',
    deductible: '₹1,000 standard deductible',
  },
  OWN_DAMAGE: {
    id: 'OWN_DAMAGE',
    label: 'Standalone Own Damage',
    subtitle: 'Protection for your vehicle only',
    description: 'Ideal if you already hold active third-party coverage. Covers damage to your own vehicle due to collisions, fire, and theft.',
    badge: 'Flexible',
    basePremium: '₹2,000 baseline',
    odRate: '1.8% of IDV',
    discount: '5% online discount',
    deductible: '₹1,500 standard deductible',
  },
});

// Claim lifecycle status transitions enforced by ClaimWorkflowService
export const CLAIM_STATUS = Object.freeze({
  FNOL_RECEIVED: 'FNOL_RECEIVED',
  UNDER_REVIEW: 'UNDER_REVIEW',
  INVESTIGATION: 'INVESTIGATION',
  APPROVED: 'APPROVED',
  REJECTED: 'REJECTED',
  SETTLEMENT_PENDING: 'SETTLEMENT_PENDING',
  SETTLED: 'SETTLED',
  CLOSED: 'CLOSED',
});

// Categories of evidence accepted by ClaimEvidenceController
export const EVIDENCE_TYPES = Object.freeze({
  ACCIDENT_PHOTO: 'ACCIDENT_PHOTO',
  VEHICLE_DAMAGE_PHOTO: 'VEHICLE_DAMAGE_PHOTO',
  POLICE_REPORT: 'POLICE_REPORT',
  REPAIR_ESTIMATE: 'REPAIR_ESTIMATE',
  OTHER: 'OTHER',
});

// AI assessment damage severity levels
export const DAMAGE_SEVERITY = Object.freeze({
  MINOR: 'MINOR',
  MODERATE: 'MODERATE',
  SEVERE: 'SEVERE',
  CRITICAL: 'CRITICAL',
  UNKNOWN: 'UNKNOWN',
});

// Friendly metadata for damage severity
export const DAMAGE_SEVERITY_META = Object.freeze({
  MINOR: {
    label: 'Minor Damage',
    badge: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    description: 'Superficial cosmetic damage (scratches, small scuffs, minor paint transfer)',
  },
  MODERATE: {
    label: 'Moderate Damage',
    badge: 'bg-amber-50 text-amber-700 border-amber-200',
    description: 'Panel damage, medium dents, light lamp fractures, repairable parts',
  },
  SEVERE: {
    label: 'Severe Damage',
    badge: 'bg-orange-50 text-orange-700 border-orange-200',
    description: 'Major structural damage, shattered glass, extensive panel deformation',
  },
  CRITICAL: {
    label: 'Critical / Total Loss',
    badge: 'bg-red-50 text-red-700 border-red-200',
    description: 'Multiple severe damage points, severe collision impact, potential total loss',
  },
  UNKNOWN: {
    label: 'Undetermined Severity',
    badge: 'bg-slate-100 text-slate-700 border-slate-200',
    description: 'Model could not determine severity with sufficient confidence',
  },
});

// AI damage assessment status
export const ASSESSMENT_STATUS = Object.freeze({
  COMPLETED: 'COMPLETED',
  MODEL_NOT_CONFIGURED: 'MODEL_NOT_CONFIGURED',
  PROCESSING_FAILED: 'PROCESSING_FAILED',
  IMAGE_INVALID: 'IMAGE_INVALID',
  SERVICE_UNAVAILABLE: 'SERVICE_UNAVAILABLE',
});

// Friendly metadata for assessment execution status
export const ASSESSMENT_STATUS_META = Object.freeze({
  COMPLETED: {
    label: 'Assessment Completed',
    badge: 'bg-emerald-50 text-emerald-700 border-emerald-200',
  },
  MODEL_NOT_CONFIGURED: {
    label: 'Model Not Configured',
    badge: 'bg-amber-50 text-amber-700 border-amber-200',
  },
  PROCESSING_FAILED: {
    label: 'Processing Failed',
    badge: 'bg-red-50 text-red-700 border-red-200',
  },
  IMAGE_INVALID: {
    label: 'Invalid Image',
    badge: 'bg-red-50 text-red-700 border-red-200',
  },
  SERVICE_UNAVAILABLE: {
    label: 'AI Service Unavailable',
    badge: 'bg-slate-100 text-slate-700 border-slate-200',
  },
});

// Claim approval or rejection decisions
export const DECISION_TYPES = Object.freeze({
  APPROVED: 'APPROVED',
  REJECTED: 'REJECTED',
});

// Friendly metadata for claim decisions
export const DECISION_TYPE_META = Object.freeze({
  APPROVED: {
    label: 'Approved',
    badge: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    description: 'Claim approved for settlement processing',
  },
  REJECTED: {
    label: 'Rejected',
    badge: 'bg-red-50 text-red-700 border-red-200',
    description: 'Claim rejected and closed from settlement',
  },
});

// Claim activity investigation progress statuses
export const ACTIVITY_STATUS = Object.freeze({
  PENDING: 'PENDING',
  IN_PROGRESS: 'IN_PROGRESS',
  COMPLETED: 'COMPLETED',
  CANCELLED: 'CANCELLED',
});

// Friendly metadata and transitions for activity statuses
export const ACTIVITY_STATUS_META = Object.freeze({
  PENDING: {
    label: 'Pending',
    badge: 'bg-amber-50 text-amber-700 border-amber-200',
    dot: 'bg-amber-500',
    allowedNext: ['IN_PROGRESS', 'CANCELLED'],
  },
  IN_PROGRESS: {
    label: 'In Progress',
    badge: 'bg-blue-50 text-blue-700 border-blue-200',
    dot: 'bg-blue-500',
    allowedNext: ['COMPLETED', 'CANCELLED'],
  },
  COMPLETED: {
    label: 'Completed',
    badge: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    dot: 'bg-emerald-500',
    allowedNext: [],
  },
  CANCELLED: {
    label: 'Cancelled',
    badge: 'bg-slate-100 text-slate-500 border-slate-200',
    dot: 'bg-slate-400',
    allowedNext: [],
  },
});

// Standard investigation activity types
export const ACTIVITY_TYPES = Object.freeze({
  VEHICLE_INSPECTION: {
    id: 'VEHICLE_INSPECTION',
    label: 'Vehicle Inspection',
    description: 'Physical or garage assessment of vehicle damages and parts',
  },
  DAMAGE_PHOTO_VERIFICATION: {
    id: 'DAMAGE_PHOTO_VERIFICATION',
    label: 'Damage Photo Verification',
    description: 'Cross-reference damage photos against FNOL report details',
  },
  POLICE_REPORT_INQUIRY: {
    id: 'POLICE_REPORT_INQUIRY',
    label: 'Police Report Inquiry',
    description: 'Validate FIR or police accident report authenticity',
  },
  WITNESS_INTERVIEW: {
    id: 'WITNESS_INTERVIEW',
    label: 'Witness Interview',
    description: 'Interview witnesses or third parties regarding incident circumstances',
  },
  REPAIR_ESTIMATE_AUDIT: {
    id: 'REPAIR_ESTIMATE_AUDIT',
    label: 'Repair Estimate Audit',
    description: 'Evaluate repair garage labor rates and replacement part costs',
  },
  POLICYHOLDER_CONTACT: {
    id: 'POLICYHOLDER_CONTACT',
    label: 'Policyholder Contact',
    description: 'Reach out to policyholder for clarifying incident information',
  },
  THIRD_PARTY_VERIFICATION: {
    id: 'THIRD_PARTY_VERIFICATION',
    label: 'Third-Party Verification',
    description: 'Verify third-party bodily injury or property damage claims',
  },
  SITE_INVESTIGATION: {
    id: 'SITE_INVESTIGATION',
    label: 'Site Investigation',
    description: 'Visit incident location to inspect traffic signals and road conditions',
  },
  OTHER: {
    id: 'OTHER',
    label: 'Other Investigation Task',
    description: 'Miscellaneous claim investigation activity',
  },
});

// Settlement payment statuses stored in settlements.payment_status (Stage 5I)
export const PAYMENT_STATUS = Object.freeze({
  PENDING: 'PENDING',
  PAID: 'PAID',
  FAILED: 'FAILED',
});

// Friendly metadata for settlement payment statuses (Stage 5I)
export const PAYMENT_STATUS_META = Object.freeze({
  PENDING: {
    label: 'Pending Payout',
    badge: 'bg-amber-50 text-amber-700 border-amber-200',
    dot: 'bg-amber-500',
    description: 'Settlement calculated and awaiting payment initiation.',
  },
  PAID: {
    label: 'Disbursed / Settled',
    badge: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    dot: 'bg-emerald-500',
    description: 'Payout executed successfully. Funds disbursed.',
  },
  FAILED: {
    label: 'Payout Failed',
    badge: 'bg-red-50 text-red-700 border-red-200',
    dot: 'bg-red-500',
    description: 'Payment disbursement declined. Claim remains in settlement queue.',
  },
});

// Storage keys for browser localStorage
export const STORAGE_KEYS = Object.freeze({
  AUTH_TOKEN: 'motor_insurance_jwt_token',
  AUTH_USER: 'motor_insurance_auth_user',
  // Stores claim numbers submitted by the authenticated policyholder.
  // Value is a JSON array of string claim numbers, e.g. ["CLM-20261120-ABCD1234"].
  // The backend has no "my claims list" endpoint, so claim numbers are persisted
  // locally after each successful FNOL submission to allow later lookup.
  SUBMITTED_CLAIM_NUMBERS: 'motor_insurance_submitted_claims',
});

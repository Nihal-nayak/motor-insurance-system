import axiosClient from './axiosClient';

/**
 * Claim API Service — Stage 5A.
 *
 * Mapped to Spring Boot ClaimController:
 * - POST /api/claims   → registerClaim (FNOL creation)
 * - GET  /api/claims/{claimNumber} → getClaimByNumber
 *
 * Uses the centralized Axios client which injects the JWT Bearer token
 * automatically on every request.
 */
export const claimApi = {
  /**
   * Registers a new First Notice of Loss (FNOL) claim.
   *
   * Calls: POST /api/claims
   * Auth:  POLICYHOLDER or ADMIN
   *
   * Request body matches CreateClaimRequestDto:
   * {
   *   policyNumber:         string   (required)
   *   vehicleId:            number   (required, positive)
   *   incidentDate:         string   (ISO-8601 local datetime: "YYYY-MM-DDTHH:mm:ss")
   *   incidentLocation:     string   (required)
   *   incidentDescription:  string   (required)
   *   incidentType:         string   (required, e.g. "ACCIDENT" or "THEFT")
   *   coverageType:         string   (required, e.g. "COMPREHENSIVE")
   *   reportedLoss:         number   (required, min 0.01)
   * }
   *
   * @param {Object} payload - CreateClaimRequestDto fields
   * @returns {Promise<Object>} ClaimRegistrationResponseDto { claim, policyValidation }
   */
  createClaim: async (payload) => {
    const response = await axiosClient.post('/api/claims', payload);
    return response.data;
  },

  /**
   * Retrieves a single claim by its unique claim number.
   *
   * Calls: GET /api/claims/{claimNumber}
   * Auth:  POLICYHOLDER (owns the claim), ADJUSTER (assigned), ADMIN
   *
   * @param {string} claimNumber - e.g. "CLM-20261120-A1B2C3D4"
   * @returns {Promise<Object>} ClaimResponseDto
   */
  getClaimByNumber: async (claimNumber) => {
    const response = await axiosClient.get(`/api/claims/${encodeURIComponent(claimNumber)}`);
    return response.data;
  },

  /**
   * Retrieves all activities associated with a claim.
   *
   * Calls: GET /api/claims/{claimNumber}/activities
   * Auth:  POLICYHOLDER (owns the claim), ADJUSTER (assigned), ADMIN
   *
   * @param {string} claimNumber - e.g. "CLM-20261120-A1B2C3D4"
   * @returns {Promise<Array<Object>>} List of ClaimActivityResponseDto
   */
  getClaimActivities: async (claimNumber) => {
    const response = await axiosClient.get(`/api/claims/${encodeURIComponent(claimNumber)}/activities`);
    return response.data;
  },

  /**
   * Creates a new investigation activity/task for a claim.
   *
   * Calls: POST /api/claims/{claimNumber}/activities
   * Auth:  ADJUSTER (assigned), ADMIN
   *
   * Request body (CreateClaimActivityRequestDto):
   * {
   *   assignedUserId: number (required, positive - active adjuster user ID)
   *   activityType:   string (required, not blank - e.g. "VEHICLE_INSPECTION")
   *   description:    string (optional - task details)
   *   dueAt:          string (optional - ISO datetime e.g. "2026-11-25T18:00:00")
   * }
   *
   * @param {string} claimNumber
   * @param {Object} payload - CreateClaimActivityRequestDto
   * @returns {Promise<Object>} ClaimActivityResponseDto
   */
  createClaimActivity: async (claimNumber, payload) => {
    const response = await axiosClient.post(
      `/api/claims/${encodeURIComponent(claimNumber)}/activities`,
      payload
    );
    return response.data;
  },

  /**
   * Updates the progress status of a claim activity.
   *
   * Calls: PATCH /api/claims/{claimNumber}/activities/{activityId}/status
   * Auth:  ADJUSTER (assigned), ADMIN
   *
   * Request body (UpdateActivityStatusRequestDto):
   * {
   *   status: string (required - PENDING | IN_PROGRESS | COMPLETED | CANCELLED)
   * }
   *
   * Allowed transitions:
   * PENDING -> IN_PROGRESS or CANCELLED
   * IN_PROGRESS -> COMPLETED or CANCELLED
   *
   * @param {string} claimNumber
   * @param {number|string} activityId
   * @param {Object} payload - { status: string }
   * @returns {Promise<Object>} ClaimActivityResponseDto
   */
  updateClaimActivityStatus: async (claimNumber, activityId, payload) => {
    const response = await axiosClient.patch(
      `/api/claims/${encodeURIComponent(claimNumber)}/activities/${encodeURIComponent(activityId)}/status`,
      payload
    );
    return response.data;
  },

  /**
   * Retrieves the decision history for a claim.
   *
   * Calls: GET /api/claims/{claimNumber}/decisions
   * Auth:  POLICYHOLDER (owns the claim), ADJUSTER (assigned), ADMIN
   *
   * @param {string} claimNumber - e.g. "CLM-20261120-A1B2C3D4"
   * @returns {Promise<Array<Object>>} List of ClaimDecisionResponseDto
   */
  getClaimDecisions: async (claimNumber) => {
    const response = await axiosClient.get(`/api/claims/${encodeURIComponent(claimNumber)}/decisions`);
    return response.data;
  },

  /**
   * Records an official final decision (APPROVED or REJECTED) on an insurance claim.
   *
   * Calls: POST /api/claims/{claimNumber}/decisions
   * Auth:  ADJUSTER (assigned to the claim) or ADMIN
   *
   * Request body (CreateClaimDecisionRequestDto):
   * {
   *   decidedBy: number (required, positive - active adjuster user ID)
   *   decision:  string (required - "APPROVED" | "REJECTED")
   *   reason:    string (required, not blank - justification supporting the decision)
   * }
   *
   * @param {string} claimNumber - e.g. "CLM-20261120-A1B2C3D4"
   * @param {Object} payload - CreateClaimDecisionRequestDto
   * @returns {Promise<Object>} ClaimDecisionResponseDto { id, claimId, decision, reason, decidedBy, decidedAt }
   */
  createClaimDecision: async (claimNumber, payload) => {
    const response = await axiosClient.post(
      `/api/claims/${encodeURIComponent(claimNumber)}/decisions`,
      payload
    );
    return response.data;
  },

  /**
   * Updates the lifecycle status of an existing insurance claim.
   *
   * Calls: PATCH /api/claims/{claimNumber}/status
   * Auth:  ADJUSTER (assigned to the claim) or ADMIN
   *
   * Request body (UpdateClaimStatusRequestDto):
   * {
   *   status: string (required - e.g. "UNDER_REVIEW", "INVESTIGATION")
   * }
   *
   * @param {string} claimNumber - e.g. "CLM-20261120-A1B2C3D4"
   * @param {Object} payload - UpdateClaimStatusRequestDto
   * @returns {Promise<Object>} ClaimResponseDto
   */
  updateClaimStatus: async (claimNumber, payload) => {
    const response = await axiosClient.patch(
      `/api/claims/${encodeURIComponent(claimNumber)}/status`,
      payload
    );
    return response.data;
  },

  /**
   * Uploads an evidence file attached to an existing claim.
   *
   * Calls: POST /api/claims/{claimNumber}/evidence
   * Auth:  POLICYHOLDER (owns the claim), ADJUSTER (assigned), ADMIN
   * Content-Type: multipart/form-data (automatically set with boundary)
   *
   * FormData fields:
   * - file: File (JPEG, PNG, or PDF, max 10MB)
   * - evidenceType: string (ACCIDENT_PHOTO, VEHICLE_DAMAGE_PHOTO, POLICE_REPORT, REPAIR_ESTIMATE, OTHER)
   *
   * Note: uploadedBy is intentionally omitted as Spring Boot derives it from JWT.
   *
   * @param {string} claimNumber
   * @param {FormData} formData
   * @param {Function} [onUploadProgress] - Optional upload progress callback
   * @returns {Promise<Object>} ClaimEvidenceResponseDto
   */
  uploadEvidence: async (claimNumber, formData, onUploadProgress) => {
    const response = await axiosClient.post(
      `/api/claims/${encodeURIComponent(claimNumber)}/evidence`,
      formData,
      {
        onUploadProgress,
      }
    );
    return response.data;
  },

  /**
   * Retrieves all evidence metadata records for a claim.
   *
   * Calls: GET /api/claims/{claimNumber}/evidence
   * Auth:  POLICYHOLDER (owns the claim), ADJUSTER (assigned), ADMIN
   *
   * @param {string} claimNumber
   * @returns {Promise<Array<Object>>} List of ClaimEvidenceResponseDto
   */
  getClaimEvidence: async (claimNumber) => {
    const response = await axiosClient.get(`/api/claims/${encodeURIComponent(claimNumber)}/evidence`);
    return response.data;
  },

  /**
   * Downloads a stored evidence file for a claim.
   *
   * Calls: GET /api/claims/{claimNumber}/evidence/{evidenceId}/file
   * Auth:  POLICYHOLDER (owns the claim), ADJUSTER (assigned), ADMIN
   *
   * Returns binary file data via responseType: 'blob'.
   *
   * @param {string} claimNumber
   * @param {number|string} evidenceId
   * @returns {Promise<Object>} Axios response with data as Blob
   */
  downloadEvidence: async (claimNumber, evidenceId) => {
    const response = await axiosClient.get(
      `/api/claims/${encodeURIComponent(claimNumber)}/evidence/${evidenceId}/file`,
      {
        responseType: 'blob',
      }
    );
    return response;
  },

  /**
   * Retrieves all claims assigned to the currently authenticated ADJUSTER or ADMIN.
   *
   * Calls: GET /api/claims/assigned
   * Auth:  ADJUSTER or ADMIN
   *
   * @returns {Promise<Array<Object>>} List of ClaimResponseDto
   */
  getAssignedClaims: async () => {
    const response = await axiosClient.get('/api/claims/assigned');
    return response.data;
  },

  /**
   * Lists claims that have not yet been assigned to an adjuster.
   *
   * Calls: GET /api/claims/unassigned
   * Auth:  ADMIN
   *
   * @returns {Promise<Array<Object>>} List of ClaimResponseDto
   */
  getUnassignedClaims: async () => {
    const response = await axiosClient.get('/api/claims/unassigned');
    return response.data;
  },

  /**
   * Assigns an insurance adjuster to an existing claim.
   *
   * Calls: PATCH /api/claims/{claimNumber}/adjuster
   * Auth:  ADMIN
   *
   * Request body (AssignAdjusterRequestDto):
   * {
   *   adjusterId: number (required, positive - active adjuster user ID)
   * }
   *
   * @param {string} claimNumber
   * @param {number|string} adjusterId
   * @returns {Promise<Object>} ClaimResponseDto
   */
  assignAdjuster: async (claimNumber, adjusterId) => {
    const response = await axiosClient.patch(
      `/api/claims/${encodeURIComponent(claimNumber)}/adjuster`,
      { adjusterId: Number(adjusterId) }
    );
    return response.data;
  },

  /**
   * Triggers an AI vehicle damage assessment for a specific evidence item.
   * The evidence image is analyzed by the AI service via Spring Boot.
   *
   * Calls: POST /api/claims/{claimNumber}/evidence/{evidenceId}/assessments
   * Auth:  ADJUSTER (assigned to the claim) or ADMIN
   *
   * @param {string} claimNumber
   * @param {number|string} evidenceId
   * @returns {Promise<Object>} DamageAssessmentResponseDto
   */
  triggerDamageAssessment: async (claimNumber, evidenceId) => {
    const response = await axiosClient.post(
      `/api/claims/${encodeURIComponent(claimNumber)}/evidence/${evidenceId}/assessments`
    );
    return response.data;
  },

  /**
   * Retrieves all damage assessments performed for a claim (newest first).
   *
   * Calls: GET /api/claims/{claimNumber}/assessments
   * Auth:  ADJUSTER, ADMIN, POLICYHOLDER
   *
   * @param {string} claimNumber
   * @returns {Promise<Array<Object>>} List of DamageAssessmentResponseDto
   */
  getClaimAssessments: async (claimNumber) => {
    const response = await axiosClient.get(
      `/api/claims/${encodeURIComponent(claimNumber)}/assessments`
    );
    return response.data;
  },

  /**
   * Retrieves a specific damage assessment by its ID.
   *
   * Calls: GET /api/claims/{claimNumber}/assessments/{assessmentId}
   * Auth:  ADJUSTER, ADMIN, POLICYHOLDER
   *
   * @param {string} claimNumber
   * @param {number|string} assessmentId
   * @returns {Promise<Object>} DamageAssessmentResponseDto
   */
  getAssessmentById: async (claimNumber, assessmentId) => {
    const response = await axiosClient.get(
      `/api/claims/${encodeURIComponent(claimNumber)}/assessments/${assessmentId}`
    );
    return response.data;
  },

  /**
   * Retrieves the settlement metadata for an approved claim — Stage 5I.
   *
   * Calls: GET /api/claims/{claimNumber}/settlement
   * Auth:  POLICYHOLDER (claim owner), ADJUSTER (assigned), ADMIN
   *
   * Returns null gracefully if no settlement record has been created yet (404).
   *
   * @param {string} claimNumber - e.g. "CLM-20261120-A1B2C3D4"
   * @returns {Promise<Object|null>} SettlementResponseDto or null
   */
  getClaimSettlement: async (claimNumber) => {
    try {
      const response = await axiosClient.get(
        `/api/claims/${encodeURIComponent(claimNumber)}/settlement`
      );
      return response.data;
    } catch (err) {
      if (err.response?.status === 404) {
        return null;
      }
      throw err;
    }
  },

  /**
   * Calculates and stores the settlement for an approved claim — Stage 5I.
   * Advances claim status from APPROVED to SETTLEMENT_PENDING.
   *
   * Calls: POST /api/claims/{claimNumber}/settlement
   * Auth:  ADJUSTER (assigned), ADMIN
   *
   * The payable amount is calculated entirely on the backend from coverage limit,
   * deductible, and reported loss. No client-supplied amount is accepted.
   *
   * @param {string} claimNumber - e.g. "CLM-20261120-A1B2C3D4"
   * @returns {Promise<Object>} SettlementResponseDto
   */
  createClaimSettlement: async (claimNumber) => {
    const response = await axiosClient.post(
      `/api/claims/${encodeURIComponent(claimNumber)}/settlement`
    );
    return response.data;
  },

  /**
   * Simulates payout disbursement for a claim in SETTLEMENT_PENDING — Stage 5I.
   *
   * Calls: POST /api/claims/{claimNumber}/settlement/payment
   * Auth:  ADJUSTER (assigned), ADMIN
   *
   * Request body (SimulatePayoutRequestDto):
   * {
   *   simulateFailure: boolean (required - true to simulate bank decline/failure, false for successful disbursement)
   * }
   *
   * On success (simulateFailure=false):
   * - paymentStatus becomes PAID
   * - paidAt is recorded
   * - paymentReference is generated (PAY-SIM-XXXXXXXX)
   * - claim status transitions to SETTLED
   *
   * On failure (simulateFailure=true):
   * - paymentStatus becomes FAILED
   * - paymentReference is generated
   * - claim stays in SETTLEMENT_PENDING for retry
   *
   * @param {string} claimNumber - e.g. "CLM-20261120-A1B2C3D4"
   * @param {Object} [payload={ simulateFailure: false }]
   * @returns {Promise<Object>} SettlementResponseDto
   */
  simulatePayout: async (claimNumber, payload = { simulateFailure: false }) => {
    const response = await axiosClient.post(
      `/api/claims/${encodeURIComponent(claimNumber)}/settlement/payment`,
      payload
    );
    return response.data;
  },

  /**
   * Alias for simulatePayout to match Stage 5I nomenclature.
   */
  initiatePayout: async (claimNumber, payload = { simulateFailure: false }) => {
    const response = await axiosClient.post(
      `/api/claims/${encodeURIComponent(claimNumber)}/settlement/payment`,
      payload
    );
    return response.data;
  },

  /**
   * Formally closes an eligible claim that has reached a terminal outcome (SETTLED or REJECTED) — Stage 5J.
   *
   * Calls: POST /api/claims/{claimNumber}/close
   * Auth:  ADJUSTER (assigned to the claim), ADMIN
   *
   * Enforces lifecycle transition: SETTLED -> CLOSED, REJECTED -> CLOSED.
   * Records an official audit log entry in the backend.
   *
   * @param {string} claimNumber - e.g. "CLM-20261120-A1B2C3D4"
   * @returns {Promise<Object>} ClaimResponseDto
   */
  closeClaim: async (claimNumber) => {
    const response = await axiosClient.post(
      `/api/claims/${encodeURIComponent(claimNumber)}/close`
    );
    return response.data;
  },
};

export default claimApi;

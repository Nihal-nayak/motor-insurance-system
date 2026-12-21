import axiosClient from './axiosClient';

/**
 * Quote API Service.
 *
 * Mapped to Spring Boot QuoteController:
 * - POST /api/quotes (generate insurance quote)
 * - POST /api/quotes/purchase (purchase policy and issue coverage)
 */
export const quoteApi = {
  /**
   * Generates a motor insurance quote for an authenticated policyholder's registered vehicle.
   *
   * @param {Object} quoteRequest
   * @param {number} quoteRequest.vehicleId - Mandatory ID of policyholder's registered vehicle
   * @param {string} quoteRequest.coverageType - Mandatory coverage type (e.g. COMPREHENSIVE, THIRD_PARTY)
   * @param {number|null} [quoteRequest.insuredDeclaredValue] - Optional custom IDV
   * @returns {Promise<Object>} QuoteResponseDto
   */
  generateQuote: async (quoteRequest) => {
    const response = await axiosClient.post('/api/quotes', quoteRequest);
    return response.data;
  },

  /**
   * Purchases an insurance policy and issues active coverage through simulated payment.
   *
   * @param {Object} purchasePayload
   * @param {number} purchasePayload.vehicleId - Mandatory ID of policyholder's registered vehicle
   * @param {string} purchasePayload.coverageType - Mandatory coverage type
   * @param {number|null} [purchasePayload.insuredDeclaredValue] - Optional custom IDV
   * @param {string} [purchasePayload.paymentMethod] - Simulated payment method
   * @param {boolean} [purchasePayload.simulatePaymentFailure] - Flag to simulate decline
   * @param {number|null} [purchasePayload.clientSuppliedPremium] - Displayed premium (recalculated on backend)
   * @returns {Promise<Object>} PolicyPurchaseResponseDto
   */
  purchasePolicy: async (purchasePayload) => {
    const response = await axiosClient.post('/api/quotes/purchase', purchasePayload);
    return response.data;
  },
};

export default quoteApi;

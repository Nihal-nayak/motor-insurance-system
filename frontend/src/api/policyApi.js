import axiosClient from './axiosClient';

/**
 * Policy API Service.
 *
 * Mapped to Spring Boot PolicyController:
 * - GET /api/policies/my (policyholder's own policies)
 * - GET /api/policies/{policyNumber} (policy details)
 */
export const policyApi = {
  /**
   * Retrieves all policies belonging to the currently authenticated policyholder.
   *
   * @returns {Promise<Array<Object>>} List of PolicyResponseDto
   */
  getMyPolicies: async () => {
    const response = await axiosClient.get('/api/policies/my');
    return response.data;
  },

  /**
   * Retrieves details of a specific policy by its unique policy number.
   *
   * @param {string} policyNumber
   * @returns {Promise<Object>} PolicyResponseDto
   */
  getPolicyByNumber: async (policyNumber) => {
    const response = await axiosClient.get(`/api/policies/${encodeURIComponent(policyNumber)}`);
    return response.data;
  },
};

export default policyApi;

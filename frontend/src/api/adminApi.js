import axiosClient from './axiosClient';

/**
 * Admin API Service.
 *
 * Mapped to Spring Boot AdminController:
 * - GET /api/admin/adjusters (retrieves active adjusters with id and fullName)
 */
export const adminApi = {
  /**
   * Retrieves all active certified adjusters eligible for claim assignment.
   * Only accessible by ADMIN users.
   *
   * @returns {Promise<Array<{ id: number, fullName: string }>>}
   */
  getActiveAdjusters: async () => {
    const response = await axiosClient.get('/api/admin/adjusters');
    return response.data;
  },
};

export default adminApi;

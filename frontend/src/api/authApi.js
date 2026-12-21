import axiosClient from './axiosClient';

/**
 * Authentication API Service.
 *
 * Mapped to Spring Boot AuthController:
 * - POST /api/auth/login
 * - POST /api/auth/register
 */
export const authApi = {
  /**
   * Authenticates a user by email and password.
   *
   * @param {Object} credentials
   * @param {string} credentials.email
   * @param {string} credentials.password
   * @returns {Promise<Object>} LoginResponseDto { userId, email, role, accessToken, tokenType, expiresIn, message }
   */
  login: async (credentials) => {
    const response = await axiosClient.post('/api/auth/login', credentials);
    return response.data;
  },

  /**
   * Registers a new POLICYHOLDER user and creates their customer profile.
   *
   * @param {Object} registrationData
   * @param {string} registrationData.email
   * @param {string} registrationData.password
   * @param {string} registrationData.fullName
   * @param {string} registrationData.phone
   * @returns {Promise<Object>} RegistrationResponseDto { userId, email, role, message }
   */
  register: async (registrationData) => {
    const response = await axiosClient.post('/api/auth/register', registrationData);
    return response.data;
  },
};

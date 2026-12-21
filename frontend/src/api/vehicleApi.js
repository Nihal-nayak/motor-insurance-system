import axiosClient from './axiosClient';

/**
 * Vehicle API Service.
 *
 * Mapped to Spring Boot VehicleController:
 * - GET /api/vehicles/my (policyholder's own vehicles)
 * - GET /api/vehicles/{vehicleId} (vehicle details)
 */
export const vehicleApi = {
  /**
   * Retrieves all vehicles belonging to the currently authenticated policyholder.
   *
   * @returns {Promise<Array<Object>>} List of VehicleResponseDto
   */
  getMyVehicles: async () => {
    const response = await axiosClient.get('/api/vehicles/my');
    return response.data;
  },

  /**
   * Retrieves details of a specific vehicle by its database ID.
   *
   * @param {number|string} vehicleId
   * @returns {Promise<Object>} VehicleResponseDto
   */
  getVehicleById: async (vehicleId) => {
    const response = await axiosClient.get(`/api/vehicles/${vehicleId}`);
    return response.data;
  },

  /**
   * Registers a new vehicle under the currently authenticated policyholder's profile.
   * Follows the ownership chain on the server side: User ID -> Customer -> Vehicle.
   *
   * @param {Object} vehicleData
   * @param {string} vehicleData.registrationNumber - License plate number (e.g. KA-05-MC-5678)
   * @param {string} vehicleData.make - Vehicle manufacturer (e.g. Hyundai)
   * @param {string} vehicleData.model - Vehicle model (e.g. i20)
   * @param {number} vehicleData.manufactureYear - Year of manufacture (e.g. 2023)
   * @returns {Promise<Object>} VehicleResponseDto
   */
  registerVehicle: async (vehicleData) => {
    const response = await axiosClient.post('/api/vehicles', vehicleData);
    return response.data;
  },
};

export default vehicleApi;

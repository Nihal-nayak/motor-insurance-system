import axios from 'axios';
import { STORAGE_KEYS } from '../utils/constants';

/**
 * Pre-configured Axios instance for communicating with the Spring Boot backend.
 * 
 * Base URL defaults to http://localhost:8080 (matching Spring Boot server.port).
 * Automatically injects the JWT Bearer token into outgoing Authorization headers.
 * Centralizes error handling and token expiration detection.
 */
const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';

const axiosClient = axios.create({
  baseURL: API_BASE_URL,
  headers: {
    'Content-Type': 'application/json',
    'Accept': 'application/json',
  },
  timeout: 30000,
});

/**
 * Request Interceptor:
 * Attaches the JWT Bearer token to the Authorization header if present in localStorage.
 */
axiosClient.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem(STORAGE_KEYS.AUTH_TOKEN);
    if (token) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    // If request payload is FormData, remove default Content-Type header
    // so Axios and the browser generate the multipart boundary automatically.
    if (config.data instanceof FormData) {
      delete config.headers['Content-Type'];
    }
    return config;
  },
  (error) => Promise.reject(error)
);

/**
 * Response Interceptor:
 * Normalizes error responses and handles authentication invalidation.
 */
axiosClient.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response) {
      const status = error.response.status;
      const data = error.response.data;

      // 401 Unauthorized: token expired, invalid, or bad credentials
      if (status === 401) {
        // If an authenticated request receives 401, clear stored credentials
        const currentToken = localStorage.getItem(STORAGE_KEYS.AUTH_TOKEN);
        if (currentToken && !error.config.url.includes('/api/auth/login')) {
          localStorage.removeItem(STORAGE_KEYS.AUTH_TOKEN);
          localStorage.removeItem(STORAGE_KEYS.AUTH_USER);
          window.dispatchEvent(new Event('auth:unauthorized'));
        }
      }

      // Format a clean, human-readable error message from backend response
      const errorMessage =
        data?.message ||
        data?.error ||
        (typeof data === 'string' ? data : null) ||
        `Request failed with status ${status}`;

      error.userMessage = errorMessage;
    } else if (error.request) {
      // Network error or backend server unreachable
      error.userMessage = 'Unable to connect to the server. Please check your network connection or try again later.';
    } else {
      error.userMessage = error.message || 'An unexpected error occurred.';
    }

    return Promise.reject(error);
  }
);

export default axiosClient;

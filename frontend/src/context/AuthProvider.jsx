import { useState, useEffect, useCallback } from 'react';
import { AuthContext } from './AuthContext';
import { authApi } from '../api/authApi';
import { STORAGE_KEYS } from '../utils/constants';
import { getStoredAuth } from '../utils/storage';

/**
 * Provides centralized authentication state and actions across the application.
 *
 * Manages:
 * - Current user { userId, email, role }
 * - JWT access token
 * - Loading and authentication status
 * - Session rehydration from localStorage via lazy state initializer
 * - Login, registration, and logout actions
 */
export function AuthProvider({ children }) {
  // Lazy initializers: read localStorage once on mount, no useEffect needed
  const [user, setUser] = useState(() => getStoredAuth().user);
  const [token, setToken] = useState(() => getStoredAuth().token);
  const [isLoading] = useState(false);

  // Logout handler
  const logout = useCallback(() => {
    localStorage.removeItem(STORAGE_KEYS.AUTH_TOKEN);
    localStorage.removeItem(STORAGE_KEYS.AUTH_USER);
    setToken(null);
    setUser(null);
  }, []);

  // Listen for unauthorized events triggered by the Axios response interceptor
  useEffect(() => {
    const handleUnauthorized = () => {
      logout();
    };

    window.addEventListener('auth:unauthorized', handleUnauthorized);
    return () => {
      window.removeEventListener('auth:unauthorized', handleUnauthorized);
    };
  }, [logout]);

  /**
   * Authenticates user against POST /api/auth/login.
   * On success, persists token and user metadata in localStorage.
   */
  const login = async (email, password) => {
    const data = await authApi.login({ email, password });

    const userData = {
      userId: data.userId,
      email: data.email,
      role: data.role,
    };

    localStorage.setItem(STORAGE_KEYS.AUTH_TOKEN, data.accessToken);
    localStorage.setItem(STORAGE_KEYS.AUTH_USER, JSON.stringify(userData));

    setToken(data.accessToken);
    setUser(userData);

    return data;
  };

  /**
   * Registers a new policyholder against POST /api/auth/register.
   */
  const register = async (registrationData) => {
    return await authApi.register(registrationData);
  };

  const value = {
    user,
    token,
    isAuthenticated: Boolean(token && user),
    isLoading,
    login,
    register,
    logout,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

import { useContext } from 'react';
import { AuthContext } from '../context/AuthContext.js';

/**
 * Custom hook for accessing authentication state and actions.
 *
 * @returns {{
 *   user: { userId: number, email: string, role: string } | null,
 *   token: string | null,
 *   isAuthenticated: boolean,
 *   isLoading: boolean,
 *   login: Function,
 *   register: Function,
 *   logout: Function
 * }}
 */
export function useAuth() {
  const context = useContext(AuthContext);

  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }

  return context;
}

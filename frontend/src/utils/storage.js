import { STORAGE_KEYS } from '../utils/constants';

/**
 * Reads stored authentication state from localStorage.
 * Used by AuthContext to restore the session on page load without an effect.
 *
 * @returns {{ user: Object|null, token: string|null }}
 */
export function getStoredAuth() {
  try {
    const storedToken = localStorage.getItem(STORAGE_KEYS.AUTH_TOKEN);
    const storedUser = localStorage.getItem(STORAGE_KEYS.AUTH_USER);

    if (storedToken && storedUser) {
      return { user: JSON.parse(storedUser), token: storedToken };
    }
  } catch (err) {
    console.error('Failed to restore authentication session:', err);
    localStorage.removeItem(STORAGE_KEYS.AUTH_TOKEN);
    localStorage.removeItem(STORAGE_KEYS.AUTH_USER);
  }

  return { user: null, token: null };
}

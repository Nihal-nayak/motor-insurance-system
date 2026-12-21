import { createContext } from 'react';

/**
 * React Context for authentication state.
 * Separated from AuthProvider to satisfy react-refresh/only-export-components.
 */
export const AuthContext = createContext(null);

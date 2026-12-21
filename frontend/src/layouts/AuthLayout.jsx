import { Outlet, Navigate } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';

/**
 * Public layout for authentication screens (Login and Registration).
 * If the user is already authenticated, redirects them away to their role dashboard.
 */
export function AuthLayout() {
  const { isAuthenticated, isLoading } = useAuth();

  if (isLoading) {
    return null;
  }

  // Already logged in: avoid showing login/register again
  if (isAuthenticated) {
    return <Navigate to="/" replace />;
  }

  return <Outlet />;
}

export default AuthLayout;

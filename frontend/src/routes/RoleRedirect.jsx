import { Navigate } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import { USER_ROLES } from '../utils/constants';

/**
 * Directs authenticated users to their primary role-specific dashboard,
 * or sends unauthenticated visitors to the login page.
 */
export function RoleRedirect() {
  const { user, isAuthenticated, isLoading } = useAuth();

  if (isLoading) {
    return (
      <div className="flex h-screen w-screen items-center justify-center bg-slate-50">
        <div className="h-8 w-8 animate-spin rounded-full border-4 border-blue-600 border-t-transparent"></div>
      </div>
    );
  }

  if (!isAuthenticated || !user) {
    return <Navigate to="/login" replace />;
  }

  switch (user.role) {
    case USER_ROLES.POLICYHOLDER:
      return <Navigate to="/policyholder" replace />;
    case USER_ROLES.ADJUSTER:
      return <Navigate to="/adjuster" replace />;
    case USER_ROLES.ADMIN:
      return <Navigate to="/admin" replace />;
    default:
      return <Navigate to="/login" replace />;
  }
}

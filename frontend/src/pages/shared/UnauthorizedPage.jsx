import { Link } from 'react-router-dom';
import { ShieldAlert, ArrowLeft } from 'lucide-react';
import { useAuth } from '../../hooks/useAuth';

/**
 * HTTP 403 Forbidden Page.
 * Displayed when an authenticated user attempts to access a route restricted to another role.
 */
export function UnauthorizedPage() {
  const { user } = useAuth();

  return (
    <div className="flex min-h-[70vh] flex-col items-center justify-center text-center">
      <div className="mb-4 flex h-16 w-16 items-center justify-center rounded-2xl bg-red-100 text-red-600">
        <ShieldAlert className="h-9 w-9" />
      </div>

      <h1 className="text-2xl font-bold text-slate-900 sm:text-3xl">Access Denied</h1>
      <p className="mt-2 max-w-md text-sm text-slate-600">
        Your account role (<span className="font-semibold text-slate-900">{user?.role || 'Guest'}</span>) does not have permission to access this resource.
      </p>

      <div className="mt-6">
        <Link
          to="/"
          className="inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-blue-700 focus:outline-none"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Return to My Dashboard</span>
        </Link>
      </div>
    </div>
  );
}
export default UnauthorizedPage;

import { Outlet, NavLink } from 'react-router-dom';
import { Shield, LogOut, User, FileText, CheckCircle, Sliders, Sparkles, AlertTriangle, ClipboardList, Users, Car } from 'lucide-react';
import { useAuth } from '../hooks/useAuth';
import { USER_ROLES } from '../utils/constants';

/**
 * Main application layout for authenticated users.
 *
 * Displays:
 * - Top header with application logo, user email, role indicator badge, and logout action.
 * - Dynamic navigation tabs tailored to the authenticated role.
 * - Responsive container holding the active page via <Outlet />.
 */
export function DashboardLayout() {
  const { user, logout } = useAuth();

  // Role badge color styling
  const getRoleBadgeClasses = (role) => {
    switch (role) {
      case USER_ROLES.ADMIN:
        return 'bg-purple-100 text-purple-800 border-purple-200';
      case USER_ROLES.ADJUSTER:
        return 'bg-amber-100 text-amber-800 border-amber-200';
      case USER_ROLES.POLICYHOLDER:
      default:
        return 'bg-blue-100 text-blue-800 border-blue-200';
    }
  };

  // Nav link active state styling
  const navLinkClasses = ({ isActive }) =>
    `inline-flex items-center gap-2 px-3 py-2 text-sm font-medium rounded-lg transition-colors ${
      isActive
        ? 'bg-blue-50 text-blue-700'
        : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
    }`;

  return (
    <div className="min-h-screen bg-slate-50 text-slate-800">
      {/* Top Navigation Bar */}
      <header className="sticky top-0 z-30 border-b border-slate-200 bg-white/95 backdrop-blur-sm">
        <div className="mx-auto flex h-16 max-w-7xl items-center justify-between px-4 sm:px-6 lg:px-8">
          {/* Logo & Title */}
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-blue-600 text-white shadow-sm">
              <Shield className="h-6 w-6" />
            </div>
            <div>
              <span className="text-base font-bold text-slate-900">MotorSure</span>
              <span className="hidden text-xs text-slate-500 sm:inline sm:ml-2">Claims & AI Platform</span>
            </div>
          </div>

          {/* User Profile & Actions */}
          <div className="flex items-center gap-3 sm:gap-4">
            <div className="flex items-center gap-2">
              <div className="flex h-8 w-8 items-center justify-center rounded-full bg-slate-100 text-slate-600">
                <User className="h-4 w-4" />
              </div>
              <div className="hidden flex-col text-left sm:flex">
                <span className="text-xs font-semibold text-slate-900">{user?.email}</span>
                <span className="text-[10px] text-slate-500 font-medium">Verified Account</span>
              </div>
            </div>

            {/* Role Badge */}
            <span
              className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold uppercase tracking-wider ${getRoleBadgeClasses(
                user?.role
              )}`}
            >
              {user?.role}
            </span>

            {/* Logout Action */}
            <button
              type="button"
              onClick={logout}
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-xs font-medium text-slate-700 shadow-sm transition hover:bg-slate-50 hover:text-red-600 focus:outline-none"
              title="Sign out"
            >
              <LogOut className="h-3.5 w-3.5" />
              <span className="hidden sm:inline">Logout</span>
            </button>
          </div>
        </div>

        {/* Role-Specific Navigation Strip */}
        <div className="border-t border-slate-100 bg-slate-50/50">
          <div className="mx-auto flex max-w-7xl gap-2 px-4 py-2 sm:px-6 lg:px-8">
            {user?.role === USER_ROLES.POLICYHOLDER && (
              <>
                <NavLink to="/policyholder" end className={navLinkClasses}>
                  <FileText className="h-4 w-4" />
                  <span>Dashboard</span>
                </NavLink>
                <NavLink to="/policyholder/vehicles/register" className={navLinkClasses}>
                  <Car className="h-4 w-4" />
                  <span>Register Vehicle</span>
                </NavLink>
                <NavLink to="/policyholder/claims" className={navLinkClasses}>
                  <ClipboardList className="h-4 w-4" />
                  <span>My Claims</span>
                </NavLink>
                <NavLink to="/policyholder/claims/report" className={navLinkClasses}>
                  <AlertTriangle className="h-4 w-4" />
                  <span>Report Claim</span>
                </NavLink>
                <NavLink to="/policyholder/quote" className={navLinkClasses}>
                  <Sparkles className="h-4 w-4" />
                  <span>Get Quote</span>
                </NavLink>
              </>
            )}

            {user?.role === USER_ROLES.ADJUSTER && (
              <>
                <NavLink to="/adjuster" end className={navLinkClasses}>
                  <CheckCircle className="h-4 w-4" />
                  <span>Assigned Claims Queue</span>
                </NavLink>
              </>
            )}

            {user?.role === USER_ROLES.ADMIN && (
              <>
                <NavLink to="/admin" end className={navLinkClasses}>
                  <Sliders className="h-4 w-4" />
                  <span>Admin Dashboard</span>
                </NavLink>
                <NavLink to="/admin/users" className={navLinkClasses}>
                  <Users className="h-4 w-4" />
                  <span>Adjuster Assignment</span>
                </NavLink>
              </>
            )}
          </div>
        </div>
      </header>

      {/* Main Content Area */}
      <main className="mx-auto max-w-7xl px-4 py-6 sm:px-6 lg:px-8">
        <Outlet />
      </main>
    </div>
  );
}

import { Routes, Route } from 'react-router-dom';
import { AuthLayout } from '../layouts/AuthLayout';
import { DashboardLayout } from '../layouts/DashboardLayout';
import { ProtectedRoute } from './ProtectedRoute';
import { RoleRedirect } from './RoleRedirect';
import { USER_ROLES } from '../utils/constants';

import { LoginPage } from '../pages/auth/LoginPage';
import { RegisterPage } from '../pages/auth/RegisterPage';
import { PolicyholderDashboard } from '../pages/policyholder/PolicyholderDashboard';
import { RegisterVehiclePage } from '../pages/policyholder/RegisterVehiclePage';
import { GetQuotePage } from '../pages/policyholder/GetQuotePage';
import { ReportClaimPage } from '../pages/policyholder/ReportClaimPage';
import { MyClaimsPage } from '../pages/policyholder/MyClaimsPage';
import { ClaimDetailPage } from '../pages/policyholder/ClaimDetailPage';
import { AdjusterDashboard } from '../pages/adjuster/AdjusterDashboard';
import { AdjusterClaimDetailPage } from '../pages/adjuster/AdjusterClaimDetailPage';
import { AdminDashboard } from '../pages/admin/AdminDashboard';
import { UserManagementPage } from '../pages/admin/UserManagementPage';
import { UnauthorizedPage } from '../pages/shared/UnauthorizedPage';
import { NotFoundPage } from '../pages/shared/NotFoundPage';

/**
 * Top-level application routing table.
 *
 * Enforces role isolation:
 * - Public: /login, /register
 * - Policyholder: /policyholder/*
 * - Adjuster: /adjuster/*
 * - Admin: /admin/*
 * - Root /: Redirects to role-appropriate dashboard or login
 */
export function AppRoutes() {
  return (
    <Routes>
      {/* Root redirect */}
      <Route path="/" element={<RoleRedirect />} />

      {/* Public Authentication Routes */}
      <Route element={<AuthLayout />}>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
      </Route>

      {/* Policyholder Portal Routes */}
      <Route
        element={
          <ProtectedRoute allowedRoles={[USER_ROLES.POLICYHOLDER]} />
        }
      >
        <Route element={<DashboardLayout />}>
          <Route path="/policyholder" element={<PolicyholderDashboard />} />
          <Route path="/policyholder/vehicles/register" element={<RegisterVehiclePage />} />
          <Route path="/policyholder/quote" element={<GetQuotePage />} />
          <Route path="/policyholder/claims" element={<MyClaimsPage />} />
          <Route path="/policyholder/claims/report" element={<ReportClaimPage />} />
          <Route path="/policyholder/claims/:claimNumber" element={<ClaimDetailPage />} />
        </Route>
      </Route>

      {/* Adjuster Portal Routes */}
      <Route
        element={
          <ProtectedRoute allowedRoles={[USER_ROLES.ADJUSTER]} />
        }
      >
        <Route element={<DashboardLayout />}>
          <Route path="/adjuster" element={<AdjusterDashboard />} />
          <Route path="/adjuster/claims/:claimNumber" element={<AdjusterClaimDetailPage />} />
        </Route>
      </Route>

      {/* Administrator Portal Routes */}
      <Route
        element={
          <ProtectedRoute allowedRoles={[USER_ROLES.ADMIN]} />
        }
      >
        <Route element={<DashboardLayout />}>
          <Route path="/admin" element={<AdminDashboard />} />
          <Route path="/admin/users" element={<UserManagementPage />} />
        </Route>
      </Route>

      {/* Access Denied (403) and 404 Pages */}
      <Route path="/unauthorized" element={<UnauthorizedPage />} />
      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  );
}
export default AppRoutes;

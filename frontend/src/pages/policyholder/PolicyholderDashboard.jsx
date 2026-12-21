import { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import {
  Shield,
  ShieldCheck,
  Car,
  FileText,
  AlertCircle,
  RotateCw,
  Calendar,
  AlertTriangle,
  Sparkles,
  ArrowDown,
  CheckCircle2,
  Fuel,
  ClipboardList,
  PlusCircle,
} from 'lucide-react';
import { useAuth } from '../../hooks/useAuth';
import { policyApi } from '../../api/policyApi';
import { vehicleApi } from '../../api/vehicleApi';

/**
 * Formats ISO date string (YYYY-MM-DD) into readable format (e.g. 20 Nov 2026).
 *
 * @param {string} dateStr
 * @returns {string}
 */
function formatDate(dateStr) {
  if (!dateStr) return 'N/A';
  try {
    const date = new Date(dateStr);
    if (isNaN(date.getTime())) return dateStr;
    return date.toLocaleDateString('en-IN', {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
    });
  } catch {
    return dateStr;
  }
}

/**
 * Formats a currency amount using currency code.
 *
 * @param {number|string} amount
 * @param {string} [currency='INR']
 * @returns {string}
 */
function formatCurrency(amount, currency = 'INR') {
  if (amount === null || amount === undefined || amount === '') return 'N/A';
  const num = Number(amount);
  if (isNaN(num)) return String(amount);

  try {
    return new Intl.NumberFormat('en-IN', {
      style: 'currency',
      currency: currency || 'INR',
      maximumFractionDigits: 0,
    }).format(num);
  } catch {
    return `₹${num.toLocaleString('en-IN')}`;
  }
}

/**
 * Generates badge CSS classes based on policy status.
 *
 * @param {string} status
 * @returns {string}
 */
function getPolicyStatusBadge(status) {
  const normalized = (status || '').toUpperCase();
  switch (normalized) {
    case 'ACTIVE':
      return 'bg-emerald-50 text-emerald-700 border-emerald-200 ring-emerald-500/20';
    case 'EXPIRED':
      return 'bg-slate-100 text-slate-700 border-slate-200 ring-slate-500/10';
    case 'CANCELLED':
    case 'TERMINATED':
      return 'bg-red-50 text-red-700 border-red-200 ring-red-500/20';
    case 'PENDING':
    default:
      return 'bg-amber-50 text-amber-700 border-amber-200 ring-amber-500/20';
  }
}

/**
 * Extracts a friendly user display name from email address.
 *
 * @param {string} email
 * @returns {string}
 */
function getDisplayNameFromEmail(email) {
  if (!email) return 'Policyholder';
  const localPart = email.split('@')[0];
  return localPart
    .replace(/[._-]/g, ' ')
    .replace(/\b\w/g, (char) => char.toUpperCase());
}

/**
 * Premium MotorSure Policyholder Dashboard.
 *
 * Features:
 * - Welcome greeting with user details.
 * - Real data overview cards: Total Policies, Active Policies, Registered Vehicles.
 * - Quick Action cards (with coming soon states for non-existing routes).
 * - "My Policies" section fetching from GET /api/policies/my with loading, error, and empty states.
 * - "My Vehicles" section fetching from GET /api/vehicles/my with loading, error, and empty states.
 * - Cross-referencing policies with vehicle details via vehicleId.
 */
export function PolicyholderDashboard() {
  const { user } = useAuth();

  // Policies state (initialized to loading: true)
  const [policies, setPolicies] = useState([]);
  const [policiesLoading, setPoliciesLoading] = useState(true);
  const [policiesError, setPoliciesError] = useState('');

  // Vehicles state (initialized to loading: true)
  const [vehicles, setVehicles] = useState([]);
  const [vehiclesLoading, setVehiclesLoading] = useState(true);
  const [vehiclesError, setVehiclesError] = useState('');

  /**
   * Fetches the policyholder's policies from GET /api/policies/my.
   */
  const loadPolicies = useCallback(async () => {
    setPoliciesLoading(true);
    setPoliciesError('');
    try {
      const data = await policyApi.getMyPolicies();
      setPolicies(Array.isArray(data) ? data : []);
    } catch (err) {
      console.error('Failed to load policies:', err);
      setPoliciesError(
        err.userMessage ||
          err.response?.data?.message ||
          'Unable to load policies. Please check your connection or try again later.'
      );
    } finally {
      setPoliciesLoading(false);
    }
  }, []);

  /**
   * Fetches the policyholder's registered vehicles from GET /api/vehicles/my.
   */
  const loadVehicles = useCallback(async () => {
    setVehiclesLoading(true);
    setVehiclesError('');
    try {
      const data = await vehicleApi.getMyVehicles();
      setVehicles(Array.isArray(data) ? data : []);
    } catch (err) {
      console.error('Failed to load vehicles:', err);
      setVehiclesError(
        err.userMessage ||
          err.response?.data?.message ||
          'Unable to load registered vehicles.'
      );
    } finally {
      setVehiclesLoading(false);
    }
  }, []);

  // Fetch initial data asynchronously in effect
  useEffect(() => {
    let isMounted = true;

    async function fetchInitialData() {
      const [policiesResult, vehiclesResult] = await Promise.allSettled([
        policyApi.getMyPolicies(),
        vehicleApi.getMyVehicles(),
      ]);

      if (!isMounted) return;

      if (policiesResult.status === 'fulfilled') {
        setPolicies(Array.isArray(policiesResult.value) ? policiesResult.value : []);
      } else {
        setPoliciesError(
          policiesResult.reason?.userMessage ||
            policiesResult.reason?.response?.data?.message ||
            'Unable to load policies.'
        );
      }
      setPoliciesLoading(false);

      if (vehiclesResult.status === 'fulfilled') {
        setVehicles(Array.isArray(vehiclesResult.value) ? vehiclesResult.value : []);
      } else {
        setVehiclesError(
          vehiclesResult.reason?.userMessage ||
            vehiclesResult.reason?.response?.data?.message ||
            'Unable to load registered vehicles.'
        );
      }
      setVehiclesLoading(false);
    }

    fetchInitialData();

    return () => {
      isMounted = false;
    };
  }, []);

  // Derived metrics (strictly calculated from backend responses without fabrication)
  const totalPoliciesCount = policies.length;
  const activePoliciesCount = policies.filter(
    (p) => (p.status || '').toUpperCase() === 'ACTIVE'
  ).length;
  const totalVehiclesCount = vehicles.length;

  // Build a lookup map of vehicles by vehicleId for quick enrichment of policy cards
  const vehiclesMap = new Map();
  vehicles.forEach((v) => {
    if (v.vehicleId) {
      vehiclesMap.set(v.vehicleId, v);
    }
  });

  // Smooth scroll handler for quick action cards
  const scrollToSection = (sectionId) => {
    const el = document.getElementById(sectionId);
    if (el) {
      el.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
  };

  const displayName = getDisplayNameFromEmail(user?.email);

  return (
    <div className="space-y-8 pb-12">
      {/* ======================================================== */}
      {/* 1. WELCOME SECTION                                       */}
      {/* ======================================================== */}
      <div className="rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm sm:p-8">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="space-y-1">
            <div className="flex items-center gap-2">
              <span className="rounded-md bg-blue-50 px-2 py-0.5 text-xs font-semibold uppercase tracking-wider text-blue-700 border border-blue-200/60">
                Policyholder Portal
              </span>
              <span className="text-xs text-slate-400">Verified Member</span>
            </div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
              Welcome back, {displayName}
            </h1>
            <p className="text-sm text-slate-500">
              Manage your motor coverage, view active policies, and track registered vehicles all in one place.
            </p>
          </div>

          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={() => {
                loadPolicies();
                loadVehicles();
              }}
              disabled={policiesLoading || vehiclesLoading}
              className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 shadow-sm transition hover:bg-slate-50 hover:text-slate-900 focus:outline-none focus:ring-4 focus:ring-slate-100 disabled:opacity-50"
              title="Refresh all data"
            >
              <RotateCw
                className={`h-3.5 w-3.5 ${
                  policiesLoading || vehiclesLoading ? 'animate-spin text-blue-600' : ''
                }`}
              />
              <span>Refresh Data</span>
            </button>
          </div>
        </div>
      </div>

      {/* ======================================================== */}
      {/* 2. OVERVIEW CARDS (Real backend data)                     */}
      {/* ======================================================== */}
      <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
        {/* Total Policies Card */}
        <div className="flex items-center gap-4 rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm transition hover:shadow-md">
          <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl bg-blue-50 text-blue-600 border border-blue-100">
            <Shield className="h-6 w-6" />
          </div>
          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
              Total Policies
            </p>
            <div className="flex items-baseline gap-2">
              <span className="text-2xl font-bold text-slate-900 sm:text-3xl">
                {policiesLoading ? '—' : totalPoliciesCount}
              </span>
              <span className="text-xs text-slate-500">enrolled</span>
            </div>
          </div>
        </div>

        {/* Active Policies Card */}
        <div className="flex items-center gap-4 rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm transition hover:shadow-md">
          <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl bg-emerald-50 text-emerald-600 border border-emerald-100">
            <ShieldCheck className="h-6 w-6" />
          </div>
          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
              Active Coverage
            </p>
            <div className="flex items-baseline gap-2">
              <span className="text-2xl font-bold text-slate-900 sm:text-3xl">
                {policiesLoading ? '—' : activePoliciesCount}
              </span>
              <span className="text-xs font-medium text-emerald-600">
                {totalPoliciesCount > 0
                  ? `${Math.round((activePoliciesCount / totalPoliciesCount) * 100)}% active`
                  : 'policies in force'}
              </span>
            </div>
          </div>
        </div>

        {/* Registered Vehicles Card */}
        <div className="flex items-center gap-4 rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm transition hover:shadow-md sm:col-span-2 lg:col-span-1">
          <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl bg-indigo-50 text-indigo-600 border border-indigo-100">
            <Car className="h-6 w-6" />
          </div>
          <div>
            <p className="text-xs font-semibold uppercase tracking-wider text-slate-500">
              Registered Vehicles
            </p>
            <div className="flex items-baseline gap-2">
              <span className="text-2xl font-bold text-slate-900 sm:text-3xl">
                {vehiclesLoading ? '—' : totalVehiclesCount}
              </span>
              <span className="text-xs text-slate-500">under your account</span>
            </div>
          </div>
        </div>
      </div>

      {/* ======================================================== */}
      {/* 3. QUICK ACTIONS                                         */}
      {/* ======================================================== */}
      <div className="space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="text-base font-bold text-slate-900 sm:text-lg">Quick Actions</h2>
          <span className="text-xs text-slate-500">Common policyholder tasks</span>
        </div>

        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-5">
          {/* Action 1: View Policies (Active, scrolls to section) */}
          <button
            type="button"
            onClick={() => scrollToSection('policies-section')}
            className="group flex flex-col justify-between rounded-xl border border-slate-200/80 bg-white p-5 text-left shadow-sm transition-all hover:border-blue-300 hover:shadow-md"
          >
            <div className="flex items-center justify-between">
              <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-blue-50 text-blue-600 group-hover:bg-blue-600 group-hover:text-white transition-colors">
                <FileText className="h-5 w-5" />
              </div>
              <ArrowDown className="h-4 w-4 text-slate-400 group-hover:text-blue-600 transition-colors" />
            </div>
            <div className="mt-4">
              <h3 className="text-sm font-semibold text-slate-900 group-hover:text-blue-600 transition-colors">
                View My Policies
              </h3>
              <p className="text-xs text-slate-500">
                Inspect coverage terms, validity dates, and policy documents.
              </p>
            </div>
          </button>

          {/* Action 2: View Vehicles (Active, scrolls to section) */}
          <button
            type="button"
            onClick={() => scrollToSection('vehicles-section')}
            className="group flex flex-col justify-between rounded-xl border border-slate-200/80 bg-white p-5 text-left shadow-sm transition-all hover:border-indigo-300 hover:shadow-md"
          >
            <div className="flex items-center justify-between">
              <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-indigo-50 text-indigo-600 group-hover:bg-indigo-600 group-hover:text-white transition-colors">
                <Car className="h-5 w-5" />
              </div>
              <ArrowDown className="h-4 w-4 text-slate-400 group-hover:text-indigo-600 transition-colors" />
            </div>
            <div className="mt-4">
              <h3 className="text-sm font-semibold text-slate-900 group-hover:text-indigo-600 transition-colors">
                View My Vehicles
              </h3>
              <p className="text-xs text-slate-500">
                Review registered vehicle models, registration IDs, and IDV.
              </p>
            </div>
          </button>

          {/* Action 3: Get a Quote (Active link to /policyholder/quote) */}
          <Link
            to="/policyholder/quote"
            className="group flex flex-col justify-between rounded-xl border border-slate-200/80 bg-white p-5 text-left shadow-sm transition-all hover:border-emerald-300 hover:shadow-md"
          >
            <div className="flex items-center justify-between">
              <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-emerald-50 text-emerald-600 group-hover:bg-emerald-600 group-hover:text-white transition-colors">
                <Sparkles className="h-5 w-5" />
              </div>
              <span className="rounded-full bg-emerald-100 px-2 py-0.5 text-[10px] font-semibold text-emerald-800">
                Instant
              </span>
            </div>
            <div className="mt-4">
              <h3 className="text-sm font-semibold text-slate-900 group-hover:text-emerald-700 transition-colors">
                Get a Quote
              </h3>
              <p className="text-xs text-slate-500">
                Calculate real-time premium estimates for your vehicles.
              </p>
            </div>
          </Link>

          {/* Action 4: Track My Claims (Active link to /policyholder/claims) */}
          <Link
            to="/policyholder/claims"
            className="group flex flex-col justify-between rounded-xl border border-slate-200/80 bg-white p-5 text-left shadow-sm transition-all hover:border-blue-300 hover:shadow-md"
          >
            <div className="flex items-center justify-between">
              <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-blue-50 text-blue-600 group-hover:bg-blue-600 group-hover:text-white transition-colors">
                <ClipboardList className="h-5 w-5" />
              </div>
              <span className="rounded-full bg-blue-100 px-2 py-0.5 text-[10px] font-semibold text-blue-800">
                Track
              </span>
            </div>
            <div className="mt-4">
              <h3 className="text-sm font-semibold text-slate-900 group-hover:text-blue-600 transition-colors">
                My Claims
              </h3>
              <p className="text-xs text-slate-500">
                Track submitted claims, view status updates &amp; adjuster reviews.
              </p>
            </div>
          </Link>

          {/* Action 5: Report a Claim (Active link to /policyholder/claims/report) */}
          <Link
            to="/policyholder/claims/report"
            className="group flex flex-col justify-between rounded-xl border border-slate-200/80 bg-white p-5 text-left shadow-sm transition-all hover:border-red-300 hover:shadow-md"
          >
            <div className="flex items-center justify-between">
              <div className="flex h-10 w-10 items-center justify-center rounded-lg bg-red-50 text-red-600 group-hover:bg-red-600 group-hover:text-white transition-colors">
                <AlertTriangle className="h-5 w-5" />
              </div>
              <span className="rounded-full bg-red-100 px-2 py-0.5 text-[10px] font-semibold text-red-800">
                FNOL
              </span>
            </div>
            <div className="mt-4">
              <h3 className="text-sm font-semibold text-slate-900 group-hover:text-red-700 transition-colors">
                Report a Claim
              </h3>
              <p className="text-xs text-slate-500">
                File First Notice of Loss under your active policy.
              </p>
            </div>
          </Link>
        </div>
      </div>

      {/* ======================================================== */}
      {/* 4. MY POLICIES SECTION                                   */}
      {/* ======================================================== */}
      <section id="policies-section" className="space-y-4 pt-2">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <h2 className="text-lg font-bold text-slate-900 sm:text-xl">My Policies</h2>
            {!policiesLoading && (
              <span className="rounded-full bg-blue-100 px-2.5 py-0.5 text-xs font-semibold text-blue-800">
                {policies.length}
              </span>
            )}
          </div>
        </div>

        {/* Loading State */}
        {policiesLoading && (
          <div className="grid gap-4 sm:grid-cols-2">
            {[1, 2].map((i) => (
              <div
                key={i}
                className="animate-pulse rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-4"
              >
                <div className="flex justify-between items-center">
                  <div className="h-4 w-32 bg-slate-200 rounded"></div>
                  <div className="h-5 w-16 bg-slate-200 rounded-full"></div>
                </div>
                <div className="h-3 w-48 bg-slate-100 rounded"></div>
                <div className="border-t border-slate-100 pt-3 flex justify-between">
                  <div className="h-3 w-24 bg-slate-100 rounded"></div>
                  <div className="h-3 w-24 bg-slate-100 rounded"></div>
                </div>
              </div>
            ))}
          </div>
        )}

        {/* Error State */}
        {!policiesLoading && policiesError && (
          <div
            role="alert"
            className="flex items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800"
          >
            <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-red-600" />
            <div className="flex-1">
              <p className="font-semibold">Unable to load policies</p>
              <p className="text-xs text-red-700 mt-0.5">{policiesError}</p>
            </div>
            <button
              type="button"
              onClick={loadPolicies}
              className="rounded-lg bg-white px-3 py-1.5 text-xs font-semibold text-red-700 border border-red-300 shadow-sm hover:bg-red-50"
            >
              Try Again
            </button>
          </div>
        )}

        {/* Empty State */}
        {!policiesLoading && !policiesError && policies.length === 0 && (
          <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center shadow-sm">
            <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-blue-50 text-blue-600 mb-3">
              <Shield className="h-7 w-7" />
            </div>
            <h3 className="text-base font-bold text-slate-900">No Policies Found</h3>
            <p className="mx-auto mt-1 max-w-md text-xs text-slate-500 sm:text-sm">
              You haven&apos;t enrolled in any motor insurance policies yet. Once you purchase coverage, your active contracts and validity terms will appear here.
            </p>
          </div>
        )}

        {/* Populated Policies Grid */}
        {!policiesLoading && !policiesError && policies.length > 0 && (
          <div className="grid gap-4 sm:grid-cols-2">
            {policies.map((policy) => {
              const matchedVehicle = policy.vehicleId
                ? vehiclesMap.get(policy.vehicleId)
                : null;
              const statusBadgeClasses = getPolicyStatusBadge(policy.status);

              return (
                <div
                  key={policy.id || policy.policyNumber}
                  className="flex flex-col justify-between rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm transition hover:shadow-md space-y-4"
                >
                  {/* Top Bar: Policy Number & Status */}
                  <div className="flex items-start justify-between gap-3">
                    <div>
                      <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-400">
                        Policy Number
                      </span>
                      <h3 className="font-mono text-base font-bold text-slate-900">
                        {policy.policyNumber}
                      </h3>
                    </div>
                    <span
                      className={`rounded-full border px-2.5 py-0.5 text-xs font-semibold uppercase tracking-wider ring-1 ${statusBadgeClasses}`}
                    >
                      {policy.status || 'UNKNOWN'}
                    </span>
                  </div>

                  {/* Vehicle Information */}
                  <div className="rounded-xl bg-slate-50 p-3.5 border border-slate-100">
                    <div className="flex items-center gap-2 text-xs font-medium text-slate-500 mb-1">
                      <Car className="h-3.5 w-3.5 text-slate-400" />
                      <span>Covered Vehicle</span>
                    </div>
                    {matchedVehicle ? (
                      <div className="flex items-center justify-between text-sm">
                        <span className="font-semibold text-slate-800">
                          {matchedVehicle.year} {matchedVehicle.make} {matchedVehicle.model}
                        </span>
                        <span className="font-mono text-xs font-medium text-slate-600 bg-white px-2 py-0.5 rounded border border-slate-200">
                          {matchedVehicle.registrationNumber}
                        </span>
                      </div>
                    ) : policy.vehicleId ? (
                      <span className="text-xs text-slate-700 font-medium">
                        Vehicle ID #{policy.vehicleId}
                      </span>
                    ) : (
                      <span className="text-xs text-slate-400 italic">No vehicle assigned</span>
                    )}
                  </div>

                  {/* Validity Dates & Coverage Summary */}
                  <div className="grid grid-cols-2 gap-2 border-t border-slate-100 pt-3 text-xs">
                    <div>
                      <div className="flex items-center gap-1 text-slate-400 mb-0.5">
                        <Calendar className="h-3 w-3" />
                        <span>Valid Period</span>
                      </div>
                      <span className="font-medium text-slate-700">
                        {formatDate(policy.startDate)} — {formatDate(policy.endDate)}
                      </span>
                    </div>

                    <div className="text-right">
                      <div className="flex items-center justify-end gap-1 text-slate-400 mb-0.5">
                        <CheckCircle2 className="h-3 w-3" />
                        <span>Coverages</span>
                      </div>
                      <span className="font-medium text-slate-700">
                        {Array.isArray(policy.coverages) && policy.coverages.length > 0
                          ? `${policy.coverages.length} plan coverages`
                          : 'Standard Coverage'}
                      </span>
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </section>

      {/* ======================================================== */}
      {/* 5. MY VEHICLES SECTION                                   */}
      {/* ======================================================== */}
      <section id="vehicles-section" className="space-y-4 pt-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <h2 className="text-lg font-bold text-slate-900 sm:text-xl">Registered Vehicles</h2>
            {!vehiclesLoading && (
              <span className="rounded-full bg-indigo-100 px-2.5 py-0.5 text-xs font-semibold text-indigo-800">
                {vehicles.length}
              </span>
            )}
          </div>
          <Link
            to="/policyholder/vehicles/register"
            className="inline-flex items-center gap-1.5 rounded-xl border border-blue-200 bg-blue-50 px-3 py-1.5 text-xs font-semibold text-blue-700 shadow-sm transition hover:bg-blue-100"
          >
            <PlusCircle className="h-3.5 w-3.5" />
            <span>Register Vehicle</span>
          </Link>
        </div>

        {/* Loading State */}
        {vehiclesLoading && (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {[1, 2, 3].map((i) => (
              <div
                key={i}
                className="animate-pulse rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-3"
              >
                <div className="h-4 w-28 bg-slate-200 rounded"></div>
                <div className="h-5 w-40 bg-slate-200 rounded"></div>
                <div className="h-3 w-20 bg-slate-100 rounded"></div>
              </div>
            ))}
          </div>
        )}

        {/* Error State */}
        {!vehiclesLoading && vehiclesError && (
          <div
            role="alert"
            className="flex items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800"
          >
            <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-red-600" />
            <div className="flex-1">
              <p className="font-semibold">Unable to load vehicles</p>
              <p className="text-xs text-red-700 mt-0.5">{vehiclesError}</p>
            </div>
            <button
              type="button"
              onClick={loadVehicles}
              className="rounded-lg bg-white px-3 py-1.5 text-xs font-semibold text-red-700 border border-red-300 shadow-sm hover:bg-red-50"
            >
              Try Again
            </button>
          </div>
        )}

        {/* Empty State */}
        {!vehiclesLoading && !vehiclesError && vehicles.length === 0 && (
          <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center shadow-sm">
            <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-indigo-50 text-indigo-600 mb-3">
              <Car className="h-7 w-7" />
            </div>
            <h3 className="text-base font-bold text-slate-900">No Vehicles Registered</h3>
            <p className="mx-auto mt-1 max-w-md text-xs text-slate-500 sm:text-sm">
              You don&apos;t have any registered vehicles linked to your profile. Registered vehicles can be insured and selected when filing claims.
            </p>
            <div className="mt-5">
              <Link
                to="/policyholder/vehicles/register"
                className="inline-flex items-center gap-2 rounded-xl bg-blue-600 px-4 py-2.5 text-xs font-semibold text-white shadow-sm hover:bg-blue-700 transition"
              >
                <PlusCircle className="h-4 w-4" />
                <span>Register Your First Vehicle</span>
              </Link>
            </div>
          </div>
        )}

        {/* Populated Vehicles Grid */}
        {!vehiclesLoading && !vehiclesError && vehicles.length > 0 && (
          <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
            {vehicles.map((vehicle) => {
              // Check if vehicle has an active policy
              const hasActivePolicy = policies.some(
                (p) =>
                  p.vehicleId === vehicle.vehicleId &&
                  (p.status || '').toUpperCase() === 'ACTIVE'
              );

              return (
                <div
                  key={vehicle.vehicleId || vehicle.registrationNumber}
                  className="flex flex-col justify-between rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm transition hover:shadow-md space-y-4"
                >
                  {/* Top Bar: Plate & Active Indicator */}
                  <div className="flex items-start justify-between gap-2">
                    <span className="font-mono text-xs font-bold uppercase tracking-wider text-slate-800 bg-amber-50 border-2 border-slate-700 px-2.5 py-1 rounded shadow-inner">
                      {vehicle.registrationNumber}
                    </span>
                    {hasActivePolicy ? (
                      <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2 py-0.5 text-[10px] font-semibold text-emerald-700 border border-emerald-200">
                        <span className="h-1.5 w-1.5 rounded-full bg-emerald-500"></span>
                        Insured
                      </span>
                    ) : (
                      <span className="inline-flex items-center gap-1 rounded-full bg-slate-100 px-2 py-0.5 text-[10px] font-medium text-slate-600 border border-slate-200">
                        Uninsured
                      </span>
                    )}
                  </div>

                  {/* Make, Model & Year */}
                  <div>
                    <h3 className="text-base font-bold text-slate-900">
                      {vehicle.make} {vehicle.model}
                    </h3>
                    <p className="text-xs text-slate-500 mt-0.5">
                      Year of Manufacture: <span className="font-semibold text-slate-700">{vehicle.year}</span>
                    </p>
                  </div>

                  {/* Vehicle Details */}
                  <div className="border-t border-slate-100 pt-3 flex items-center justify-between text-xs text-slate-600">
                    {/* Fuel Type */}
                    <div className="flex items-center gap-1.5">
                      <Fuel className="h-3.5 w-3.5 text-slate-400" />
                      <span className="font-medium uppercase">{vehicle.fuelType || 'Standard'}</span>
                    </div>

                    {/* Insured Declared Value (IDV) */}
                    <div className="flex items-center gap-1">
                      <span className="text-slate-400">IDV:</span>
                      <span className="font-semibold text-slate-800">
                        {formatCurrency(vehicle.defaultInsuredDeclaredValue)}
                      </span>
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </section>
    </div>
  );
}

export default PolicyholderDashboard;

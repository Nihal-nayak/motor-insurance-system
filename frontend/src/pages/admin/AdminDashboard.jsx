import { useState, useEffect, useCallback, useMemo } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertCircle,
  CheckCircle2,
  Clock,
  ExternalLink,
  Filter,
  Inbox,
  Info,
  Loader2,
  RotateCw,
  Search,
  Shield,
  User,
  UserCheck,
  X,
  Layers,
  TrendingUp,
  FileCheck,
} from 'lucide-react';
import { useAuth } from '../../hooks/useAuth';
import { claimApi } from '../../api/claimApi';
import { AdjusterSelect } from '../../components/AdjusterSelect';

// ---------------------------------------------------------------------------
// Helpers — declared at module scope for strict ESLint compliance
// ---------------------------------------------------------------------------

function formatCurrency(amount) {
  if (amount === null || amount === undefined || amount === '') return '—';
  const num = Number(amount);
  if (Number.isNaN(num)) return String(amount);
  try {
    return new Intl.NumberFormat('en-IN', {
      style: 'currency',
      currency: 'INR',
      maximumFractionDigits: 0,
    }).format(num);
  } catch {
    return `₹${num.toLocaleString('en-IN')}`;
  }
}

function formatDate(dt) {
  if (!dt) return '—';
  try {
    return new Date(dt).toLocaleDateString('en-IN', {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
    });
  } catch {
    return dt;
  }
}

function getClaimStatusBadge(status) {
  switch ((status || '').toUpperCase()) {
    case 'FNOL_RECEIVED':
      return 'bg-blue-50 text-blue-700 border-blue-200';
    case 'UNDER_REVIEW':
      return 'bg-amber-50 text-amber-700 border-amber-200';
    case 'INVESTIGATION':
      return 'bg-indigo-50 text-indigo-700 border-indigo-200';
    case 'APPROVED':
      return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    case 'REJECTED':
      return 'bg-red-50 text-red-700 border-red-200';
    case 'SETTLEMENT_PENDING':
      return 'bg-purple-50 text-purple-700 border-purple-200';
    case 'SETTLED':
      return 'bg-teal-50 text-teal-700 border-teal-200';
    case 'CLOSED':
      return 'bg-slate-100 text-slate-700 border-slate-300';
    default:
      return 'bg-slate-100 text-slate-700 border-slate-200';
  }
}

const LIFECYCLE_STATUSES = [
  'FNOL_RECEIVED',
  'UNDER_REVIEW',
  'INVESTIGATION',
  'APPROVED',
  'SETTLEMENT_PENDING',
  'SETTLED',
  'REJECTED',
  'CLOSED',
];

// ---------------------------------------------------------------------------
// Component
// ---------------------------------------------------------------------------

export function AdminDashboard() {
  const { user } = useAuth();

  // --- Claims State ---
  const [unassignedClaims, setUnassignedClaims] = useState([]);
  const [assignedClaims, setAssignedClaims] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // --- Filter & Search State ---
  const [searchQuery, setSearchQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [assignmentFilter, setAssignmentFilter] = useState('ALL'); // 'ALL' | 'UNASSIGNED' | 'ASSIGNED'

  // --- Quick Adjuster Assignment Modal State ---
  const [assignModalClaim, setAssignModalClaim] = useState(null);
  const [selectedAdjusterId, setSelectedAdjusterId] = useState(null);
  const [selectedAdjusterName, setSelectedAdjusterName] = useState('');
  const [assignLoading, setAssignLoading] = useState(false);
  const [assignError, setAssignError] = useState('');
  const [assignSuccess, setAssignSuccess] = useState('');

  /**
   * Refreshes dashboard claims from Spring Boot endpoints.
   */
  const loadDashboardData = useCallback(async () => {
    setLoading(true);
    setError('');

    try {
      const [unassignedRes, assignedRes] = await Promise.allSettled([
        claimApi.getUnassignedClaims(),
        claimApi.getAssignedClaims(),
      ]);

      if (unassignedRes.status === 'fulfilled') {
        setUnassignedClaims(Array.isArray(unassignedRes.value) ? unassignedRes.value : []);
      } else {
        console.warn('Failed to load unassigned claims:', unassignedRes.reason);
      }

      if (assignedRes.status === 'fulfilled') {
        setAssignedClaims(Array.isArray(assignedRes.value) ? assignedRes.value : []);
      } else {
        console.warn('Failed to load assigned claims:', assignedRes.reason);
      }

      if (unassignedRes.status === 'rejected' && assignedRes.status === 'rejected') {
        setError(
          unassignedRes.reason?.userMessage ||
            'Unable to connect to the claims management service. Please check your connection or try again later.'
        );
      }
    } catch (err) {
      console.error('Admin dashboard data fetch failed:', err);
      setError('An unexpected error occurred while loading dashboard metrics.');
    } finally {
      setLoading(false);
    }
  }, []);

  /**
   * Initial data load without synchronous setState in effect body.
   */
  useEffect(() => {
    let isMounted = true;

    async function fetchInitialData() {
      try {
        const [unassignedRes, assignedRes] = await Promise.allSettled([
          claimApi.getUnassignedClaims(),
          claimApi.getAssignedClaims(),
        ]);

        if (!isMounted) return;

        if (unassignedRes.status === 'fulfilled') {
          setUnassignedClaims(Array.isArray(unassignedRes.value) ? unassignedRes.value : []);
        }

        if (assignedRes.status === 'fulfilled') {
          setAssignedClaims(Array.isArray(assignedRes.value) ? assignedRes.value : []);
        }

        if (unassignedRes.status === 'rejected' && assignedRes.status === 'rejected') {
          setError(
            unassignedRes.reason?.userMessage ||
              'Unable to connect to the claims management service. Please check your connection or try again later.'
          );
        }
      } catch (err) {
        if (!isMounted) return;
        console.error('Admin dashboard initial data load failed:', err);
        setError('An unexpected error occurred while loading dashboard metrics.');
      } finally {
        if (isMounted) {
          setLoading(false);
        }
      }
    }

    fetchInitialData();

    return () => {
      isMounted = false;
    };
  }, []);

  // Combined claims list for distribution and monitoring
  const allMonitoredClaims = useMemo(() => {
    const map = new Map();
    [...unassignedClaims, ...assignedClaims].forEach((c) => {
      if (c && c.claimNumber) {
        map.set(c.claimNumber, c);
      }
    });
    return Array.from(map.values());
  }, [unassignedClaims, assignedClaims]);

  // Total reported loss across unassigned claims
  const totalUnassignedExposure = useMemo(() => {
    return unassignedClaims.reduce((acc, c) => acc + (Number(c.reportedLoss) || 0), 0);
  }, [unassignedClaims]);

  // Total reported loss across all monitored claims
  const totalMonitoredExposure = useMemo(() => {
    return allMonitoredClaims.reduce((acc, c) => acc + (Number(c.reportedLoss) || 0), 0);
  }, [allMonitoredClaims]);

  // Status breakdown computed from real backend records
  const statusDistribution = useMemo(() => {
    const counts = {};
    allMonitoredClaims.forEach((c) => {
      const st = (c.status || 'UNKNOWN').toUpperCase();
      counts[st] = (counts[st] || 0) + 1;
    });
    return counts;
  }, [allMonitoredClaims]);

  // Filtered and searched claims
  const filteredClaims = useMemo(() => {
    return allMonitoredClaims.filter((c) => {
      const query = searchQuery.trim().toLowerCase();
      const matchesQuery =
        !query ||
        (c.claimNumber || '').toLowerCase().includes(query) ||
        (c.incidentLocation || '').toLowerCase().includes(query) ||
        (c.incidentDescription || '').toLowerCase().includes(query) ||
        String(c.policyId || '').includes(query);

      const matchesStatus =
        statusFilter === 'ALL' || (c.status || '').toUpperCase() === statusFilter;

      const matchesAssignment =
        assignmentFilter === 'ALL'
          ? true
          : assignmentFilter === 'UNASSIGNED'
          ? c.assignedAdjusterId == null
          : c.assignedAdjusterId != null;

      return matchesQuery && matchesStatus && matchesAssignment;
    });
  }, [allMonitoredClaims, searchQuery, statusFilter, assignmentFilter]);

  // Unique status values for the filter dropdown
  const uniqueStatuses = useMemo(() => {
    const set = new Set();
    allMonitoredClaims.forEach((c) => {
      if (c.status) set.add(c.status.toUpperCase());
    });
    return Array.from(set).sort();
  }, [allMonitoredClaims]);

  // --- Quick Adjuster Assignment Action ---
  const handleOpenAssignModal = (claim) => {
    setAssignModalClaim(claim);
    setSelectedAdjusterId(null);
    setSelectedAdjusterName('');
    setAssignError('');
    setAssignSuccess('');
  };

  const handleConfirmAssignment = async () => {
    if (!selectedAdjusterId) {
      setAssignError('Please select an adjuster from the list.');
      return;
    }

    setAssignLoading(true);
    setAssignError('');

    try {
      const result = await claimApi.assignAdjuster(
        assignModalClaim.claimNumber,
        selectedAdjusterId
      );

      setAssignSuccess(
        `Claim ${result.claimNumber} successfully assigned to ${selectedAdjusterName || 'selected adjuster'}.`
      );
      setAssignModalClaim(null);
      setSelectedAdjusterId(null);
      setSelectedAdjusterName('');
      // Reload lists
      await loadDashboardData();
    } catch (err) {
      const msg =
        err.response?.data?.message ||
        err.userMessage ||
        'Failed to assign adjuster. Please verify the adjuster is active.';
      setAssignError(msg);
    } finally {
      setAssignLoading(false);
    }
  };

  return (
    <div className="space-y-8 pb-12">
      {/* ================================================================ */}
      {/* 1. WELCOME & OPERATIONS HEADER                                   */}
      {/* ================================================================ */}
      <div className="rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm sm:p-8">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="space-y-1">
            <div className="flex items-center gap-2">
              <span className="rounded-md bg-slate-900 px-2 py-0.5 text-xs font-bold uppercase tracking-wider text-white">
                Admin Console
              </span>
              <span className="text-xs text-slate-400">Session ID #{user?.userId || '1'}</span>
            </div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
              Operations &amp; Claims Management
            </h1>
            <p className="text-xs text-slate-500 max-w-2xl">
              Supervise the active claims queue, track adjuster allocations, and monitor real-time operational metrics across MotorSure.
            </p>
          </div>

          <div className="flex items-center gap-2.5 self-start sm:self-auto">
            <Link
              to="/admin/users"
              className="inline-flex items-center gap-1.5 rounded-xl border border-blue-200 bg-blue-50 px-3.5 py-2 text-xs font-semibold text-blue-700 shadow-sm transition hover:bg-blue-100"
            >
              <UserCheck className="h-3.5 w-3.5" />
              <span>Adjuster Assignment</span>
            </Link>

            <button
              type="button"
              onClick={loadDashboardData}
              disabled={loading}
              className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 shadow-sm transition hover:bg-slate-50 disabled:opacity-50"
            >
              <RotateCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin text-blue-600' : 'text-slate-500'}`} />
              <span>Refresh</span>
            </button>
          </div>
        </div>
      </div>

      {/* Global Notification Banners */}
      {error && (
        <div
          role="alert"
          className="flex items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-900 shadow-sm"
        >
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-red-600" />
          <div className="flex-1 space-y-1">
            <p className="font-bold">Dashboard Service Alert</p>
            <p>{error}</p>
          </div>
          <button
            type="button"
            onClick={loadDashboardData}
            className="rounded-lg bg-red-700 px-3 py-1 font-semibold text-white hover:bg-red-800"
          >
            Retry
          </button>
        </div>
      )}

      {assignSuccess && (
        <div
          role="status"
          className="flex items-center justify-between rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-xs text-emerald-900 shadow-sm"
        >
          <div className="flex items-center gap-2.5">
            <CheckCircle2 className="h-4 w-4 text-emerald-600 shrink-0" />
            <span className="font-semibold">{assignSuccess}</span>
          </div>
          <button
            type="button"
            onClick={() => setAssignSuccess('')}
            className="text-emerald-700 hover:text-emerald-900"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {/* ================================================================ */}
      {/* 2. OPERATIONAL KPI METRICS CARDS                                 */}
      {/* ================================================================ */}
      <div className="space-y-3">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-slate-500">
            <Layers className="h-4 w-4 text-slate-400" />
            <span>Monitored Queue Performance</span>
          </div>
          <div className="flex items-center gap-1.5 text-[11px] text-slate-500 bg-slate-100/80 px-2.5 py-1 rounded-lg">
            <Info className="h-3 w-3 text-slate-400" />
            <span>Data scope: active unassigned &amp; admin-assigned claims</span>
          </div>
        </div>

        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {/* Card 1: Unassigned Queue */}
          <div className="rounded-2xl border border-amber-200/80 bg-amber-50/30 p-5 shadow-xs transition hover:shadow-sm space-y-3">
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold text-amber-900">Unassigned Claims</span>
              <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-amber-100 text-amber-800">
                <Inbox className="h-5 w-5" />
              </div>
            </div>
            <div>
              <span className="text-3xl font-extrabold text-amber-950 font-mono">
                {loading ? '—' : unassignedClaims.length}
              </span>
              <p className="text-xs text-amber-800/80 mt-1">
                Awaiting adjuster assignment
              </p>
            </div>
            <div className="pt-2 border-t border-amber-200/50 flex items-center justify-between text-[11px]">
              <span className="text-amber-800/70">Exposure: {formatCurrency(totalUnassignedExposure)}</span>
              {unassignedClaims.length > 0 ? (
                <span className="rounded-full bg-amber-200/70 text-amber-900 px-2 py-0.5 font-bold text-[10px]">
                  Needs Action
                </span>
              ) : (
                <span className="rounded-full bg-emerald-100 text-emerald-800 px-2 py-0.5 font-semibold text-[10px]">
                  All Assigned
                </span>
              )}
            </div>
          </div>

          {/* Card 2: Admin-Managed Claims */}
          <div className="rounded-2xl border border-blue-200/80 bg-blue-50/30 p-5 shadow-xs transition hover:shadow-sm space-y-3">
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold text-blue-900">Admin-Managed</span>
              <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-blue-100 text-blue-700">
                <Shield className="h-5 w-5" />
              </div>
            </div>
            <div>
              <span className="text-3xl font-extrabold text-blue-950 font-mono">
                {loading ? '—' : assignedClaims.length}
              </span>
              <p className="text-xs text-blue-800/80 mt-1">
                Assigned directly to your admin ID
              </p>
            </div>
            <div className="pt-2 border-t border-blue-200/50 flex items-center justify-between text-[11px]">
              <span className="text-blue-800/70">Active handling queue</span>
              <span className="rounded-full bg-blue-100 text-blue-800 px-2 py-0.5 font-medium text-[10px]">
                Admin Scope
              </span>
            </div>
          </div>

          {/* Card 3: Queue Reported Loss Exposure */}
          <div className="rounded-2xl border border-emerald-200/80 bg-emerald-50/30 p-5 shadow-xs transition hover:shadow-sm space-y-3">
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold text-emerald-900">Monitored Loss Exposure</span>
              <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-emerald-100 text-emerald-700">
                <TrendingUp className="h-5 w-5" />
              </div>
            </div>
            <div>
              <span className="text-2xl font-extrabold text-emerald-950 font-mono sm:text-3xl">
                {loading ? '—' : formatCurrency(totalMonitoredExposure)}
              </span>
              <p className="text-xs text-emerald-800/80 mt-1">
                Sum of reported claim values
              </p>
            </div>
            <div className="pt-2 border-t border-emerald-200/50 flex items-center justify-between text-[11px]">
              <span className="text-emerald-800/70">Currency: INR (₹)</span>
              <span className="rounded-full bg-emerald-100 text-emerald-800 px-2 py-0.5 font-medium text-[10px]">
                Evaluated
              </span>
            </div>
          </div>

          {/* Card 4: Total Monitored Claims */}
          <div className="rounded-2xl border border-slate-200/80 bg-white p-5 shadow-xs transition hover:shadow-sm space-y-3">
            <div className="flex items-center justify-between">
              <span className="text-xs font-semibold text-slate-700">Monitored Stream</span>
              <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-slate-100 text-slate-700">
                <FileCheck className="h-5 w-5" />
              </div>
            </div>
            <div>
              <span className="text-3xl font-extrabold text-slate-900 font-mono">
                {loading ? '—' : allMonitoredClaims.length}
              </span>
              <p className="text-xs text-slate-500 mt-1">
                Total deduplicated claims in scope
              </p>
            </div>
            <div className="pt-2 border-t border-slate-100 flex items-center justify-between text-[11px]">
              <span className="text-slate-500">Unassigned + Assigned</span>
              <span className="rounded-full bg-slate-100 px-2 py-0.5 font-medium text-slate-700 text-[10px]">
                Live Stream
              </span>
            </div>
          </div>
        </div>
      </div>

      {/* ================================================================ */}
      {/* 3. CLAIM STATUS DISTRIBUTION                                     */}
      {/* ================================================================ */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-5">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2 border-b border-slate-100 pb-4">
          <div>
            <h2 className="text-base font-bold text-slate-900">
              Claim Lifecycle Stage Breakdown
            </h2>
            <p className="text-xs text-slate-500">
              Distribution of monitored claims across each statutory lifecycle state
            </p>
          </div>
          <span className="rounded-full bg-slate-100 px-3 py-1 text-xs font-semibold text-slate-700 self-start sm:self-auto">
            {allMonitoredClaims.length} Total Claims Monitored
          </span>
        </div>

        {allMonitoredClaims.length === 0 && !loading ? (
          <p className="text-xs text-slate-400 italic">No claims available to compute distribution.</p>
        ) : (
          <div className="space-y-4">
            {/* Horizontal Segmented Progress Bar */}
            <div className="h-3 w-full rounded-full bg-slate-100 overflow-hidden flex shadow-inner">
              {LIFECYCLE_STATUSES.map((status) => {
                const count = statusDistribution[status] || 0;
                if (count === 0) return null;
                const percentage = ((count / allMonitoredClaims.length) * 100).toFixed(1);

                const colorClass =
                  status === 'FNOL_RECEIVED'
                    ? 'bg-blue-500'
                    : status === 'UNDER_REVIEW'
                    ? 'bg-amber-500'
                    : status === 'INVESTIGATION'
                    ? 'bg-indigo-500'
                    : status === 'APPROVED'
                    ? 'bg-emerald-500'
                    : status === 'SETTLEMENT_PENDING'
                    ? 'bg-purple-500'
                    : status === 'SETTLED'
                    ? 'bg-teal-500'
                    : status === 'REJECTED'
                    ? 'bg-red-500'
                    : 'bg-slate-400';

                return (
                  <div
                    key={status}
                    style={{ width: `${percentage}%` }}
                    className={`${colorClass} transition-all duration-300`}
                    title={`${status.replace(/_/g, ' ')}: ${count} (${percentage}%)`}
                  />
                );
              })}
            </div>

            {/* Grid Status Cards */}
            <div className="grid gap-3 grid-cols-2 sm:grid-cols-4 lg:grid-cols-8">
              {LIFECYCLE_STATUSES.map((status) => {
                const count = statusDistribution[status] || 0;
                const badgeClass = getClaimStatusBadge(status);

                return (
                  <div
                    key={status}
                    className="rounded-xl border border-slate-100 bg-slate-50/70 p-3 text-center space-y-1"
                  >
                    <span
                      className={`inline-block rounded-md border px-1.5 py-0.5 text-[9px] font-bold uppercase tracking-wider ${badgeClass}`}
                    >
                      {status.replace(/_/g, ' ')}
                    </span>
                    <span className="block text-lg font-bold text-slate-900 font-mono">
                      {count}
                    </span>
                    <span className="block text-[10px] text-slate-400">
                      {allMonitoredClaims.length > 0
                        ? `${((count / allMonitoredClaims.length) * 100).toFixed(0)}%`
                        : '0%'}
                    </span>
                  </div>
                );
              })}
            </div>
          </div>
        )}
      </div>

      {/* ================================================================ */}
      {/* 4. RECENT CLAIMS QUEUE (SEARCHABLE, FILTERABLE, ACTIONABLE)       */}
      {/* ================================================================ */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-5">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 border-b border-slate-100 pb-4">
          <div className="flex items-center gap-2.5">
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-blue-50 text-blue-700">
              <Inbox className="h-5 w-5" />
            </div>
            <div>
              <h2 className="text-base font-bold text-slate-900">
                Claims Queue &amp; Allocation Desk
              </h2>
              <p className="text-xs text-slate-500">
                Inspect claims, assign adjusters, and review adjudication workflows
              </p>
            </div>
          </div>

          <span className="rounded-full bg-slate-100 px-3 py-1 text-xs font-semibold text-slate-700 self-start sm:self-auto">
            {filteredClaims.length} of {allMonitoredClaims.length} displayed
          </span>
        </div>

        {/* Search & Filter Controls */}
        <div className="grid grid-cols-1 md:grid-cols-4 gap-3">
          <div className="relative md:col-span-2">
            <Search className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
            <input
              type="text"
              placeholder="Search claim #, location, policy ID, or description…"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              className="w-full rounded-xl border border-slate-300 pl-9 pr-4 py-2 text-xs text-slate-900 placeholder:text-slate-400 focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
            />
          </div>

          {/* Status Filter */}
          <div className="flex items-center gap-1.5">
            <Filter className="h-3.5 w-3.5 text-slate-400 shrink-0" />
            <select
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value)}
              className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs text-slate-800 font-medium focus:border-blue-600 focus:outline-none"
            >
              <option value="ALL">All Statuses ({allMonitoredClaims.length})</option>
              {uniqueStatuses.map((st) => (
                <option key={st} value={st}>
                  {st.replace(/_/g, ' ')} ({statusDistribution[st] || 0})
                </option>
              ))}
            </select>
          </div>

          {/* Assignment Filter */}
          <div className="flex items-center gap-1.5">
            <User className="h-3.5 w-3.5 text-slate-400 shrink-0" />
            <select
              value={assignmentFilter}
              onChange={(e) => setAssignmentFilter(e.target.value)}
              className="w-full rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs text-slate-800 font-medium focus:border-blue-600 focus:outline-none"
            >
              <option value="ALL">All Assignments</option>
              <option value="UNASSIGNED">Unassigned Only ({unassignedClaims.length})</option>
              <option value="ASSIGNED">Assigned Only ({allMonitoredClaims.length - unassignedClaims.length})</option>
            </select>
          </div>
        </div>

        {/* Claims Table */}
        {loading ? (
          <div className="space-y-2 py-4">
            {[1, 2, 3, 4].map((i) => (
              <div key={i} className="h-14 animate-pulse rounded-xl bg-slate-100" />
            ))}
          </div>
        ) : filteredClaims.length === 0 ? (
          <div className="rounded-xl border border-dashed border-slate-200 bg-slate-50 p-8 text-center space-y-2">
            <CheckCircle2 className="mx-auto h-8 w-8 text-emerald-500" />
            <h3 className="text-sm font-bold text-slate-800">
              No Claims Match Active Filters
            </h3>
            <p className="text-xs text-slate-500 max-w-md mx-auto">
              {searchQuery || statusFilter !== 'ALL' || assignmentFilter !== 'ALL'
                ? 'Try resetting your search query or filters to view all monitored claims.'
                : 'All claims are assigned or processed. The assignment queue is currently clear.'}
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
            <table className="w-full text-left text-xs">
              <thead className="bg-slate-50 text-[10px] font-semibold uppercase tracking-wider text-slate-500 border-b border-slate-200">
                <tr>
                  <th className="py-3 px-3.5">Claim Number</th>
                  <th className="py-3 px-3">Policy ID</th>
                  <th className="py-3 px-3">Incident Date</th>
                  <th className="py-3 px-3">Location</th>
                  <th className="py-3 px-3">Reported Loss</th>
                  <th className="py-3 px-3">Status</th>
                  <th className="py-3 px-3">Assignment</th>
                  <th className="py-3 px-3.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-slate-700">
                {filteredClaims.map((claim) => {
                  const badgeClass = getClaimStatusBadge(claim.status);
                  const isUnassigned = claim.assignedAdjusterId == null;

                  return (
                    <tr key={claim.id || claim.claimNumber} className="hover:bg-slate-50/80 transition">
                      <td className="py-3 px-3.5 font-mono font-bold text-slate-900">
                        <Link
                          to={`/adjuster/claims/${claim.claimNumber}`}
                          className="hover:text-blue-600 transition flex items-center gap-1"
                        >
                          <span>{claim.claimNumber}</span>
                          <ExternalLink className="h-3 w-3 text-slate-400" />
                        </Link>
                      </td>
                      <td className="py-3 px-3 font-mono text-slate-600">
                        #{claim.policyId || '—'}
                      </td>
                      <td className="py-3 px-3 text-slate-600 whitespace-nowrap">
                        {formatDate(claim.incidentDate)}
                      </td>
                      <td className="py-3 px-3 text-slate-600 max-w-xs truncate" title={claim.incidentLocation}>
                        {claim.incidentLocation || 'Not specified'}
                      </td>
                      <td className="py-3 px-3 font-medium text-slate-900 whitespace-nowrap">
                        {formatCurrency(claim.reportedLoss)}
                      </td>
                      <td className="py-3 px-3 whitespace-nowrap">
                        <span
                          className={`inline-block rounded-full border px-2.5 py-0.5 text-[10px] font-bold uppercase tracking-wider ${badgeClass}`}
                        >
                          {(claim.status || '—').replace(/_/g, ' ')}
                        </span>
                      </td>
                      <td className="py-3 px-3 whitespace-nowrap">
                        {isUnassigned ? (
                          <span className="inline-flex items-center gap-1 rounded-md bg-amber-50 text-amber-800 border border-amber-200 px-2 py-0.5 text-[10px] font-semibold">
                            <Clock className="h-3 w-3" />
                            <span>Unassigned</span>
                          </span>
                        ) : (
                          <span className="inline-flex items-center gap-1 text-[11px] text-slate-700 font-medium">
                            <User className="h-3 w-3 text-slate-400" />
                            <span>Adjuster #{claim.assignedAdjusterId}</span>
                          </span>
                        )}
                      </td>
                      <td className="py-3 px-3.5 text-right whitespace-nowrap">
                        <div className="flex items-center justify-end gap-1.5">
                          {isUnassigned && (
                            <button
                              type="button"
                              onClick={() => handleOpenAssignModal(claim)}
                              className="inline-flex items-center gap-1 rounded-lg bg-blue-50 hover:bg-blue-100 text-blue-700 border border-blue-200 px-2.5 py-1 text-[11px] font-semibold transition"
                            >
                              <UserCheck className="h-3 w-3" />
                              <span>Assign</span>
                            </button>
                          )}
                          <Link
                            to={`/adjuster/claims/${claim.claimNumber}`}
                            className="inline-flex items-center gap-1 rounded-lg bg-slate-100 hover:bg-slate-200 text-slate-700 px-2.5 py-1 text-[11px] font-semibold transition"
                          >
                            <span>Inspect</span>
                            <ExternalLink className="h-3 w-3" />
                          </Link>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* ================================================================ */}
      {/* 5. AUDIT LOGGING & OPERATIONAL GOVERNANCE                        */}
      {/* ================================================================ */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-4">
        <div className="flex items-center gap-2.5 border-b border-slate-100 pb-4">
          <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-slate-100 text-slate-700">
            <Shield className="h-5 w-5" />
          </div>
          <div>
            <h2 className="text-base font-bold text-slate-900">
              Operational Governance &amp; Compliance Records
            </h2>
            <p className="text-xs text-slate-500">
              Automated compliance logging tracks assignments, claim resolutions, and disbursements
            </p>
          </div>
        </div>

        <div className="grid gap-4 sm:grid-cols-2 text-xs">
          <div className="rounded-xl border border-slate-200 bg-slate-50/50 p-4 space-y-2">
            <div className="flex items-center justify-between">
              <span className="font-bold text-slate-900">Audit Logging Engine</span>
              <span className="inline-flex items-center gap-1 rounded-full bg-emerald-100 text-emerald-800 px-2 py-0.5 text-[10px] font-semibold">
                <CheckCircle2 className="h-3 w-3" />
                <span>Active</span>
              </span>
            </div>
            <p className="text-slate-600 leading-relaxed">
              System audit trails record all key claim lifecycle events:
            </p>
            <ul className="text-slate-600 space-y-1 list-disc list-inside">
              <li>Adjuster assignment and caseload allocation</li>
              <li>Claim assessment and settlement calculations</li>
              <li>Settlement payout authorizations and disbursements</li>
              <li>Permanent claim closure and file archiving</li>
            </ul>
          </div>

          <div className="rounded-xl border border-blue-100 bg-blue-50/50 p-4 space-y-2">
            <div className="flex items-center gap-2 font-bold text-blue-900">
              <Info className="h-4 w-4 text-blue-600" />
              <span>Operational Governance Note</span>
            </div>
            <p className="text-blue-800 leading-relaxed">
              Important claim actions and state transitions are recorded in the system audit history for traceability.
            </p>
            <p className="text-[11px] text-blue-700/80">
              * To assign adjusters to pending claims, use the inline table action above or visit the dedicated Adjuster Assignment workspace.
            </p>
          </div>
        </div>
      </div>

      {/* ================================================================ */}
      {/* MODAL: QUICK ADJUSTER ASSIGNMENT                                 */}
      {/* ================================================================ */}
      {assignModalClaim && (
        <div
          role="dialog"
          aria-modal="true"
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 backdrop-blur-sm p-4"
        >
          <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl border border-slate-200 space-y-4">
            <div className="flex items-start justify-between">
              <div className="flex items-center gap-3">
                <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-blue-100 text-blue-700">
                  <UserCheck className="h-5 w-5" />
                </div>
                <div>
                  <h3 className="text-base font-bold text-slate-900">Assign Adjuster</h3>
                  <p className="text-xs text-slate-500 font-mono">Claim: {assignModalClaim.claimNumber}</p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setAssignModalClaim(null)}
                disabled={assignLoading}
                className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-600 transition"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            {assignError && (
              <div
                role="alert"
                className="flex items-start gap-2.5 rounded-xl border border-red-200 bg-red-50 p-3 text-xs text-red-900 shadow-sm"
              >
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-red-600" />
                <div className="space-y-0.5">
                  <p className="font-bold">Validation Error</p>
                  <p>{assignError}</p>
                </div>
              </div>
            )}

            <AdjusterSelect
              id="adminDashboardAdjusterSelect"
              label="Select Adjuster"
              value={selectedAdjusterId}
              onChange={(id, adjObj) => {
                setSelectedAdjusterId(id);
                setSelectedAdjusterName(adjObj?.fullName || '');
                setAssignError('');
              }}
              disabled={assignLoading}
            />

            {selectedAdjusterName && (
              <div className="rounded-xl border border-blue-100 bg-blue-50/60 p-3 text-xs text-blue-900">
                <span className="text-[11px] font-semibold text-blue-600 uppercase tracking-wider block">
                  Selected Adjuster
                </span>
                <span className="font-bold text-slate-800 text-sm mt-0.5 block">
                  {selectedAdjusterName}
                </span>
              </div>
            )}

            <div className="flex items-center justify-end gap-3 pt-3 border-t border-slate-100">
              <button
                type="button"
                onClick={() => setAssignModalClaim(null)}
                disabled={assignLoading}
                className="rounded-xl border border-slate-200 px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={handleConfirmAssignment}
                disabled={!selectedAdjusterId || assignLoading}
                className="rounded-xl bg-blue-600 hover:bg-blue-700 px-4 py-2 text-xs font-semibold text-white shadow-sm transition disabled:opacity-50 flex items-center gap-1.5"
              >
                {assignLoading && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
                {assignLoading ? 'Assigning...' : 'Assign Adjuster'}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

export default AdminDashboard;

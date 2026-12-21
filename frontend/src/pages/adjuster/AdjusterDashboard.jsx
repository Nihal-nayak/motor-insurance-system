import { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertCircle,
  ArrowRight,
  Calendar,
  CheckCircle,
  Clock,
  Cpu,
  FileCheck2,
  FileText,
  Filter,
  MapPin,
  RotateCw,
  Search,
  Sparkles,
} from 'lucide-react';
import { useAuth } from '../../hooks/useAuth';
import { claimApi } from '../../api/claimApi';

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

function formatCurrency(amount) {
  if (amount === null || amount === undefined || amount === '') return '—';
  const num = Number(amount);
  if (isNaN(num)) return String(amount);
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

// ---------------------------------------------------------------------------
// Main Component
// ---------------------------------------------------------------------------

export function AdjusterDashboard() {
  const { user } = useAuth();

  const [claims, setClaims] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  // Search & filter state
  const [searchQuery, setSearchQuery] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');

  /**
   * Loads claims assigned to this adjuster from GET /api/claims/assigned.
   */
  const loadAssignedClaims = useCallback(async () => {
    setLoading(true);
    setError('');

    try {
      const data = await claimApi.getAssignedClaims();
      setClaims(Array.isArray(data) ? data : []);
    } catch (err) {
      console.error('Failed to load assigned claims:', err);
      setError(
        err.userMessage ||
          err.response?.data?.message ||
          'Unable to load your assigned claims queue.'
      );
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    let isMounted = true;

    async function fetchInitial() {
      try {
        const data = await claimApi.getAssignedClaims();
        if (isMounted) {
          setClaims(Array.isArray(data) ? data : []);
          setLoading(false);
        }
      } catch (err) {
        if (isMounted) {
          setError(
            err.userMessage ||
              err.response?.data?.message ||
              'Unable to load your assigned claims queue.'
          );
          setLoading(false);
        }
      }
    }

    fetchInitial();

    return () => {
      isMounted = false;
    };
  }, []);

  // Filtered claims calculation
  const filteredClaims = claims.filter((c) => {
    const matchesSearch =
      (c.claimNumber || '').toLowerCase().includes(searchQuery.toLowerCase()) ||
      (c.incidentLocation || '').toLowerCase().includes(searchQuery.toLowerCase());

    const matchesStatus =
      statusFilter === 'ALL' || (c.status || '').toUpperCase() === statusFilter;

    return matchesSearch && matchesStatus;
  });

  // Overview metrics
  const totalAssigned = claims.length;
  const inReviewCount = claims.filter((c) =>
    ['FNOL_RECEIVED', 'UNDER_REVIEW', 'INVESTIGATION'].includes((c.status || '').toUpperCase())
  ).length;
  const approvedOrSettled = claims.filter((c) =>
    ['APPROVED', 'SETTLEMENT_PENDING', 'SETTLED'].includes((c.status || '').toUpperCase())
  ).length;

  return (
    <div className="space-y-8 pb-12">
      {/* ======================================================== */}
      {/* 1. WELCOME HEADER                                        */}
      {/* ======================================================== */}
      <div className="rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm sm:p-8">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="space-y-1">
            <div className="flex items-center gap-2">
              <span className="rounded-md bg-amber-50 px-2 py-0.5 text-xs font-semibold uppercase tracking-wider text-amber-700 border border-amber-200/60">
                Adjuster Workspace
              </span>
              <span className="text-xs text-slate-400">Claims Assessment Portal</span>
            </div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
              Assigned Claims Queue
            </h1>
            <p className="text-sm text-slate-500">
              Welcome back, <strong>{user?.email}</strong>. Review policyholder incident reports, run Roboflow AI damage assessments, and record claim decisions.
            </p>
          </div>

          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={loadAssignedClaims}
              disabled={loading}
              className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 shadow-sm transition hover:bg-slate-50 hover:text-slate-900 disabled:opacity-50"
              title="Refresh queue"
            >
              <RotateCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin text-amber-600' : ''}`} />
              <span>Refresh Queue</span>
            </button>
          </div>
        </div>
      </div>

      {/* ======================================================== */}
      {/* 2. OVERVIEW METRICS                                      */}
      {/* ======================================================== */}
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <div className="flex items-center gap-4 rounded-2xl border border-slate-200/80 bg-white p-5 shadow-sm">
          <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-amber-50 text-amber-600 border border-amber-100">
            <CheckCircle className="h-5 w-5" />
          </div>
          <div>
            <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-500">
              Total Assigned
            </p>
            <div className="flex items-baseline gap-1.5">
              <span className="text-2xl font-bold text-slate-900">
                {loading ? '—' : totalAssigned}
              </span>
              <span className="text-xs text-slate-500">claims</span>
            </div>
          </div>
        </div>

        <div className="flex items-center gap-4 rounded-2xl border border-slate-200/80 bg-white p-5 shadow-sm">
          <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-blue-50 text-blue-600 border border-blue-100">
            <Clock className="h-5 w-5" />
          </div>
          <div>
            <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-500">
              Under Review / Active
            </p>
            <div className="flex items-baseline gap-1.5">
              <span className="text-2xl font-bold text-slate-900">
                {loading ? '—' : inReviewCount}
              </span>
              <span className="text-xs text-slate-500">active</span>
            </div>
          </div>
        </div>

        <div className="flex items-center gap-4 rounded-2xl border border-slate-200/80 bg-white p-5 shadow-sm">
          <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-purple-50 text-purple-600 border border-purple-100">
            <FileCheck2 className="h-5 w-5" />
          </div>
          <div>
            <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-500">
              Approved / Settled
            </p>
            <div className="flex items-baseline gap-1.5">
              <span className="text-2xl font-bold text-slate-900">
                {loading ? '—' : approvedOrSettled}
              </span>
              <span className="text-xs text-slate-500">completed</span>
            </div>
          </div>
        </div>

        <div className="flex items-center gap-4 rounded-2xl border border-slate-200/80 bg-white p-5 shadow-sm">
          <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-emerald-50 text-emerald-600 border border-emerald-100">
            <Cpu className="h-5 w-5" />
          </div>
          <div>
            <p className="text-[11px] font-semibold uppercase tracking-wider text-slate-500">
              AI Damage Vision
            </p>
            <div className="flex items-baseline gap-1.5">
              <span className="text-base font-bold text-slate-900">
                Roboflow
              </span>
              <span className="text-xs text-emerald-600 font-semibold">Ready</span>
            </div>
          </div>
        </div>
      </div>

      {/* ======================================================== */}
      {/* 3. SEARCH & STATUS FILTER STRIP                          */}
      {/* ======================================================== */}
      <div className="flex flex-col sm:flex-row items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
        <div className="relative w-full sm:w-80">
          <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
          <input
            type="text"
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            placeholder="Search claim # or location…"
            className="w-full rounded-xl border border-slate-300 bg-white py-2 pl-9 pr-3 text-xs text-slate-900 placeholder:text-slate-400 focus:border-amber-600 focus:outline-none focus:ring-4 focus:ring-amber-100"
          />
        </div>

        <div className="flex items-center gap-2 w-full sm:w-auto">
          <Filter className="h-4 w-4 text-slate-400 shrink-0" />
          <select
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value)}
            className="rounded-xl border border-slate-300 bg-white py-2 px-3 text-xs text-slate-800 font-medium focus:border-amber-600 focus:outline-none"
          >
            <option value="ALL">All Statuses</option>
            <option value="FNOL_RECEIVED">FNOL Received</option>
            <option value="UNDER_REVIEW">Under Review</option>
            <option value="INVESTIGATION">Investigation</option>
            <option value="APPROVED">Approved</option>
            <option value="REJECTED">Rejected</option>
            <option value="SETTLED">Settled</option>
            <option value="CLOSED">Closed</option>
          </select>
        </div>
      </div>

      {/* ======================================================== */}
      {/* 4. ASSIGNED CLAIMS LIST                                  */}
      {/* ======================================================== */}
      <section className="space-y-4">
        <div className="flex items-center justify-between">
          <h2 className="text-base font-bold text-slate-900">
            Claims Awaiting Review ({filteredClaims.length})
          </h2>
          <span className="text-xs text-slate-400">Select a claim to inspect evidence &amp; run AI assessment</span>
        </div>

        {/* Error Alert */}
        {error && (
          <div className="flex items-center gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-800">
            <AlertCircle className="h-5 w-5 text-red-600 shrink-0" />
            <div className="flex-1">
              <p className="font-semibold">Unable to load assigned claims queue</p>
              <p className="mt-0.5">{error}</p>
            </div>
            <button
              type="button"
              onClick={loadAssignedClaims}
              className="rounded-lg bg-white px-3 py-1.5 text-xs font-semibold text-red-700 border border-red-300 shadow-sm hover:bg-red-50"
            >
              Retry
            </button>
          </div>
        )}

        {/* Loading Skeleton */}
        {loading && (
          <div className="space-y-3">
            {[1, 2, 3].map((i) => (
              <div
                key={i}
                className="animate-pulse rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-3"
              >
                <div className="flex justify-between items-center">
                  <div className="h-5 w-44 bg-slate-200 rounded" />
                  <div className="h-5 w-24 bg-slate-200 rounded-full" />
                </div>
                <div className="h-3 w-64 bg-slate-100 rounded" />
              </div>
            ))}
          </div>
        )}

        {/* Empty State */}
        {!loading && !error && filteredClaims.length === 0 && (
          <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center shadow-sm space-y-2">
            <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-amber-50 text-amber-600">
              <FileText className="h-6 w-6" />
            </div>
            <h3 className="text-sm font-bold text-slate-900">No Assigned Claims Found</h3>
            <p className="text-xs text-slate-500 max-w-sm mx-auto">
              {claims.length === 0
                ? 'There are currently no claims assigned to your adjuster account. Contact an administrator to allocate unassigned claims.'
                : 'No claims match your search query and status filters.'}
            </p>
          </div>
        )}

        {/* Populated Claims List */}
        {!loading && !error && filteredClaims.length > 0 && (
          <div className="space-y-3">
            {filteredClaims.map((claim) => {
              const statusBadge = getClaimStatusBadge(claim.status);

              return (
                <div
                  key={claim.claimNumber}
                  className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 rounded-2xl border border-slate-200/80 bg-white p-5 shadow-sm hover:border-amber-200 hover:shadow-md transition"
                >
                  <div className="space-y-1.5 flex-1">
                    <div className="flex flex-wrap items-center gap-2.5">
                      <span className="font-mono text-sm font-bold text-slate-900">
                        {claim.claimNumber}
                      </span>
                      <span
                        className={`rounded-full border px-2.5 py-0.5 text-[10px] font-semibold uppercase tracking-wider ${statusBadge}`}
                      >
                        {(claim.status || '—').replace(/_/g, ' ')}
                      </span>
                      <span className="text-[11px] text-slate-400 font-mono">
                        Policy #{claim.policyId}
                      </span>
                    </div>

                    <div className="flex flex-wrap items-center gap-4 text-xs text-slate-500">
                      <span className="flex items-center gap-1">
                        <Calendar className="h-3.5 w-3.5 text-slate-400" />
                        {formatDate(claim.incidentDate)}
                      </span>
                      {claim.incidentLocation && (
                        <span className="flex items-center gap-1 truncate max-w-xs">
                          <MapPin className="h-3.5 w-3.5 text-slate-400 shrink-0" />
                          <span className="truncate">{claim.incidentLocation}</span>
                        </span>
                      )}
                      <span>
                        Reported Loss:{' '}
                        <strong className="text-slate-800">
                          {formatCurrency(claim.reportedLoss)}
                        </strong>
                      </span>
                    </div>

                    {claim.incidentDescription && (
                      <p className="text-xs text-slate-500 line-clamp-1 italic">
                        &ldquo;{claim.incidentDescription}&rdquo;
                      </p>
                    )}
                  </div>

                  <div className="flex items-center gap-3 border-t sm:border-t-0 pt-3 sm:pt-0">
                    <Link
                      to={`/adjuster/claims/${encodeURIComponent(claim.claimNumber)}`}
                      className="inline-flex items-center gap-2 rounded-xl bg-amber-50 hover:bg-amber-600 text-amber-800 hover:text-white border border-amber-200 px-4 py-2 text-xs font-semibold shadow-2xs transition group"
                    >
                      <Sparkles className="h-3.5 w-3.5 text-amber-600 group-hover:text-white" />
                      <span>Inspect &amp; Assess Damage</span>
                      <ArrowRight className="h-3.5 w-3.5 group-hover:translate-x-0.5 transition" />
                    </Link>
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

export default AdjusterDashboard;

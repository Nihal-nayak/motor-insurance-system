import { useState, useEffect, useCallback, useMemo } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertCircle,
  CheckCircle2,
  ChevronRight,
  ExternalLink,
  Inbox,
  Loader2,
  RotateCw,
  Search,
  UserCheck,
  X,
  Layers,
  FileText,
  TrendingUp,
} from 'lucide-react';
import { useAuth } from '../../hooks/useAuth';
import { claimApi } from '../../api/claimApi';
import { AdjusterSelect } from '../../components/AdjusterSelect';

// ---------------------------------------------------------------------------
// Helpers — declared at module scope for strict ESLint compliance
// ---------------------------------------------------------------------------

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

function formatCurrency(amount) {
  if (amount === null || amount === undefined || amount === '') return '₹0';
  const num = Number(amount);
  if (Number.isNaN(num)) return `₹${amount}`;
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

export function UserManagementPage() {
  const { user } = useAuth();

  // --- Claims Queue State ---
  const [unassignedClaims, setUnassignedClaims] = useState([]);
  const [claimsLoading, setClaimsLoading] = useState(true);
  const [claimsError, setClaimsError] = useState('');

  // --- Search & Filter State ---
  const [searchQuery, setSearchQuery] = useState('');

  // --- Assign Adjuster Modal State ---
  const [selectedClaim, setSelectedClaim] = useState(null);
  const [selectedAdjusterId, setSelectedAdjusterId] = useState(null);
  const [selectedAdjusterName, setSelectedAdjusterName] = useState('');
  const [assignError, setAssignError] = useState('');
  const [assignSuccess, setAssignSuccess] = useState('');
  const [assignLoading, setAssignLoading] = useState(false);
  const [showAssignModal, setShowAssignModal] = useState(false);

  /**
   * Loads unassigned claims from GET /api/claims/unassigned.
   */
  const loadUnassignedClaims = useCallback(async () => {
    setClaimsLoading(true);
    setClaimsError('');
    try {
      const data = await claimApi.getUnassignedClaims();
      setUnassignedClaims(Array.isArray(data) ? data : []);
    } catch (err) {
      console.warn('Failed to fetch unassigned claims:', err);
      setClaimsError(
        err.userMessage ||
          err.response?.data?.message ||
          'Failed to load unassigned claims queue.'
      );
    } finally {
      setClaimsLoading(false);
    }
  }, []);

  /**
   * Initial data load on mount.
   */
  useEffect(() => {
    let isMounted = true;

    async function fetchInitial() {
      try {
        const data = await claimApi.getUnassignedClaims();
        if (isMounted) {
          setUnassignedClaims(Array.isArray(data) ? data : []);
        }
      } catch (err) {
        if (isMounted) {
          setClaimsError(
            err.userMessage ||
              err.response?.data?.message ||
              'Failed to load unassigned claims queue.'
          );
        }
      } finally {
        if (isMounted) {
          setClaimsLoading(false);
        }
      }
    }

    fetchInitial();

    return () => {
      isMounted = false;
    };
  }, []);

  // Filter unassigned claims by search query
  const filteredClaims = useMemo(() => {
    if (!searchQuery.trim()) return unassignedClaims;
    const q = searchQuery.toLowerCase().trim();
    return unassignedClaims.filter(
      (c) =>
        (c.claimNumber && c.claimNumber.toLowerCase().includes(q)) ||
        (c.incidentLocation && c.incidentLocation.toLowerCase().includes(q)) ||
        (c.description && c.description.toLowerCase().includes(q))
    );
  }, [unassignedClaims, searchQuery]);

  // Aggregate exposure calculation
  const totalQueueExposure = useMemo(() => {
    return unassignedClaims.reduce((sum, c) => {
      const val = Number(c.reportedLoss);
      return Number.isNaN(val) ? sum : sum + val;
    }, 0);
  }, [unassignedClaims]);

  // --- Adjuster Assignment Handlers ---
  const handleOpenAssignModal = (claim) => {
    setSelectedClaim(claim);
    setSelectedAdjusterId(null);
    setSelectedAdjusterName('');
    setAssignError('');
    setShowAssignModal(true);
  };

  const handleCloseAssignModal = () => {
    if (assignLoading) return;
    setShowAssignModal(false);
    setSelectedClaim(null);
    setSelectedAdjusterId(null);
    setSelectedAdjusterName('');
    setAssignError('');
  };

  const handleConfirmAssign = async () => {
    if (!selectedAdjusterId) {
      setAssignError('Please select an adjuster from the list.');
      return;
    }

    setAssignLoading(true);
    setAssignError('');
    try {
      const result = await claimApi.assignAdjuster(selectedClaim.claimNumber, selectedAdjusterId);
      setAssignSuccess(
        `Claim ${result.claimNumber} has been successfully assigned to ${selectedAdjusterName || 'selected adjuster'}.`
      );
      setShowAssignModal(false);
      setSelectedClaim(null);
      setSelectedAdjusterId(null);
      setSelectedAdjusterName('');
      // Refresh the unassigned queue
      await loadUnassignedClaims();
    } catch (err) {
      const msg =
        err.response?.data?.message ||
        err.userMessage ||
        'Failed to assign adjuster. Please verify the adjuster exists, is active, and has the ADJUSTER role.';
      setAssignError(msg);
    } finally {
      setAssignLoading(false);
    }
  };

  return (
    <div className="space-y-6 pb-12">
      {/* ================================================================ */}
      {/* 1. HEADER & BREADCRUMBS                                           */}
      {/* ================================================================ */}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between border-b border-slate-200 pb-5">
        <div className="space-y-1">
          <nav aria-label="Breadcrumb" className="flex items-center gap-1.5 text-xs text-slate-500 mb-1">
            <Link to="/admin" className="hover:text-slate-800 transition">
              Admin Console
            </Link>
            <ChevronRight className="h-3 w-3 text-slate-400" />
            <span className="font-semibold text-slate-800">Adjuster Assignment</span>
          </nav>
          <div className="flex items-center gap-3">
            <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
              Adjuster Assignment & Allocation
            </h1>
            <span className="rounded-full bg-blue-100 text-blue-800 border border-blue-200 px-3 py-0.5 text-xs font-bold uppercase tracking-wider">
              Admin Exclusive
            </span>
          </div>
          <p className="text-xs text-slate-500 max-w-2xl">
            Triage new unassigned claims and assign them to active insurance adjusters. Assignments are validated in real time against active staff accounts.
          </p>
        </div>

        <div className="flex items-center gap-2 self-start sm:self-auto">
          <Link
            to="/admin"
            className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 shadow-sm transition hover:bg-slate-50"
          >
            <span>Overview Dashboard</span>
          </Link>
          <button
            type="button"
            onClick={loadUnassignedClaims}
            disabled={claimsLoading}
            className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 shadow-sm transition hover:bg-slate-50 disabled:opacity-50"
          >
            <RotateCw className={`h-3.5 w-3.5 ${claimsLoading ? 'animate-spin text-blue-600' : 'text-slate-500'}`} />
            <span>Refresh Queue</span>
          </button>
        </div>
      </div>

      {/* ================================================================ */}
      {/* 2. SUCCESS FEEDBACK BANNER                                        */}
      {/* ================================================================ */}
      {assignSuccess && (
        <div
          role="status"
          className="flex items-center justify-between rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-xs text-emerald-900 shadow-sm"
        >
          <div className="flex items-center gap-3">
            <CheckCircle2 className="h-4 w-4 text-emerald-600 shrink-0" />
            <span className="font-medium">{assignSuccess}</span>
          </div>
          <button
            type="button"
            onClick={() => setAssignSuccess('')}
            className="rounded-lg p-1 text-emerald-600 hover:text-emerald-800 transition"
            aria-label="Dismiss message"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {/* ================================================================ */}
      {/* 3. KPI SUMMARY CARDS                                              */}
      {/* ================================================================ */}
      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
        {/* Card 1: Unassigned Count */}
        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:shadow-md">
          <div className="flex items-center justify-between">
            <span className="text-xs font-bold uppercase tracking-wider text-slate-500">
              Unassigned Queue
            </span>
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-amber-50 text-amber-600">
              <Inbox className="h-4 w-4" />
            </div>
          </div>
          <div className="mt-3 flex items-baseline gap-2">
            <span className="text-2xl font-extrabold text-slate-900">
              {claimsLoading ? '—' : unassignedClaims.length}
            </span>
            <span className="text-xs font-medium text-slate-500">claims</span>
          </div>
          <p className="mt-1 text-[11px] text-slate-500">
            Awaiting adjuster triage and assignment
          </p>
        </div>

        {/* Card 2: Monitored Queue Exposure */}
        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:shadow-md">
          <div className="flex items-center justify-between">
            <span className="text-xs font-bold uppercase tracking-wider text-slate-500">
              Queue Exposure
            </span>
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-blue-50 text-blue-600">
              <Layers className="h-4 w-4" />
            </div>
          </div>
          <div className="mt-3 flex items-baseline gap-2">
            <span className="text-2xl font-extrabold text-slate-900">
              {claimsLoading ? '—' : formatCurrency(totalQueueExposure)}
            </span>
          </div>
          <p className="mt-1 text-[11px] text-slate-500">
            Total reported loss in unassigned claims
          </p>
        </div>

        {/* Card 3: Average Queue Loss */}
        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:shadow-md">
          <div className="flex items-center justify-between">
            <span className="text-xs font-bold uppercase tracking-wider text-slate-500">
              Avg. Loss per Claim
            </span>
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-emerald-50 text-emerald-600">
              <TrendingUp className="h-4 w-4" />
            </div>
          </div>
          <div className="mt-3 flex items-baseline gap-2">
            <span className="text-2xl font-extrabold text-slate-900">
              {claimsLoading
                ? '—'
                : unassignedClaims.length > 0
                ? formatCurrency(totalQueueExposure / unassignedClaims.length)
                : '₹0'}
            </span>
          </div>
          <p className="mt-1 text-[11px] text-slate-500">
            Average reported claim value in queue
          </p>
        </div>

        {/* Card 4: Session Identity */}
        <div className="rounded-2xl border border-slate-200 bg-white p-5 shadow-sm transition hover:shadow-md">
          <div className="flex items-center justify-between">
            <span className="text-xs font-bold uppercase tracking-wider text-slate-500">
              Admin Session
            </span>
            <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-purple-50 text-purple-600">
              <UserCheck className="h-4 w-4" />
            </div>
          </div>
          <div className="mt-3 truncate">
            <span className="text-sm font-bold text-slate-900 truncate block">
              {user?.email || 'Administrator'}
            </span>
          </div>
          <p className="mt-1 text-[11px] text-slate-500">
            Administrator &bull; Authorized Claims Dispatch
          </p>
        </div>
      </div>

      {/* ================================================================ */}
      {/* 4. UNASSIGNED CLAIMS QUEUE & ALLOCATION WORKSPACE                 */}
      {/* ================================================================ */}
      <div className="rounded-2xl border border-slate-200 bg-white shadow-sm overflow-hidden">
        {/* Table Header / Action Bar */}
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 border-b border-slate-100 bg-slate-50/70 px-6 py-4">
          <div className="space-y-0.5">
            <div className="flex items-center gap-2">
              <h2 className="text-sm font-bold text-slate-900">
                Pending Claim Assignments
              </h2>
              <span className="rounded-full bg-slate-200 px-2 py-0.5 text-[10px] font-bold text-slate-700">
                {filteredClaims.length}
              </span>
            </div>
            <p className="text-xs text-slate-500">
              Claims submitted by policyholders awaiting adjuster designation.
            </p>
          </div>

          {/* Search Box */}
          <div className="relative w-full sm:w-64">
            <Search className="absolute left-3 top-1/2 -translate-y-1/2 h-3.5 w-3.5 text-slate-400" />
            <input
              type="text"
              placeholder="Search claim # or location..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              className="w-full rounded-xl border border-slate-300 bg-white pl-9 pr-3 py-1.5 text-xs text-slate-800 placeholder-slate-400 shadow-sm focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100"
            />
          </div>
        </div>

        {/* Table Content */}
        {claimsLoading ? (
          <div className="p-12 text-center text-xs text-slate-500">
            <RotateCw className="mx-auto h-6 w-6 animate-spin text-blue-600 mb-2" />
            <p>Loading unassigned claims queue...</p>
          </div>
        ) : claimsError ? (
          <div className="p-8 text-center text-xs text-red-600 space-y-3">
            <AlertCircle className="mx-auto h-7 w-7 text-red-500" />
            <p className="font-semibold text-slate-800">{claimsError}</p>
            <button
              type="button"
              onClick={loadUnassignedClaims}
              className="rounded-xl bg-blue-600 hover:bg-blue-700 px-4 py-2 text-white font-semibold text-xs shadow-sm transition"
            >
              Retry
            </button>
          </div>
        ) : filteredClaims.length === 0 ? (
          <div className="p-12 text-center text-xs text-slate-500 space-y-2">
            <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-2xl bg-emerald-50 text-emerald-600">
              <CheckCircle2 className="h-6 w-6" />
            </div>
            <p className="text-sm font-bold text-slate-800">
              {searchQuery ? 'No matching unassigned claims found' : 'All claims are assigned'}
            </p>
            <p className="text-xs text-slate-500 max-w-sm mx-auto">
              {searchQuery
                ? 'Try adjusting your search query or clear the filter.'
                : 'There are currently no new claims waiting for adjuster assignment. Great job!'}
            </p>
          </div>
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse">
              <thead>
                <tr className="border-b border-slate-200 bg-slate-50/80 text-[11px] font-bold text-slate-500 uppercase tracking-wider">
                  <th className="px-6 py-3.5">Claim Number</th>
                  <th className="px-6 py-3.5">Incident Date</th>
                  <th className="px-6 py-3.5">Location</th>
                  <th className="px-6 py-3.5">Reported Loss</th>
                  <th className="px-6 py-3.5">Status</th>
                  <th className="px-6 py-3.5 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-xs">
                {filteredClaims.map((c) => (
                  <tr key={c.claimNumber} className="hover:bg-slate-50/60 transition">
                    {/* Claim # with link */}
                    <td className="px-6 py-4 font-mono font-semibold text-slate-900">
                      <Link
                        to={`/adjuster/claims/${c.claimNumber}`}
                        className="inline-flex items-center gap-1.5 text-blue-600 hover:text-blue-800 transition"
                        title="View claim details"
                      >
                        <span>{c.claimNumber}</span>
                        <ExternalLink className="h-3 w-3 opacity-60" />
                      </Link>
                    </td>

                    {/* Incident Date */}
                    <td className="px-6 py-4 text-slate-600">
                      {formatDate(c.incidentDate)}
                    </td>

                    {/* Location */}
                    <td className="px-6 py-4 text-slate-600">
                      {c.incidentLocation || '—'}
                    </td>

                    {/* Reported Loss */}
                    <td className="px-6 py-4 font-semibold text-slate-900">
                      {formatCurrency(c.reportedLoss)}
                    </td>

                    {/* Status Badge */}
                    <td className="px-6 py-4">
                      <span
                        className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-[10px] font-bold uppercase tracking-wider ${getClaimStatusBadge(
                          c.status
                        )}`}
                      >
                        {c.status}
                      </span>
                    </td>

                    {/* Actions */}
                    <td className="px-6 py-4 text-right">
                      <button
                        type="button"
                        onClick={() => handleOpenAssignModal(c)}
                        className="inline-flex items-center gap-1.5 rounded-xl bg-blue-600 hover:bg-blue-700 px-3.5 py-1.5 text-xs font-semibold text-white shadow-sm transition active:scale-95"
                      >
                        <UserCheck className="h-3.5 w-3.5" />
                        <span>Assign Adjuster</span>
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {/* ================================================================ */}
      {/* 5. ADJUSTER ASSIGNMENT GUIDELINES & ARCHITECTURE                   */}
      {/* ================================================================ */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-4">
        <div className="flex items-center gap-2 border-b border-slate-100 pb-3">
          <FileText className="h-4 w-4 text-slate-500" />
          <h3 className="text-sm font-bold text-slate-900">Adjuster Assignment Guidelines &amp; Operations</h3>
        </div>
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4 text-xs text-slate-600">
          <div className="rounded-xl bg-slate-50 p-4 border border-slate-200 space-y-1.5">
            <span className="font-bold text-slate-800">Adjuster Eligibility Criteria</span>
            <p className="text-[11px] leading-relaxed">
              Adjusters must hold an active credentials account in MotorSure. Claims can only be allocated to certified adjusters to ensure adherence to underwriting standards and claim handling procedures.
            </p>
          </div>
          <div className="rounded-xl bg-slate-50 p-4 border border-slate-200 space-y-1.5">
            <span className="font-bold text-slate-800">Operational Workflow</span>
            <p className="text-[11px] leading-relaxed">
              Once assigned, the designated adjuster takes ownership of the claim dossier to perform evidence reviews, coordinate damage assessments, establish settlements, and disburse approved payouts.
            </p>
          </div>
        </div>
      </div>

      {/* ================================================================ */}
      {/* MODAL: ASSIGN ADJUSTER                                            */}
      {/* ================================================================ */}
      {showAssignModal && selectedClaim && (
        <div
          role="dialog"
          aria-modal="true"
          className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/50 backdrop-blur-sm p-4"
        >
          <div className="w-full max-w-md rounded-2xl bg-white p-6 shadow-xl border border-slate-200 space-y-4">
            <div className="flex items-start justify-between">
              <div className="flex items-center gap-3">
                <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-blue-50 text-blue-600">
                  <UserCheck className="h-5 w-5" />
                </div>
                <div>
                  <h3 className="text-base font-bold text-slate-900">Assign Adjuster</h3>
                  <p className="text-xs text-slate-500 font-mono">Claim: {selectedClaim.claimNumber}</p>
                </div>
              </div>
              <button
                type="button"
                onClick={handleCloseAssignModal}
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
              id="userMgmtAdjusterSelect"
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
                onClick={handleCloseAssignModal}
                disabled={assignLoading}
                className="rounded-xl border border-slate-200 px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={handleConfirmAssign}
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

export default UserManagementPage;

import { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertCircle,
  AlertTriangle,
  ArrowRight,
  Calendar,
  CheckCircle2,
  FileSearch,
  FileText,
  Loader2,
  MapPin,
  PlusCircle,
  RotateCw,
  Search,
  Trash2,
} from 'lucide-react';
import { claimApi } from '../../api/claimApi';
import { STORAGE_KEYS } from '../../utils/constants';

// ---------------------------------------------------------------------------
// Helpers
// ---------------------------------------------------------------------------

/**
 * Formats a number as Indian Rupee currency.
 */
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

/**
 * Formats an ISO datetime string into a readable date string.
 */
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

/**
 * Returns CSS badge classes and human label for claim status.
 */
function getClaimStatusBadge(status) {
  switch ((status || '').toUpperCase()) {
    case 'FNOL_RECEIVED':
      return {
        classes: 'bg-blue-50 text-blue-700 border-blue-200',
        label: 'FNOL Received',
      };
    case 'UNDER_REVIEW':
      return {
        classes: 'bg-amber-50 text-amber-700 border-amber-200',
        label: 'Under Review',
      };
    case 'INVESTIGATION':
      return {
        classes: 'bg-indigo-50 text-indigo-700 border-indigo-200',
        label: 'Investigation',
      };
    case 'APPROVED':
      return {
        classes: 'bg-emerald-50 text-emerald-700 border-emerald-200',
        label: 'Approved',
      };
    case 'REJECTED':
      return {
        classes: 'bg-red-50 text-red-700 border-red-200',
        label: 'Rejected',
      };
    case 'SETTLEMENT_PENDING':
      return {
        classes: 'bg-purple-50 text-purple-700 border-purple-200',
        label: 'Settlement Pending',
      };
    case 'SETTLED':
      return {
        classes: 'bg-teal-50 text-teal-700 border-teal-200',
        label: 'Settled',
      };
    case 'CLOSED':
      return {
        classes: 'bg-slate-100 text-slate-700 border-slate-300',
        label: 'Closed',
      };
    default:
      return {
        classes: 'bg-slate-100 text-slate-700 border-slate-200',
        label: status || 'Unknown',
      };
  }
}

/**
 * Reads array of claim numbers from localStorage.
 */
function readStoredClaimNumbers() {
  try {
    const raw = localStorage.getItem(STORAGE_KEYS.SUBMITTED_CLAIM_NUMBERS);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

/**
 * Saves a claim number to localStorage, avoiding duplicates.
 */
function saveClaimNumberToStorage(claimNumber) {
  if (!claimNumber) return;
  const current = readStoredClaimNumbers();
  if (current.includes(claimNumber)) return;
  const updated = [claimNumber, ...current];
  localStorage.setItem(
    STORAGE_KEYS.SUBMITTED_CLAIM_NUMBERS,
    JSON.stringify(updated)
  );
}

/**
 * Removes a claim number from localStorage.
 */
function removeClaimNumberFromStorage(claimNumber) {
  const current = readStoredClaimNumbers();
  const updated = current.filter((num) => num !== claimNumber);
  localStorage.setItem(
    STORAGE_KEYS.SUBMITTED_CLAIM_NUMBERS,
    JSON.stringify(updated)
  );
}

// ---------------------------------------------------------------------------
// Component
// ---------------------------------------------------------------------------

/**
 * MyClaimsPage — MotorSure Stage 5B
 *
 * Implements policyholder claim tracking:
 * 1. Reads tracked claim numbers from localStorage (since no backend /my endpoint exists).
 * 2. Fetches each claim via GET /api/claims/{claimNumber}.
 * 3. Provides a manual lookup bar with validation and automatic persistence.
 * 4. Links to ClaimDetailPage (/policyholder/claims/:claimNumber).
 */
export function MyClaimsPage() {
  // Claims list state
  const [claims, setClaims] = useState([]);
  const [loading, setLoading] = useState(true);
  const [refreshError, setRefreshError] = useState('');

  // Lookup form state
  const [lookupQuery, setLookupQuery] = useState('');
  const [searching, setSearching] = useState(false);
  const [searchError, setSearchError] = useState('');
  const [searchSuccess, setSearchSuccess] = useState('');

  /**
   * Fetches claim objects for all numbers currently saved in localStorage.
   */
  const loadClaims = useCallback(async () => {
    setLoading(true);
    setRefreshError('');

    const claimNumbers = readStoredClaimNumbers();
    if (claimNumbers.length === 0) {
      setClaims([]);
      setLoading(false);
      return;
    }

    // Fetch each claim individually using Promise.allSettled
    const results = await Promise.allSettled(
      claimNumbers.map((num) => claimApi.getClaimByNumber(num))
    );

    const fetchedClaims = [];
    results.forEach((res) => {
      if (res.status === 'fulfilled' && res.value) {
        fetchedClaims.push(res.value);
      }
    });

    setClaims(fetchedClaims);
    setLoading(false);
  }, []);

  useEffect(() => {
    let isMounted = true;

    async function fetchInitialClaims() {
      const claimNumbers = readStoredClaimNumbers();
      if (claimNumbers.length === 0) {
        if (isMounted) {
          setClaims([]);
          setLoading(false);
        }
        return;
      }

      const results = await Promise.allSettled(
        claimNumbers.map((num) => claimApi.getClaimByNumber(num))
      );

      if (!isMounted) return;

      const fetchedClaims = [];
      results.forEach((res) => {
        if (res.status === 'fulfilled' && res.value) {
          fetchedClaims.push(res.value);
        }
      });

      setClaims(fetchedClaims);
      setLoading(false);
    }

    fetchInitialClaims();

    return () => {
      isMounted = false;
    };
  }, []);

  /**
   * Manual Claim Lookup Handler
   * Validates claim exists, verifies caller authorization via backend,
   * adds to state and saves to localStorage.
   */
  const handleManualLookup = async (e) => {
    e.preventDefault();
    const cleanNumber = lookupQuery.trim().toUpperCase();

    if (!cleanNumber) {
      setSearchError('Please enter a claim number (e.g. CLM-20261120-XXXXXXXX).');
      setSearchSuccess('');
      return;
    }

    setSearching(true);
    setSearchError('');
    setSearchSuccess('');

    try {
      // Call GET /api/claims/{claimNumber}
      const claimData = await claimApi.getClaimByNumber(cleanNumber);

      if (!claimData || !claimData.claimNumber) {
        throw new Error('Claim response missing valid claim number.');
      }

      // Save to localStorage avoiding duplicates
      saveClaimNumberToStorage(claimData.claimNumber);

      // Prepend to current in-memory claims list if not already present
      setClaims((prev) => {
        const exists = prev.some((c) => c.claimNumber === claimData.claimNumber);
        if (exists) {
          return prev.map((c) =>
            c.claimNumber === claimData.claimNumber ? claimData : c
          );
        }
        return [claimData, ...prev];
      });

      setSearchSuccess(`Claim ${claimData.claimNumber} verified and added to your tracking list.`);
      setLookupQuery('');
    } catch (err) {
      console.error('Claim lookup failed:', err);
      const msg =
        err.userMessage ||
        err.response?.data?.message ||
        'Claim not found or you do not have permission to view it.';
      setSearchError(msg);
    } finally {
      setSearching(false);
    }
  };

  /**
   * Untrack a claim from local storage and in-memory list
   */
  const handleRemoveClaim = (claimNumber) => {
    removeClaimNumberFromStorage(claimNumber);
    setClaims((prev) => prev.filter((c) => c.claimNumber !== claimNumber));
  };

  return (
    <div className="space-y-8 pb-12">
      {/* ======================================================== */}
      {/* 1. PAGE HEADER                                           */}
      {/* ======================================================== */}
      <div className="rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm sm:p-8">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="space-y-1">
            <div className="flex items-center gap-2">
              <span className="rounded-md bg-blue-50 px-2 py-0.5 text-xs font-semibold uppercase tracking-wider text-blue-700 border border-blue-200/60">
                Claims Center
              </span>
              <span className="text-xs text-slate-400">Policyholder Portal</span>
            </div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
              My Claims &amp; Tracking
            </h1>
            <p className="text-sm text-slate-500">
              Track the live lifecycle, adjuster reviews, and settlement progress of your submitted claims.
            </p>
          </div>

          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={loadClaims}
              disabled={loading}
              className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 shadow-sm transition hover:bg-slate-50 hover:text-slate-900 disabled:opacity-50"
              title="Refresh tracking status"
            >
              <RotateCw className={`h-3.5 w-3.5 ${loading ? 'animate-spin text-blue-600' : ''}`} />
              <span>Refresh</span>
            </button>

            <Link
              to="/policyholder/claims/report"
              className="inline-flex items-center gap-2 rounded-xl bg-blue-600 px-4 py-2 text-xs font-semibold text-white shadow hover:bg-blue-700 transition"
            >
              <PlusCircle className="h-4 w-4" />
              <span>Report New Claim</span>
            </Link>
          </div>
        </div>
      </div>

      {/* ======================================================== */}
      {/* 2. MANUAL CLAIM LOOKUP BAR                               */}
      {/* ======================================================== */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="max-w-2xl">
          <h2 className="text-sm font-bold text-slate-900">Track an Existing Claim</h2>
          <p className="mt-0.5 text-xs text-slate-500">
            Have a claim reference number? Enter it below to look up real-time status and add it to your tracking list.
          </p>

          <form onSubmit={handleManualLookup} className="mt-4 flex flex-col gap-3 sm:flex-row">
            <div className="relative flex-1">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
              <input
                type="text"
                value={lookupQuery}
                onChange={(e) => {
                  setLookupQuery(e.target.value);
                  setSearchError('');
                  setSearchSuccess('');
                }}
                placeholder="e.g. CLM-20261120-XXXXXXXX"
                className="w-full rounded-xl border border-slate-300 bg-white py-2.5 pl-9 pr-3 text-sm font-mono text-slate-900 placeholder:font-sans placeholder:text-slate-400 focus:border-blue-600 focus:outline-none focus:ring-4 focus:ring-blue-100"
                disabled={searching}
              />
            </div>
            <button
              type="submit"
              disabled={searching}
              className="inline-flex items-center justify-center gap-2 rounded-xl bg-slate-900 px-5 py-2.5 text-sm font-semibold text-white shadow hover:bg-slate-800 disabled:opacity-60 transition"
            >
              {searching ? (
                <>
                  <Loader2 className="h-4 w-4 animate-spin" />
                  <span>Looking Up…</span>
                </>
              ) : (
                <>
                  <FileSearch className="h-4 w-4" />
                  <span>Look Up Claim</span>
                </>
              )}
            </button>
          </form>

          {/* Feedback messages */}
          {searchError && (
            <div className="mt-3 flex items-start gap-2 rounded-xl border border-red-200 bg-red-50 p-3 text-xs text-red-800">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-red-600" />
              <span>{searchError}</span>
            </div>
          )}

          {searchSuccess && (
            <div className="mt-3 flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-xs text-emerald-800">
              <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />
              <span>{searchSuccess}</span>
            </div>
          )}
        </div>
      </div>

      {/* ======================================================== */}
      {/* 3. CLAIMS LIST SECTION                                   */}
      {/* ======================================================== */}
      <section className="space-y-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <h2 className="text-lg font-bold text-slate-900">Your Tracked Claims</h2>
            {!loading && (
              <span className="rounded-full bg-blue-100 px-2.5 py-0.5 text-xs font-semibold text-blue-800">
                {claims.length}
              </span>
            )}
          </div>
          <span className="text-xs text-slate-400">Sorted by submission</span>
        </div>

        {/* Global error */}
        {refreshError && (
          <div className="flex items-center gap-2 rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-800">
            <AlertTriangle className="h-4 w-4 text-amber-600" />
            <span>{refreshError}</span>
          </div>
        )}

        {/* Loading skeleton */}
        {loading && (
          <div className="grid gap-4 md:grid-cols-2">
            {[1, 2].map((i) => (
              <div
                key={i}
                className="animate-pulse rounded-2xl border border-slate-200 bg-white p-6 shadow-sm space-y-4"
              >
                <div className="flex justify-between items-center">
                  <div className="h-5 w-40 bg-slate-200 rounded" />
                  <div className="h-5 w-24 bg-slate-200 rounded-full" />
                </div>
                <div className="h-3 w-56 bg-slate-100 rounded" />
                <div className="border-t border-slate-100 pt-3 flex justify-between">
                  <div className="h-3 w-28 bg-slate-100 rounded" />
                  <div className="h-3 w-28 bg-slate-100 rounded" />
                </div>
              </div>
            ))}
          </div>
        )}

        {/* Empty state */}
        {!loading && claims.length === 0 && (
          <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-12 text-center shadow-sm">
            <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-blue-50 text-blue-600 mb-3">
              <FileText className="h-7 w-7" />
            </div>
            <h3 className="text-base font-bold text-slate-900">No Tracked Claims</h3>
            <p className="mx-auto mt-1 max-w-md text-xs text-slate-500 sm:text-sm">
              You haven&apos;t submitted any claims from this device yet. When you file a First Notice of Loss (FNOL), it will appear here automatically.
            </p>
            <div className="mt-5 flex justify-center gap-3">
              <Link
                to="/policyholder/claims/report"
                className="inline-flex items-center gap-2 rounded-xl bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white shadow hover:bg-blue-700 transition"
              >
                <PlusCircle className="h-4 w-4" />
                <span>File a Claim Now</span>
              </Link>
            </div>
          </div>
        )}

        {/* Claims Grid */}
        {!loading && claims.length > 0 && (
          <div className="grid gap-4 md:grid-cols-2">
            {claims.map((claim) => {
              const statusInfo = getClaimStatusBadge(claim.status);

              return (
                <div
                  key={claim.claimNumber}
                  className="flex flex-col justify-between rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm transition hover:shadow-md hover:border-blue-200 space-y-4"
                >
                  {/* Top Bar: Claim number & Status badge */}
                  <div className="flex items-start justify-between gap-3">
                    <div>
                      <div className="flex items-center gap-2">
                        <span className="font-mono text-sm font-bold text-slate-900">
                          {claim.claimNumber}
                        </span>
                      </div>
                      <p className="mt-0.5 text-xs text-slate-400">
                        Policy ID: #{claim.policyId || '—'}
                      </p>
                    </div>

                    <span
                      className={`inline-block rounded-full border px-2.5 py-0.5 text-xs font-semibold uppercase tracking-wider ${statusInfo.classes}`}
                    >
                      {statusInfo.label}
                    </span>
                  </div>

                  {/* Incident Info */}
                  <div className="space-y-2 text-xs text-slate-600">
                    <div className="flex items-center gap-2">
                      <Calendar className="h-3.5 w-3.5 text-slate-400 shrink-0" />
                      <span>Incident Date: <strong className="text-slate-800">{formatDate(claim.incidentDate)}</strong></span>
                    </div>

                    {claim.incidentLocation && (
                      <div className="flex items-center gap-2">
                        <MapPin className="h-3.5 w-3.5 text-slate-400 shrink-0" />
                        <span className="truncate">{claim.incidentLocation}</span>
                      </div>
                    )}

                    {claim.incidentDescription && (
                      <p className="line-clamp-2 text-slate-500 italic bg-slate-50 p-2.5 rounded-lg border border-slate-100">
                        &ldquo;{claim.incidentDescription}&rdquo;
                      </p>
                    )}
                  </div>

                  {/* Footer Bar: Reported loss & Actions */}
                  <div className="border-t border-slate-100 pt-3 flex items-center justify-between">
                    <div>
                      <span className="text-[10px] uppercase font-semibold text-slate-400 block">Reported Loss</span>
                      <span className="text-base font-bold text-slate-900">
                        {formatCurrency(claim.reportedLoss)}
                      </span>
                    </div>

                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={() => handleRemoveClaim(claim.claimNumber)}
                        className="rounded-lg p-2 text-slate-400 hover:text-red-600 hover:bg-red-50 transition"
                        title="Remove from local list"
                      >
                        <Trash2 className="h-4 w-4" />
                      </button>

                      <Link
                        to={`/policyholder/claims/${encodeURIComponent(claim.claimNumber)}`}
                        className="inline-flex items-center gap-1.5 rounded-xl bg-blue-50 px-3.5 py-2 text-xs font-semibold text-blue-700 border border-blue-200/60 hover:bg-blue-600 hover:text-white transition group"
                      >
                        <span>View Details</span>
                        <ArrowRight className="h-3.5 w-3.5 transition group-hover:translate-x-0.5" />
                      </Link>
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

export default MyClaimsPage;

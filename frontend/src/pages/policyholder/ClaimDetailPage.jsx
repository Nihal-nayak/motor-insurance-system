import { useState, useEffect, useCallback } from 'react';
import { useParams, Link } from 'react-router-dom';
import {
  AlertCircle,
  ArrowLeft,
  Calendar,
  CheckCircle2,
  Clock,
  Copy,
  Check,
  Download,
  FileCheck2,
  FileText,
  FileUp,
  FileX2,
  Image as ImageIcon,
  ListTodo,
  Loader2,
  MapPin,
  Paperclip,
  RotateCw,
  Scale,
  UploadCloud,
  UserCheck,
  XCircle,
} from 'lucide-react';
import { claimApi } from '../../api/claimApi';
import { EVIDENCE_TYPES } from '../../utils/constants';

// ---------------------------------------------------------------------------
// Helpers & Metadata
// ---------------------------------------------------------------------------

/** Maximum upload file size: 10 Megabytes */
const MAX_FILE_SIZE_BYTES = 10 * 1024 * 1024;

/** Allowed file MIME types and extensions */
const ALLOWED_MIME_TYPES = ['image/jpeg', 'image/png', 'application/pdf'];
const ALLOWED_EXTENSIONS = ['.jpg', '.jpeg', '.png', '.pdf'];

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
 * Formats an ISO datetime string into a readable date and time.
 */
function formatDateTime(dt) {
  if (!dt) return '—';
  try {
    return new Date(dt).toLocaleString('en-IN', {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
      hour: '2-digit',
      minute: '2-digit',
    });
  } catch {
    return dt;
  }
}

/**
 * Formats bytes into a human-friendly size string (KB / MB).
 */
function formatFileSize(bytes) {
  if (!bytes || bytes <= 0) return '0 B';
  const k = 1024;
  const sizes = ['B', 'KB', 'MB', 'GB'];
  const i = Math.floor(Math.log(bytes) / Math.log(k));
  return `${parseFloat((bytes / Math.pow(k, i)).toFixed(1))} ${sizes[i]}`;
}

/**
 * Metadata for each claim lifecycle status.
 */
const STATUS_METADATA = {
  FNOL_RECEIVED: {
    label: 'FNOL Received',
    description: 'First notice of loss submitted and recorded in the system.',
  },
  UNDER_REVIEW: {
    label: 'Under Review',
    description: 'Initial review of policy coverage and accident circumstances.',
  },
  INVESTIGATION: {
    label: 'Investigation',
    description: 'Detailed damage investigation and evidence evaluation.',
  },
  APPROVED: {
    label: 'Claim Approved',
    description: 'Adjuster approved the claim for settlement processing.',
  },
  REJECTED: {
    label: 'Claim Rejected',
    description: 'Claim evaluated and declined based on policy terms.',
  },
  SETTLEMENT_PENDING: {
    label: 'Settlement Pending',
    description: 'Final payout calculation and accounting authorization in progress.',
  },
  SETTLED: {
    label: 'Settled',
    description: 'Payment authorized and disbursed to policyholder.',
  },
  CLOSED: {
    label: 'Claim Closed',
    description: 'Claim lifecycle completed and finalized.',
  },
};

/**
 * Metadata & styling for supported evidence categories.
 */
const EVIDENCE_TYPE_META = {
  ACCIDENT_PHOTO: {
    label: 'Accident Scene Photo',
    badge: 'bg-amber-50 text-amber-700 border-amber-200',
    description: 'Photos taken at the collision or incident site',
  },
  VEHICLE_DAMAGE_PHOTO: {
    label: 'Vehicle Damage Photo',
    badge: 'bg-blue-50 text-blue-700 border-blue-200',
    description: 'Photos showing specific impact damage to the vehicle',
  },
  POLICE_REPORT: {
    label: 'Police Report / FIR',
    badge: 'bg-purple-50 text-purple-700 border-purple-200',
    description: 'Official police FIR or incident report document',
  },
  REPAIR_ESTIMATE: {
    label: 'Repair Estimate',
    badge: 'bg-emerald-50 text-emerald-700 border-emerald-200',
    description: 'Authorized workshop quotation or estimate bill',
  },
  OTHER: {
    label: 'Other Supporting Document',
    badge: 'bg-slate-100 text-slate-700 border-slate-200',
    description: 'Any other relevant document or correspondence',
  },
};

/**
 * Builds the appropriate linear status sequence based on claim status and decisions.
 */
function getTimelineStages(currentStatus, decisions = []) {
  const normStatus = (currentStatus || '').toUpperCase();
  const hasRejectionDecision = decisions.some(
    (d) => (d.decision || '').toUpperCase() === 'REJECTED'
  );

  // If rejected or closed after rejection, use the rejection branch
  const isRejectionPath =
    normStatus === 'REJECTED' ||
    (normStatus === 'CLOSED' && hasRejectionDecision);

  if (isRejectionPath) {
    return [
      'FNOL_RECEIVED',
      'UNDER_REVIEW',
      'INVESTIGATION',
      'REJECTED',
      'CLOSED',
    ];
  }

  // Standard approval path
  return [
    'FNOL_RECEIVED',
    'UNDER_REVIEW',
    'INVESTIGATION',
    'APPROVED',
    'SETTLEMENT_PENDING',
    'SETTLED',
    'CLOSED',
  ];
}

/**
 * Returns badge styling for an activity status.
 */
function getActivityStatusBadge(status) {
  switch ((status || '').toUpperCase()) {
    case 'COMPLETED':
      return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    case 'IN_PROGRESS':
      return 'bg-blue-50 text-blue-700 border-blue-200';
    case 'CANCELLED':
      return 'bg-slate-100 text-slate-500 border-slate-200';
    case 'PENDING':
    default:
      return 'bg-amber-50 text-amber-700 border-amber-200';
  }
}

/**
 * Returns status badge classes for the top header.
 */
function getHeaderStatusBadge(status) {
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
// Component
// ---------------------------------------------------------------------------

/**
 * ClaimDetailPage — MotorSure Stage 5C
 *
 * Detailed claim tracking and evidence management view for an authenticated POLICYHOLDER:
 * - Real-time claim status and incident summary
 * - Dynamic lifecycle timeline (supporting REJECTED branch and CLOSED state)
 * - Evidence upload (JPEG, PNG, PDF <= 10MB) and listing
 * - Authenticated file downloads
 * - Read-only claim activities log
 * - Read-only adjuster decisions history
 */
export function ClaimDetailPage() {
  const { claimNumber } = useParams();

  // Data states
  const [claim, setClaim] = useState(null);
  const [activities, setActivities] = useState([]);
  const [decisions, setDecisions] = useState([]);
  const [evidenceList, setEvidenceList] = useState([]);

  // Loading & error states
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [copied, setCopied] = useState(false);

  // Evidence upload form state
  const [selectedFile, setSelectedFile] = useState(null);
  const [selectedEvidenceType, setSelectedEvidenceType] = useState('');
  const [uploading, setUploading] = useState(false);
  const [uploadProgress, setUploadProgress] = useState(0);
  const [uploadError, setUploadError] = useState('');
  const [uploadSuccess, setUploadSuccess] = useState('');

  // Evidence download state (tracks ID of item currently downloading)
  const [downloadingId, setDownloadingId] = useState(null);
  const [downloadError, setDownloadError] = useState('');

  /**
   * Loads claim, activities, decisions, and evidence concurrently.
   */
  const loadClaimDetails = useCallback(async () => {
    if (!claimNumber) return;

    setLoading(true);
    setError('');

    const [claimRes, actRes, decRes, evRes] = await Promise.allSettled([
      claimApi.getClaimByNumber(claimNumber),
      claimApi.getClaimActivities(claimNumber),
      claimApi.getClaimDecisions(claimNumber),
      claimApi.getClaimEvidence(claimNumber),
    ]);

    if (claimRes.status === 'fulfilled' && claimRes.value) {
      setClaim(claimRes.value);
    } else {
      const errMsg =
        claimRes.reason?.userMessage ||
        claimRes.reason?.response?.data?.message ||
        'Unable to load claim details. Please verify the claim number or your access permissions.';
      setError(errMsg);
      setLoading(false);
      return;
    }

    if (actRes.status === 'fulfilled') {
      setActivities(Array.isArray(actRes.value) ? actRes.value : []);
    }

    if (decRes.status === 'fulfilled') {
      setDecisions(Array.isArray(decRes.value) ? decRes.value : []);
    }

    if (evRes.status === 'fulfilled') {
      setEvidenceList(Array.isArray(evRes.value) ? evRes.value : []);
    }

    setLoading(false);
  }, [claimNumber]);

  useEffect(() => {
    let isMounted = true;

    async function fetchInitialDetails() {
      if (!claimNumber) return;

      const [claimRes, actRes, decRes, evRes] = await Promise.allSettled([
        claimApi.getClaimByNumber(claimNumber),
        claimApi.getClaimActivities(claimNumber),
        claimApi.getClaimDecisions(claimNumber),
        claimApi.getClaimEvidence(claimNumber),
      ]);

      if (!isMounted) return;

      if (claimRes.status === 'fulfilled' && claimRes.value) {
        setClaim(claimRes.value);
      } else {
        const errMsg =
          claimRes.reason?.userMessage ||
          claimRes.reason?.response?.data?.message ||
          'Unable to load claim details. Please verify the claim number or your access permissions.';
        setError(errMsg);
        setLoading(false);
        return;
      }

      if (actRes.status === 'fulfilled') {
        setActivities(Array.isArray(actRes.value) ? actRes.value : []);
      }

      if (decRes.status === 'fulfilled') {
        setDecisions(Array.isArray(decRes.value) ? decRes.value : []);
      }

      if (evRes.status === 'fulfilled') {
        setEvidenceList(Array.isArray(evRes.value) ? evRes.value : []);
      }

      setLoading(false);
    }

    fetchInitialDetails();

    return () => {
      isMounted = false;
    };
  }, [claimNumber]);

  /**
   * Clipboard copy helper
   */
  const handleCopyClaimNumber = () => {
    if (claim?.claimNumber) {
      navigator.clipboard.writeText(claim.claimNumber);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    }
  };

  /**
   * File selection change handler with client-side validation
   */
  const handleFileChange = (e) => {
    setUploadError('');
    setUploadSuccess('');
    const file = e.target.files?.[0];

    if (!file) {
      setSelectedFile(null);
      return;
    }

    // Validate file size (10 MB maximum)
    if (file.size > MAX_FILE_SIZE_BYTES) {
      setUploadError(
        `File is too large (${formatFileSize(file.size)}). Maximum allowed file size is 10 MB.`
      );
      e.target.value = '';
      setSelectedFile(null);
      return;
    }

    // Validate file extension and MIME type
    const lowerName = file.name.toLowerCase();
    const hasValidExt = ALLOWED_EXTENSIONS.some((ext) => lowerName.endsWith(ext));
    const hasValidMime = file.type ? ALLOWED_MIME_TYPES.includes(file.type) : true;

    if (!hasValidExt || !hasValidMime) {
      setUploadError(
        'Unsupported file format. Please upload a JPEG (.jpg, .jpeg), PNG (.png), or PDF (.pdf) file.'
      );
      e.target.value = '';
      setSelectedFile(null);
      return;
    }

    setSelectedFile(file);
  };

  /**
   * Evidence Upload Submission Handler
   * Constructs FormData containing 'file' and 'evidenceType',
   * without manually setting multipart header with missing boundary.
   */
  const handleUploadSubmit = async (e) => {
    e.preventDefault();
    setUploadError('');
    setUploadSuccess('');

    if (!selectedFile) {
      setUploadError('Please select a file to upload.');
      return;
    }

    if (!selectedEvidenceType) {
      setUploadError('Please select an evidence category.');
      return;
    }

    setUploading(true);
    setUploadProgress(0);

    const formData = new FormData();
    formData.append('file', selectedFile);
    formData.append('evidenceType', selectedEvidenceType);

    try {
      await claimApi.uploadEvidence(
        claim.claimNumber,
        formData,
        (progressEvent) => {
          if (progressEvent.total) {
            const percent = Math.round((progressEvent.loaded * 100) / progressEvent.total);
            setUploadProgress(percent);
          }
        }
      );

      setUploadSuccess(`"${selectedFile.name}" was uploaded successfully.`);
      setSelectedFile(null);
      setSelectedEvidenceType('');
      setUploadProgress(0);

      // Reset the file input element in DOM
      const fileInput = document.getElementById('evidenceFileInput');
      if (fileInput) fileInput.value = '';

      // Refresh evidence list from backend
      const updatedEvidence = await claimApi.getClaimEvidence(claim.claimNumber);
      setEvidenceList(Array.isArray(updatedEvidence) ? updatedEvidence : []);
    } catch (err) {
      console.error('Evidence upload failed:', err);
      const msg =
        err.userMessage ||
        err.response?.data?.message ||
        'Failed to upload evidence file. Please verify file format and size.';
      setUploadError(msg);
    } finally {
      setUploading(false);
    }
  };

  /**
   * Evidence File Download Handler
   * Uses authenticated Axios GET with responseType: 'blob' to stream the file,
   * then creates an object URL and triggers a browser download.
   */
  const handleDownloadEvidence = async (evidence) => {
    if (!evidence || !evidence.id) return;

    setDownloadingId(evidence.id);
    setDownloadError('');

    try {
      const response = await claimApi.downloadEvidence(claim.claimNumber, evidence.id);

      // Extract filename from originalFilename or fallback
      const downloadFilename =
        evidence.originalFilename || `claim-evidence-${evidence.id}`;

      // Create a Blob and trigger standard browser download
      const blob = new Blob([response.data], {
        type: response.headers['content-type'] || evidence.contentType || 'application/octet-stream',
      });
      const downloadUrl = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = downloadUrl;
      link.download = downloadFilename;
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(downloadUrl);
    } catch (err) {
      console.error('File download failed:', err);
      const msg =
        err.userMessage ||
        err.response?.data?.message ||
        'Failed to download the evidence file.';
      setDownloadError(msg);
    } finally {
      setDownloadingId(null);
    }
  };

  // ---------------------------------------------------------------------------
  // Loading & Error States
  // ---------------------------------------------------------------------------

  if (loading) {
    return (
      <div className="space-y-6 pb-12">
        <div className="h-6 w-32 animate-pulse rounded bg-slate-200" />
        <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm space-y-6">
          <div className="h-8 w-64 animate-pulse rounded bg-slate-200" />
          <div className="grid gap-4 sm:grid-cols-3">
            {[1, 2, 3].map((i) => (
              <div key={i} className="h-20 animate-pulse rounded-xl bg-slate-100" />
            ))}
          </div>
          <div className="h-40 animate-pulse rounded-xl bg-slate-50" />
        </div>
      </div>
    );
  }

  if (error || !claim) {
    return (
      <div className="space-y-6 pb-12">
        <Link
          to="/policyholder/claims"
          className="inline-flex items-center gap-2 text-sm font-semibold text-slate-600 hover:text-slate-900 transition"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to My Claims</span>
        </Link>

        <div
          role="alert"
          className="flex items-start gap-4 rounded-2xl border border-red-200 bg-red-50 p-6 shadow-sm"
        >
          <AlertCircle className="mt-0.5 h-6 w-6 shrink-0 text-red-600" />
          <div className="flex-1">
            <h2 className="text-base font-bold text-red-900">Claim Access Restricted</h2>
            <p className="mt-1 text-sm text-red-700">{error || 'Claim not found.'}</p>
            <div className="mt-4 flex gap-3">
              <button
                type="button"
                onClick={loadClaimDetails}
                className="rounded-lg border border-red-300 bg-white px-4 py-2 text-xs font-semibold text-red-700 shadow-sm hover:bg-red-50"
              >
                Retry
              </button>
              <Link
                to="/policyholder/claims"
                className="rounded-lg bg-red-700 px-4 py-2 text-xs font-semibold text-white shadow hover:bg-red-800"
              >
                Return to Claims List
              </Link>
            </div>
          </div>
        </div>
      </div>
    );
  }

  // ---------------------------------------------------------------------------
  // Timeline calculations
  // ---------------------------------------------------------------------------
  const stages = getTimelineStages(claim.status, decisions);
  const currentStatusIndex = stages.indexOf((claim.status || '').toUpperCase());

  return (
    <div className="space-y-8 pb-12">
      {/* ======================================================== */}
      {/* 1. TOP NAVIGATION & ACTIONS                              */}
      {/* ======================================================== */}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <Link
          to="/policyholder/claims"
          className="inline-flex items-center gap-2 text-sm font-semibold text-slate-600 hover:text-blue-600 transition"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to My Claims</span>
        </Link>

        <button
          type="button"
          onClick={loadClaimDetails}
          className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3.5 py-1.5 text-xs font-semibold text-slate-700 shadow-sm transition hover:bg-slate-50 hover:text-slate-900"
        >
          <RotateCw className="h-3.5 w-3.5" />
          <span>Refresh Details</span>
        </button>
      </div>

      {/* ======================================================== */}
      {/* 2. CLAIM OVERVIEW HEADER CARD                            */}
      {/* ======================================================== */}
      <div className="rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm sm:p-8">
        <div className="flex flex-col gap-6 lg:flex-row lg:items-start lg:justify-between">
          <div className="space-y-3">
            <div className="flex flex-wrap items-center gap-3">
              <span className="font-mono text-xl font-bold tracking-tight text-slate-900 sm:text-2xl">
                {claim.claimNumber}
              </span>

              <button
                type="button"
                onClick={handleCopyClaimNumber}
                className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-slate-50 px-2.5 py-1 text-xs font-medium text-slate-600 hover:bg-slate-100 transition"
                title="Copy claim number"
              >
                {copied ? (
                  <>
                    <Check className="h-3.5 w-3.5 text-emerald-600" />
                    <span className="text-emerald-700">Copied!</span>
                  </>
                ) : (
                  <>
                    <Copy className="h-3.5 w-3.5" />
                    <span>Copy</span>
                  </>
                )}
              </button>

              <span
                className={`inline-block rounded-full border px-3 py-1 text-xs font-semibold uppercase tracking-wider ${getHeaderStatusBadge(
                  claim.status
                )}`}
              >
                {(claim.status || '—').replace(/_/g, ' ')}
              </span>
            </div>

            <p className="text-xs text-slate-500">
              Linked to Policy ID: <strong className="text-slate-700 font-mono">#{claim.policyId}</strong> · Registered on{' '}
              {formatDateTime(claim.incidentDate)}
            </p>
          </div>

          {/* Quick Metrics */}
          <div className="flex flex-wrap items-center gap-4 border-t border-slate-100 pt-4 lg:border-t-0 lg:pt-0">
            <div className="rounded-xl border border-slate-100 bg-slate-50 p-4 min-w-[140px]">
              <span className="text-[10px] uppercase font-semibold text-slate-400 block">Reported Loss</span>
              <span className="text-lg font-bold text-slate-900">
                {formatCurrency(claim.reportedLoss)}
              </span>
            </div>

            <div className="rounded-xl border border-slate-100 bg-slate-50 p-4 min-w-[150px]">
              <span className="text-[10px] uppercase font-semibold text-slate-400 block">Assigned Adjuster</span>
              <div className="flex items-center gap-1.5 mt-0.5">
                <UserCheck className="h-4 w-4 text-slate-500" />
                <span className="text-sm font-semibold text-slate-800">
                  {claim.assignedAdjusterId ? `Adjuster #${claim.assignedAdjusterId}` : 'Pending Assignment'}
                </span>
              </div>
            </div>
          </div>
        </div>

        {/* Incident Summary description */}
        <div className="mt-6 border-t border-slate-100 pt-6 grid gap-4 sm:grid-cols-2">
          <div>
            <span className="text-xs font-semibold uppercase tracking-wider text-slate-400 block mb-1">
              Incident Location
            </span>
            <div className="flex items-start gap-2 text-sm text-slate-700">
              <MapPin className="h-4 w-4 text-slate-400 shrink-0 mt-0.5" />
              <span>{claim.incidentLocation || 'Not specified'}</span>
            </div>
          </div>

          <div>
            <span className="text-xs font-semibold uppercase tracking-wider text-slate-400 block mb-1">
              Incident Description
            </span>
            <p className="text-sm text-slate-600 bg-slate-50 p-3 rounded-xl border border-slate-100">
              {claim.incidentDescription || 'No description provided.'}
            </p>
          </div>
        </div>
      </div>

      {/* ======================================================== */}
      {/* 3. LIFECYCLE STATUS TIMELINE                             */}
      {/* ======================================================== */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
        <div className="mb-6">
          <h2 className="text-base font-bold text-slate-900 sm:text-lg">Claim Lifecycle Status</h2>
          <p className="text-xs text-slate-500">
            Real-time progression through the insurance workflow.
          </p>
        </div>

        {/* Timeline Horizontal Steps (desktop) & Vertical List (mobile) */}
        <div className="relative">
          <div className="space-y-6 sm:space-y-0 sm:grid sm:grid-cols-5 lg:grid-cols-7 sm:gap-2">
            {stages.map((stageKey, idx) => {
              const meta = STATUS_METADATA[stageKey] || { label: stageKey, description: '' };
              const isCurrent = idx === currentStatusIndex;
              const isPast = idx < currentStatusIndex;
              const isRejectedStage = stageKey === 'REJECTED';

              let circleClasses = 'bg-slate-100 border-slate-300 text-slate-400';
              let textClasses = 'text-slate-400';

              if (isPast) {
                circleClasses = 'bg-blue-600 border-blue-600 text-white';
                textClasses = 'text-slate-700 font-medium';
              } else if (isCurrent) {
                if (isRejectedStage) {
                  circleClasses = 'bg-red-600 border-red-600 text-white ring-4 ring-red-100 animate-pulse';
                  textClasses = 'text-red-700 font-bold';
                } else if (stageKey === 'CLOSED') {
                  circleClasses = 'bg-slate-800 border-slate-800 text-white ring-4 ring-slate-100';
                  textClasses = 'text-slate-900 font-bold';
                } else if (stageKey === 'APPROVED' || stageKey === 'SETTLED') {
                  circleClasses = 'bg-emerald-600 border-emerald-600 text-white ring-4 ring-emerald-100 animate-pulse';
                  textClasses = 'text-emerald-700 font-bold';
                } else {
                  circleClasses = 'bg-blue-600 border-blue-600 text-white ring-4 ring-blue-100 animate-pulse';
                  textClasses = 'text-blue-700 font-bold';
                }
              }

              return (
                <div key={stageKey} className="flex sm:flex-col items-start sm:items-center text-left sm:text-center relative gap-3 sm:gap-2">
                  {/* Step Circle Indicator */}
                  <div
                    className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-full border-2 transition-all ${circleClasses}`}
                  >
                    {isPast ? (
                      <Check className="h-4 w-4" />
                    ) : isRejectedStage && isCurrent ? (
                      <XCircle className="h-5 w-5" />
                    ) : (
                      <span className="text-xs font-bold">{idx + 1}</span>
                    )}
                  </div>

                  {/* Step Description */}
                  <div className="sm:mt-1 space-y-0.5">
                    <p className={`text-xs ${textClasses}`}>
                      {meta.label}
                    </p>
                    <p className="hidden lg:block text-[10px] text-slate-400 leading-tight max-w-[130px]">
                      {meta.description}
                    </p>
                    {isCurrent && (
                      <span className="inline-block mt-0.5 rounded-full bg-blue-100 text-blue-800 px-2 py-0.2 text-[9px] font-semibold uppercase">
                        Active Stage
                      </span>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      </div>

      {/* ======================================================== */}
      {/* 4. EVIDENCE UPLOAD & ATTACHMENTS (Stage 5C)               */}
      {/* ======================================================== */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8 space-y-8">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 border-b border-slate-100 pb-5">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-blue-50 text-blue-600">
              <UploadCloud className="h-5 w-5" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-base font-bold text-slate-900">Claim Evidence &amp; Documents</h2>
                <span className="rounded-full bg-blue-100 px-2.5 py-0.5 text-xs font-semibold text-blue-800">
                  {evidenceList.length}
                </span>
              </div>
              <p className="text-xs text-slate-500">
                Upload accident photos, police reports, and repair estimates to support your claim.
              </p>
            </div>
          </div>
        </div>

        {/* Upload Form Box */}
        <div className="rounded-xl border border-slate-200/80 bg-slate-50/70 p-5 sm:p-6">
          <h3 className="text-sm font-bold text-slate-900 mb-1 flex items-center gap-2">
            <FileUp className="h-4 w-4 text-blue-600" />
            <span>Upload New Evidence</span>
          </h3>
          <p className="text-xs text-slate-500 mb-5">
            Supported formats: JPEG (.jpg, .jpeg), PNG (.png), and PDF (.pdf). Maximum size: 10 MB per file.
          </p>

          <form onSubmit={handleUploadSubmit} className="space-y-4">
            <div className="grid gap-4 sm:grid-cols-2">
              {/* Evidence Category Select */}
              <div>
                <label htmlFor="evidenceTypeSelect" className="block text-xs font-semibold uppercase tracking-wider text-slate-600 mb-1.5">
                  Evidence Category <span className="text-red-500">*</span>
                </label>
                <select
                  id="evidenceTypeSelect"
                  value={selectedEvidenceType}
                  onChange={(e) => {
                    setSelectedEvidenceType(e.target.value);
                    setUploadError('');
                  }}
                  disabled={uploading}
                  className="w-full rounded-xl border border-slate-300 bg-white py-2.5 px-3 text-sm text-slate-900 focus:border-blue-600 focus:outline-none focus:ring-4 focus:ring-blue-100 disabled:bg-slate-100"
                >
                  <option value="">— Select an evidence category —</option>
                  {Object.values(EVIDENCE_TYPES).map((typeKey) => {
                    const meta = EVIDENCE_TYPE_META[typeKey];
                    return (
                      <option key={typeKey} value={typeKey}>
                        {meta?.label || typeKey}
                      </option>
                    );
                  })}
                </select>
              </div>

              {/* File Input */}
              <div>
                <label htmlFor="evidenceFileInput" className="block text-xs font-semibold uppercase tracking-wider text-slate-600 mb-1.5">
                  Select File <span className="text-red-500">*</span>
                </label>
                <input
                  id="evidenceFileInput"
                  type="file"
                  accept=".jpg,.jpeg,.png,.pdf,image/jpeg,image/png,application/pdf"
                  onChange={handleFileChange}
                  disabled={uploading}
                  className="block w-full text-xs text-slate-500 file:mr-3 file:py-2 file:px-4 file:rounded-lg file:border-0 file:text-xs file:font-semibold file:bg-blue-50 file:text-blue-700 hover:file:bg-blue-100 cursor-pointer border border-slate-300 rounded-xl bg-white p-1"
                />
              </div>
            </div>

            {/* Selected File Details Preview */}
            {selectedFile && (
              <div className="flex items-center justify-between gap-3 rounded-lg border border-slate-200 bg-white px-3.5 py-2 text-xs text-slate-700">
                <div className="flex items-center gap-2 truncate">
                  <Paperclip className="h-3.5 w-3.5 text-slate-400 shrink-0" />
                  <span className="font-medium truncate">{selectedFile.name}</span>
                  <span className="text-slate-400">({formatFileSize(selectedFile.size)})</span>
                </div>
                <button
                  type="button"
                  onClick={() => {
                    setSelectedFile(null);
                    const fileInput = document.getElementById('evidenceFileInput');
                    if (fileInput) fileInput.value = '';
                  }}
                  disabled={uploading}
                  className="text-slate-400 hover:text-red-600 transition"
                  title="Remove file"
                >
                  Remove
                </button>
              </div>
            )}

            {/* Upload Progress Bar */}
            {uploading && uploadProgress > 0 && (
              <div className="space-y-1">
                <div className="flex justify-between text-[11px] text-slate-500">
                  <span>Uploading to claim records…</span>
                  <span>{uploadProgress}%</span>
                </div>
                <div className="h-1.5 w-full rounded-full bg-slate-200 overflow-hidden">
                  <div
                    className="h-full bg-blue-600 transition-all duration-300 rounded-full"
                    style={{ width: `${uploadProgress}%` }}
                  />
                </div>
              </div>
            )}

            {/* Upload Feedback Messages */}
            {uploadError && (
              <div className="flex items-start gap-2 rounded-xl border border-red-200 bg-red-50 p-3 text-xs text-red-800">
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-red-600" />
                <span>{uploadError}</span>
              </div>
            )}

            {uploadSuccess && (
              <div className="flex items-start gap-2 rounded-xl border border-emerald-200 bg-emerald-50 p-3 text-xs text-emerald-800">
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />
                <span>{uploadSuccess}</span>
              </div>
            )}

            {/* Submit Action */}
            <div className="flex justify-end pt-1">
              <button
                type="submit"
                disabled={uploading || !selectedFile || !selectedEvidenceType}
                className="inline-flex items-center gap-2 rounded-xl bg-blue-600 px-5 py-2.5 text-xs font-semibold text-white shadow hover:bg-blue-700 disabled:opacity-50 disabled:cursor-not-allowed transition"
              >
                {uploading ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" />
                    <span>Uploading Evidence…</span>
                  </>
                ) : (
                  <>
                    <FileUp className="h-4 w-4" />
                    <span>Upload Attachment</span>
                  </>
                )}
              </button>
            </div>
          </form>
        </div>

        {/* Global Download Error Notice */}
        {downloadError && (
          <div className="flex items-start gap-2 rounded-xl border border-red-200 bg-red-50 p-3 text-xs text-red-800">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-red-600" />
            <span>{downloadError}</span>
          </div>
        )}

        {/* Evidence Attachments List */}
        <div className="space-y-3">
          <h3 className="text-sm font-bold text-slate-900">Attached Documents &amp; Photos</h3>

          {evidenceList.length === 0 ? (
            <div className="rounded-xl border border-dashed border-slate-200 bg-slate-50 p-8 text-center text-xs text-slate-500">
              No evidence documents have been uploaded for this claim yet. Use the upload form above to attach accident photos or repair estimates.
            </div>
          ) : (
            <div className="grid gap-3 sm:grid-cols-2">
              {evidenceList.map((ev) => {
                const meta = EVIDENCE_TYPE_META[ev.evidenceType] || {
                  label: ev.evidenceType,
                  badge: 'bg-slate-100 text-slate-700 border-slate-200',
                };
                const isImage = (ev.contentType || '').startsWith('image/');
                const isDownloading = downloadingId === ev.id;

                return (
                  <div
                    key={ev.id}
                    className="flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-4 shadow-sm hover:border-blue-200 transition space-y-3"
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div className="flex items-start gap-2.5 truncate">
                        <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-blue-50 text-blue-600">
                          {isImage ? <ImageIcon className="h-4 w-4" /> : <FileText className="h-4 w-4" />}
                        </div>
                        <div className="truncate">
                          <p className="font-semibold text-xs text-slate-900 truncate" title={ev.originalFilename}>
                            {ev.originalFilename || `Evidence #${ev.id}`}
                          </p>
                          <p className="text-[10px] text-slate-400">
                            Uploaded {formatDateTime(ev.uploadedAt)}
                          </p>
                        </div>
                      </div>

                      <span
                        className={`shrink-0 rounded-full border px-2 py-0.5 text-[9px] font-semibold uppercase tracking-wider ${meta.badge}`}
                      >
                        {meta.label}
                      </span>
                    </div>

                    <div className="border-t border-slate-100 pt-2.5 flex items-center justify-between text-[11px] text-slate-500">
                      <span className="font-mono text-[10px] text-slate-400">
                        {ev.contentType || 'file'}
                      </span>

                      <button
                        type="button"
                        onClick={() => handleDownloadEvidence(ev)}
                        disabled={isDownloading}
                        className="inline-flex items-center gap-1.5 rounded-lg bg-slate-50 hover:bg-blue-50 text-slate-700 hover:text-blue-700 border border-slate-200 px-2.5 py-1 text-xs font-semibold transition disabled:opacity-50"
                        title="Download file"
                      >
                        {isDownloading ? (
                          <>
                            <Loader2 className="h-3 w-3 animate-spin text-blue-600" />
                            <span>Downloading…</span>
                          </>
                        ) : (
                          <>
                            <Download className="h-3 w-3" />
                            <span>Download</span>
                          </>
                        )}
                      </button>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      </div>

      {/* ======================================================== */}
      {/* 5. CLAIM DECISIONS HISTORY                               */}
      {/* ======================================================== */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
        <div className="flex items-center gap-3 border-b border-slate-100 pb-4 mb-6">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-purple-50 text-purple-600">
            <Scale className="h-5 w-5" />
          </div>
          <div>
            <h2 className="text-base font-bold text-slate-900">Claim Decisions</h2>
            <p className="text-xs text-slate-500">
              Official adjuster determination history (read-only for policyholders).
            </p>
          </div>
        </div>

        {decisions.length === 0 ? (
          <div className="rounded-xl border border-dashed border-slate-200 bg-slate-50 p-6 text-center text-xs text-slate-500">
            No official determination has been recorded yet. The claim is undergoing investigation.
          </div>
        ) : (
          <div className="space-y-4">
            {decisions.map((dec) => {
              const isApproved = (dec.decision || '').toUpperCase() === 'APPROVED';

              return (
                <div
                  key={dec.id}
                  className={`rounded-xl border p-4 sm:p-5 ${
                    isApproved
                      ? 'border-emerald-200 bg-emerald-50/50'
                      : 'border-red-200 bg-red-50/50'
                  }`}
                >
                  <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">
                    <div className="flex items-center gap-2">
                      {isApproved ? (
                        <FileCheck2 className="h-5 w-5 text-emerald-600" />
                      ) : (
                        <FileX2 className="h-5 w-5 text-red-600" />
                      )}
                      <span
                        className={`font-bold text-sm tracking-wide uppercase ${
                          isApproved ? 'text-emerald-800' : 'text-red-800'
                        }`}
                      >
                        Decision: {dec.decision}
                      </span>
                    </div>

                    <div className="text-xs text-slate-500">
                      Decided on {formatDateTime(dec.decidedAt)} · Decided By Adjuster #{dec.decidedBy}
                    </div>
                  </div>

                  {dec.reason && (
                    <div className="mt-3 text-xs sm:text-sm text-slate-700 bg-white/80 p-3 rounded-lg border border-slate-200/60">
                      <strong>Rationale:</strong> {dec.reason}
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </div>

      {/* ======================================================== */}
      {/* 6. CLAIM ACTIVITIES LOG                                  */}
      {/* ======================================================== */}
      <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8">
        <div className="flex items-center gap-3 border-b border-slate-100 pb-4 mb-6">
          <div className="flex h-10 w-10 items-center justify-center rounded-xl bg-blue-50 text-blue-600">
            <ListTodo className="h-5 w-5" />
          </div>
          <div>
            <h2 className="text-base font-bold text-slate-900">Investigation Activities</h2>
            <p className="text-xs text-slate-500">
              Tasks and inspections scheduled by the claims assessment team (read-only).
            </p>
          </div>
        </div>

        {activities.length === 0 ? (
          <div className="rounded-xl border border-dashed border-slate-200 bg-slate-50 p-6 text-center text-xs text-slate-500">
            No investigation tasks have been logged yet for this claim.
          </div>
        ) : (
          <div className="divide-y divide-slate-100">
            {activities.map((act) => {
              const statusClasses = getActivityStatusBadge(act.status);

              return (
                <div key={act.id} className="py-4 first:pt-0 last:pb-0 space-y-2">
                  <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-1">
                    <div className="flex items-center gap-2">
                      <span className="font-semibold text-sm text-slate-900">
                        {(act.activityType || 'TASK').replace(/_/g, ' ')}
                      </span>
                      <span
                        className={`rounded-full border px-2 py-0.5 text-[10px] font-semibold uppercase ${statusClasses}`}
                      >
                        {act.status}
                      </span>
                    </div>

                    <div className="text-[11px] text-slate-400">
                      Assigned to User #{act.assignedUserId}
                    </div>
                  </div>

                  {act.description && (
                    <p className="text-xs text-slate-600">{act.description}</p>
                  )}

                  <div className="flex flex-wrap items-center gap-4 text-[11px] text-slate-400 pt-1">
                    {act.dueAt && (
                      <span className="flex items-center gap-1">
                        <Clock className="h-3 w-3" />
                        Due: {formatDateTime(act.dueAt)}
                      </span>
                    )}

                    {act.completedAt && (
                      <span className="flex items-center gap-1 text-emerald-600 font-medium">
                        <CheckCircle2 className="h-3 w-3" />
                        Completed: {formatDateTime(act.completedAt)}
                      </span>
                    )}

                    {act.createdAt && (
                      <span className="flex items-center gap-1">
                        <Calendar className="h-3 w-3" />
                        Logged: {formatDateTime(act.createdAt)}
                      </span>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
}

export default ClaimDetailPage;

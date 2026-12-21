import { useState, useEffect, useCallback } from 'react';
import { useParams, Link } from 'react-router-dom';
import {
  Activity,
  AlertCircle,
  AlertTriangle,
  Archive,
  ArrowLeft,
  Banknote,
  Calendar,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  ClipboardList,
  Clock,
  Cpu,
  CreditCard,
  Download,
  FileCheck,
  FileText,
  Filter,
  History,
  Image as ImageIcon,
  Info,
  Loader2,
  Lock,
  MapPin,
  Play,
  Plus,
  Receipt,
  RotateCw,
  Scale,
  Shield,
  ShieldCheck,
  Sparkles,
  User,
  X,
  XCircle,
  Zap,
} from 'lucide-react';
import { useAuth } from '../../hooks/useAuth';
import { claimApi } from '../../api/claimApi';
import {
  DAMAGE_SEVERITY_META,
  ASSESSMENT_STATUS_META,
  DECISION_TYPE_META,
  ACTIVITY_STATUS_META,
  ACTIVITY_TYPES,
  PAYMENT_STATUS_META,
} from '../../utils/constants';

// ---------------------------------------------------------------------------
// Helpers — declared at module scope for ESLint compliance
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
 * Formats an ISO datetime string into readable Indian date and time.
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
 * Formats an ISO date string into a short readable date.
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
 * Safely parses the findingsJson string into an object.
 */
function parseFindings(findingsJson) {
  if (!findingsJson) return null;
  if (typeof findingsJson === 'object') return findingsJson;
  try {
    return JSON.parse(findingsJson);
  } catch {
    return null;
  }
}

/**
 * Returns badge styling for claim status.
 */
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
// Section Component: Policy & Vehicle Information (Section B + C)
// ---------------------------------------------------------------------------

/**
 * Displays policy and vehicle details associated with the claim.
 * Since the claim only exposes policyId (numeric) and there is no
 * REST endpoint to look up a policy by numeric ID, this section
 * shows the policyId and notes the limitation.
 */
function PolicyVehicleSection({ policyId }) {
  return (
    <div className="rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm space-y-4">
      <div className="flex items-center gap-2 border-b border-slate-100 pb-4">
        <Shield className="h-5 w-5 text-blue-600" />
        <h2 className="text-base font-bold text-slate-900">
          Policy &amp; Vehicle Information
        </h2>
      </div>

      <div className="grid gap-4 sm:grid-cols-2">
        {/* Policy Reference */}
        <div className="rounded-xl border border-slate-100 bg-slate-50 p-4 space-y-1">
          <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-400 block">
            Policy Reference
          </span>
          <span className="text-sm font-bold text-slate-900 font-mono block">
            Policy ID #{policyId || '—'}
          </span>
        </div>

        {/* Policy Coverage Notice */}
        <div className="rounded-xl border border-slate-100 bg-slate-50 p-4 flex items-start gap-2.5">
          <Info className="h-4 w-4 text-blue-600 shrink-0 mt-0.5" />
          <p className="text-xs text-slate-600 leading-relaxed">
            Associated vehicle and coverage terms are bound to Policy ID #{policyId || '—'}. Applicable limits and deductibles are verified during settlement review.
          </p>
        </div>
      </div>
    </div>
  );
}

// ---------------------------------------------------------------------------
// Section Component: Evidence Review (Section D)
// ---------------------------------------------------------------------------

/**
 * Displays evidence items with download and AI assessment trigger capabilities.
 * Reuses existing Stage 5C/5D evidence functionality.
 */
function EvidenceSection({
  evidenceList,
  assessments,
  triggeringId,
  downloadingId,
  onTriggerAssessment,
  onDownloadEvidence,
  onSelectAssessment,
}) {
  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8 space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2 border-b border-slate-100 pb-4">
        <div>
          <h2 className="text-base font-bold text-slate-900">
            Claim Evidence &amp; AI Analysis Queue
          </h2>
          <p className="text-xs text-slate-500">
            Review policyholder-submitted photos and documents. Run AI damage
            assessments on image evidence.
          </p>
        </div>
        <span className="text-xs text-slate-400 font-medium">
          {evidenceList.length} evidence{' '}
          {evidenceList.length === 1 ? 'item' : 'items'}
        </span>
      </div>

      {evidenceList.length === 0 ? (
        <div className="rounded-xl border border-dashed border-slate-200 bg-slate-50 p-8 text-center text-xs text-slate-500">
          No evidence documents or photographs have been attached to this claim
          yet.
        </div>
      ) : (
        <div className="grid gap-4 md:grid-cols-2">
          {evidenceList.map((ev) => {
            const isImage = (ev.contentType || '').startsWith('image/');
            const isAssessing = triggeringId === ev.id;
            const isDownloading = downloadingId === ev.id;

            // Check if any assessment was performed for this evidence item
            const evidenceAssessments = assessments.filter(
              (a) => a.evidenceId === ev.id
            );
            const latestItemAssessment = evidenceAssessments[0] || null;

            return (
              <div
                key={ev.id}
                className="flex flex-col justify-between rounded-xl border border-slate-200 bg-white p-5 shadow-sm hover:border-slate-300 transition space-y-4"
              >
                {/* File Metadata Header */}
                <div className="flex items-start justify-between gap-3">
                  <div className="flex items-start gap-3 truncate">
                    <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-blue-50 text-blue-600">
                      {isImage ? (
                        <ImageIcon className="h-5 w-5" />
                      ) : (
                        <FileText className="h-5 w-5" />
                      )}
                    </div>
                    <div className="truncate">
                      <p
                        className="font-bold text-xs text-slate-900 truncate"
                        title={ev.originalFilename}
                      >
                        {ev.originalFilename || `Evidence #${ev.id}`}
                      </p>
                      <p className="text-[11px] text-slate-400 mt-0.5">
                        Evidence ID: #{ev.id} ·{' '}
                        {formatDateTime(ev.uploadedAt)}
                      </p>
                    </div>
                  </div>

                  <span className="shrink-0 rounded-full border border-slate-200 bg-slate-50 px-2.5 py-0.5 text-[10px] font-semibold uppercase tracking-wider text-slate-700">
                    {(ev.evidenceType || 'EVIDENCE').replace(/_/g, ' ')}
                  </span>
                </div>

                {/* Previous AI Result Summary */}
                {latestItemAssessment && (
                  <div className="flex items-center justify-between rounded-lg border border-indigo-100 bg-indigo-50/60 px-3 py-2 text-xs">
                    <div className="flex items-center gap-1.5">
                      <Sparkles className="h-3.5 w-3.5 text-indigo-600 shrink-0" />
                      <span className="text-indigo-900 font-semibold">
                        Assessed: {latestItemAssessment.severity || 'EVAL'}
                      </span>
                      {latestItemAssessment.confidence != null && (
                        <span className="text-indigo-600 font-mono text-[11px]">
                          (
                          {(latestItemAssessment.confidence * 100).toFixed(0)}%)
                        </span>
                      )}
                    </div>

                    <button
                      type="button"
                      onClick={() =>
                        onSelectAssessment(latestItemAssessment.id)
                      }
                      className="text-[11px] font-semibold text-indigo-700 hover:underline"
                    >
                      View Result
                    </button>
                  </div>
                )}

                {/* Actions Bar */}
                <div className="border-t border-slate-100 pt-3 flex flex-wrap items-center justify-between gap-2">
                  <button
                    type="button"
                    onClick={() => onDownloadEvidence(ev)}
                    disabled={isDownloading}
                    className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition disabled:opacity-50"
                  >
                    {isDownloading ? (
                      <>
                        <Loader2 className="h-3.5 w-3.5 animate-spin text-blue-600" />
                        <span>Downloading…</span>
                      </>
                    ) : (
                      <>
                        <Download className="h-3.5 w-3.5" />
                        <span>Download</span>
                      </>
                    )}
                  </button>

                  {/* AI Assessment Button (Active for images only) */}
                  {isImage ? (
                    <button
                      type="button"
                      onClick={() => onTriggerAssessment(ev)}
                      disabled={isAssessing}
                      className="inline-flex items-center gap-1.5 rounded-xl bg-indigo-600 hover:bg-indigo-700 text-white px-3.5 py-1.5 text-xs font-semibold shadow-sm transition disabled:opacity-60"
                      title="Analyze image with Roboflow AI Damage Assessment model"
                    >
                      {isAssessing ? (
                        <>
                          <Loader2 className="h-3.5 w-3.5 animate-spin" />
                          <span>Analyzing Damage…</span>
                        </>
                      ) : (
                        <>
                          <Zap className="h-3.5 w-3.5 text-amber-300" />
                          <span>Run AI Assessment</span>
                        </>
                      )}
                    </button>
                  ) : (
                    <span className="text-[10px] text-slate-400 italic">
                      Document file (AI requires JPEG/PNG)
                    </span>
                  )}
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}



// ---------------------------------------------------------------------------
// Section Component: AI Damage Assessment Results (Section E)
// ---------------------------------------------------------------------------

/**
 * Render card for an individual assessment result.
 * Reuses the Stage 5D implementation with advisory labelling.
 */
function AssessmentResultCard({ assessment, evidenceList = [] }) {
  const [showRawJson, setShowRawJson] = useState(false);

  if (!assessment) return null;

  const severityMeta = DAMAGE_SEVERITY_META[assessment.severity] || {
    label: assessment.severity || 'Unknown',
    badge: 'bg-slate-100 text-slate-700 border-slate-200',
    description: 'Severity classification not available',
  };

  const statusMeta = ASSESSMENT_STATUS_META[assessment.assessmentStatus] || {
    label: assessment.assessmentStatus || 'Unknown',
    badge: 'bg-slate-100 text-slate-700 border-slate-200',
  };

  const findings = parseFindings(assessment.findingsJson);
  const matchedEvidence = evidenceList.find(
    (e) => e.id === assessment.evidenceId
  );

  // Extract detected damages or components lists
  const detectedDamages =
    findings?.detectedDamages || findings?.detected_damages || [];
  const detectedComponents =
    findings?.detectedComponents || findings?.detected_components || [];
  const warnings = findings?.warnings || [];
  const summaryText =
    findings?.findings ||
    (typeof assessment.findingsJson === 'string' && !findings
      ? assessment.findingsJson
      : null);

  const confidenceDisplay =
    assessment.confidenceAvailable !== false && assessment.confidence != null
      ? `${(assessment.confidence * 100).toFixed(1)}%`
      : 'N/A';

  return (
    <div className="rounded-2xl border border-indigo-100 bg-white p-6 shadow-sm space-y-6">
      {/* Top Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 border-b border-slate-100 pb-4">
        <div className="flex items-center gap-3">
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-indigo-50 text-indigo-600">
            <Cpu className="h-5 w-5" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h3 className="text-base font-bold text-slate-900">
                AI Damage Assessment #{assessment.id}
              </h3>
              <span
                className={`rounded-full border px-2.5 py-0.5 text-[10px] font-semibold uppercase tracking-wider ${statusMeta.badge}`}
              >
                {statusMeta.label}
              </span>
            </div>
            <p className="text-xs text-slate-500">
              Assessed on {formatDateTime(assessment.createdAt)} · Evaluated
              Evidence #{assessment.evidenceId}
              {matchedEvidence
                ? ` (${matchedEvidence.originalFilename})`
                : ''}
            </p>
          </div>
        </div>

        {/* Severity Badge */}
        <div className="flex items-center gap-2">
          <span className="text-xs text-slate-400 font-medium">
            Estimated Severity:
          </span>
          <span
            className={`rounded-full border px-3 py-1 text-xs font-bold uppercase tracking-wide ${severityMeta.badge}`}
          >
            {severityMeta.label}
          </span>
        </div>
      </div>

      {/* Metrics Row */}
      <div className="grid gap-4 grid-cols-2 sm:grid-cols-4">
        <div className="rounded-xl border border-slate-100 bg-slate-50 p-3.5">
          <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-400 block">
            AI Provider
          </span>
          <span className="text-sm font-bold text-slate-900 mt-0.5 block truncate">
            {assessment.provider || 'Roboflow'}
          </span>
        </div>

        <div className="rounded-xl border border-slate-100 bg-slate-50 p-3.5">
          <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-400 block">
            Model Name
          </span>
          <span
            className="text-sm font-bold text-slate-900 mt-0.5 block truncate"
            title={assessment.modelName}
          >
            {assessment.modelName || 'car-damage-detect/v1'}
          </span>
        </div>

        <div className="rounded-xl border border-slate-100 bg-slate-50 p-3.5">
          <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-400 block">
            Confidence Score
          </span>
          <span className="text-sm font-bold text-indigo-700 mt-0.5 block">
            {confidenceDisplay}
          </span>
        </div>

        <div className="rounded-xl border border-slate-100 bg-slate-50 p-3.5">
          <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-400 block">
            Evidence Item
          </span>
          <span className="text-sm font-bold text-slate-900 mt-0.5 block truncate">
            #{assessment.evidenceId}
          </span>
        </div>
      </div>

      {/* Human-Readable Findings Summary */}
      {summaryText && (
        <div className="rounded-xl border border-slate-200/80 bg-slate-50/70 p-4 space-y-1.5">
          <span className="text-xs font-bold uppercase tracking-wider text-slate-700 flex items-center gap-1.5">
            <Info className="h-3.5 w-3.5 text-blue-600" />
            <span>Model Findings Summary</span>
          </span>
          <p className="text-xs sm:text-sm text-slate-700 leading-relaxed">
            {summaryText}
          </p>
        </div>
      )}

      {/* Detected Damages Grid */}
      {detectedDamages.length > 0 && (
        <div className="space-y-2">
          <span className="text-xs font-bold uppercase tracking-wider text-slate-700 block">
            Detected Damage Regions ({detectedDamages.length})
          </span>
          <div className="grid gap-2.5 sm:grid-cols-2">
            {detectedDamages.map((dmg, idx) => (
              <div
                key={idx}
                className="flex items-center justify-between rounded-lg border border-slate-200 bg-white px-3.5 py-2.5 text-xs shadow-2xs"
              >
                <div>
                  <span className="font-bold text-slate-900 capitalize">
                    {dmg.category || dmg.description || 'Damage'}
                  </span>
                  {dmg.description && dmg.description !== dmg.category && (
                    <p className="text-[11px] text-slate-500 mt-0.5">
                      {dmg.description}
                    </p>
                  )}
                </div>
                {dmg.confidence != null && (
                  <span className="rounded bg-indigo-50 text-indigo-700 font-mono font-semibold px-2 py-0.5 text-[11px] border border-indigo-100">
                    {(dmg.confidence * 100).toFixed(0)}% conf
                  </span>
                )}
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Detected Components (backward compatibility) */}
      {detectedDamages.length === 0 && detectedComponents.length > 0 && (
        <div className="space-y-2">
          <span className="text-xs font-bold uppercase tracking-wider text-slate-700 block">
            Detected Damaged Components ({detectedComponents.length})
          </span>
          <div className="grid gap-2 sm:grid-cols-2">
            {detectedComponents.map((comp, idx) => (
              <div
                key={idx}
                className="flex items-center justify-between rounded-lg border border-slate-200 bg-white p-3 text-xs"
              >
                <span className="font-semibold text-slate-900 capitalize">
                  {comp.component}
                </span>
                {comp.confidence != null && (
                  <span className="text-indigo-600 font-mono font-medium">
                    {(comp.confidence * 100).toFixed(1)}%
                  </span>
                )}
              </div>
            ))}
          </div>
        </div>
      )}

      {/* Warnings & Heuristics Notice */}
      {warnings.length > 0 && (
        <div className="rounded-xl border border-amber-200 bg-amber-50 p-3.5 space-y-1">
          <span className="text-xs font-bold text-amber-800 flex items-center gap-1.5">
            <AlertTriangle className="h-3.5 w-3.5 text-amber-600" />
            <span>Advisory Warnings</span>
          </span>
          <ul className="list-disc list-inside text-xs text-amber-700 space-y-0.5">
            {warnings.map((w, i) => (
              <li key={i}>{w}</li>
            ))}
          </ul>
        </div>
      )}

      {/* Mandatory Advisory Notice */}
      <div className="flex items-start gap-2.5 rounded-xl border border-blue-100 bg-blue-50/70 p-3.5 text-xs text-blue-900">
        <Shield className="h-4 w-4 text-blue-600 shrink-0 mt-0.5" />
        <p>
          <strong>Advisory Notice:</strong> AI damage estimates and severity
          classifications are computed heuristics to assist the claims review
          process. Final approval, rejection, and settlement amounts remain at
          the sole discretion of the assigned adjuster.
        </p>
      </div>

      {/* Raw Findings JSON Viewer (Toggle) */}
      {assessment.findingsJson && (
        <div className="border-t border-slate-100 pt-3">
          <button
            type="button"
            onClick={() => setShowRawJson(!showRawJson)}
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-slate-500 hover:text-slate-900 transition"
          >
            {showRawJson ? (
              <ChevronUp className="h-3.5 w-3.5" />
            ) : (
              <ChevronDown className="h-3.5 w-3.5" />
            )}
            <span>
              {showRawJson
                ? 'Hide Raw JSON Findings'
                : 'Inspect Raw AI Output (JSON)'}
            </span>
          </button>

          {showRawJson && (
            <pre className="mt-3 overflow-x-auto rounded-xl bg-slate-900 p-4 text-[11px] font-mono text-emerald-400 max-h-72">
              {typeof assessment.findingsJson === 'string'
                ? JSON.stringify(
                    findings || assessment.findingsJson,
                    null,
                    2
                  )
                : JSON.stringify(assessment.findingsJson, null, 2)}
            </pre>
          )}
        </div>
      )}
    </div>
  );
}



// ---------------------------------------------------------------------------
// Modal Component: Create Investigation Activity (Stage 5H)
// ---------------------------------------------------------------------------

/**
 * Modal dialog for creating an investigation activity/task for a claim.
 * Aligns with CreateClaimActivityRequestDto fields:
 * - assignedUserId (number, required, positive - active adjuster)
 * - activityType (string, required, not blank)
 * - description (string, optional)
 * - dueAt (LocalDateTime ISO string, optional)
 */
function CreateActivityModal({
  isOpen,
  onClose,
  onSubmit,
  submitting,
  claim,
  user,
}) {
  const [activityType, setActivityType] = useState('VEHICLE_INSPECTION');
  const [customType, setCustomType] = useState('');
  const [description, setDescription] = useState('');
  const [dueAt, setDueAt] = useState('');
  const [validationError, setValidationError] = useState('');

  if (!isOpen || !claim) return null;

  const assignedUserId = claim?.assignedAdjusterId || user?.userId;

  const handleSubmit = async (e) => {
    e.preventDefault();
    setValidationError('');

    const resolvedType =
      activityType === 'OTHER'
        ? (customType.trim() || 'OTHER')
        : activityType;

    if (!resolvedType || !resolvedType.trim()) {
      setValidationError('Activity type is required.');
      return;
    }

    if (!assignedUserId || Number(assignedUserId) <= 0) {
      setValidationError('No valid adjuster ID available for activity assignment.');
      return;
    }

    let formattedDueAt = null;
    if (dueAt && dueAt.trim()) {
      formattedDueAt = dueAt.trim().length === 16 ? `${dueAt.trim()}:00` : dueAt.trim();
    }

    const payload = {
      assignedUserId: Number(assignedUserId),
      activityType: resolvedType.trim().toUpperCase().replace(/\s+/g, '_'),
      description: description.trim() || null,
      dueAt: formattedDueAt,
    };

    const success = await onSubmit(payload);
    if (success) {
      setActivityType('VEHICLE_INSPECTION');
      setCustomType('');
      setDescription('');
      setDueAt('');
      setValidationError('');
    }
  };

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="create-activity-modal-title"
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 backdrop-blur-xs p-4 overflow-y-auto"
    >
      <div className="relative w-full max-w-lg rounded-2xl border border-slate-200 bg-white p-6 shadow-2xl space-y-5">
        {/* Header */}
        <div className="flex items-start justify-between gap-3 border-b border-slate-100 pb-4">
          <div className="flex items-center gap-3">
            <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-purple-50 text-purple-700 border border-purple-200/60">
              <Activity className="h-6 w-6" />
            </div>
            <div>
              <h3 id="create-activity-modal-title" className="text-base font-bold text-slate-900">
                Create Investigation Activity
              </h3>
              <p className="text-xs text-slate-500">
                Schedule an investigation task for Claim #{claim.claimNumber}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-600 transition disabled:opacity-50"
            aria-label="Close dialog"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Form */}
        <form onSubmit={handleSubmit} className="space-y-4">
          {validationError && (
            <div className="flex items-center gap-2 rounded-xl border border-red-200 bg-red-50 p-3 text-xs text-red-700">
              <AlertCircle className="h-4 w-4 shrink-0 text-red-600" />
              <span>{validationError}</span>
            </div>
          )}

          {/* Activity Type Selection */}
          <div className="space-y-1.5">
            <label htmlFor="activity-type-select" className="block text-xs font-semibold text-slate-700">
              Activity Type <span className="text-red-500">*</span>
            </label>
            <select
              id="activity-type-select"
              value={activityType}
              onChange={(e) => setActivityType(e.target.value)}
              disabled={submitting}
              className="w-full rounded-xl border border-slate-300 bg-white p-2.5 text-xs text-slate-900 focus:border-purple-600 focus:outline-none focus:ring-4 focus:ring-purple-100 disabled:bg-slate-100"
            >
              {Object.values(ACTIVITY_TYPES).map((type) => (
                <option key={type.id} value={type.id}>
                  {type.label}
                </option>
              ))}
            </select>
            {ACTIVITY_TYPES[activityType]?.description && (
              <p className="text-[11px] text-slate-500 italic">
                {ACTIVITY_TYPES[activityType].description}
              </p>
            )}
          </div>

          {/* Custom Type Input if 'OTHER' */}
          {activityType === 'OTHER' && (
            <div className="space-y-1.5">
              <label htmlFor="custom-activity-type" className="block text-xs font-semibold text-slate-700">
                Custom Activity Name <span className="text-red-500">*</span>
              </label>
              <input
                id="custom-activity-type"
                type="text"
                value={customType}
                onChange={(e) => setCustomType(e.target.value)}
                disabled={submitting}
                placeholder="e.g. FORENSIC_ACCIDENT_RECONSTRUCTION"
                className="w-full rounded-xl border border-slate-300 p-2.5 text-xs text-slate-900 focus:border-purple-600 focus:outline-none focus:ring-4 focus:ring-purple-100 disabled:bg-slate-100"
              />
            </div>
          )}

          {/* Description */}
          <div className="space-y-1.5">
            <label htmlFor="activity-description" className="block text-xs font-semibold text-slate-700">
              Task Description / Scope
            </label>
            <textarea
              id="activity-description"
              rows={3}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              disabled={submitting}
              placeholder="Provide specific instructions or investigation scope (e.g. inspect front bumper brackets at Apex Auto Garage)..."
              className="w-full rounded-xl border border-slate-300 p-3 text-xs text-slate-900 placeholder:text-slate-400 focus:border-purple-600 focus:outline-none focus:ring-4 focus:ring-purple-100 disabled:bg-slate-100"
            />
          </div>

          {/* Due Date & Time */}
          <div className="space-y-1.5">
            <label htmlFor="activity-due-at" className="block text-xs font-semibold text-slate-700">
              Due Date &amp; Time (Optional)
            </label>
            <input
              id="activity-due-at"
              type="datetime-local"
              value={dueAt}
              onChange={(e) => setDueAt(e.target.value)}
              disabled={submitting}
              className="w-full rounded-xl border border-slate-300 p-2.5 text-xs text-slate-900 focus:border-purple-600 focus:outline-none focus:ring-4 focus:ring-purple-100 disabled:bg-slate-100"
            />
            <p className="text-[11px] text-slate-400">
              Sets target deadline for completing this investigation task.
            </p>
          </div>

          {/* Assigned Adjuster Read-only Info */}
          <div className="rounded-xl border border-slate-100 bg-slate-50 p-3 text-xs text-slate-600 flex items-center justify-between">
            <span className="text-[11px] font-medium text-slate-500">Assigned Adjuster:</span>
            <span className="font-semibold text-slate-800">
              Adjuster #{assignedUserId || 'Unassigned'}
            </span>
          </div>

          {/* Action Buttons */}
          <div className="flex items-center justify-end gap-3 border-t border-slate-100 pt-4">
            <button
              type="button"
              onClick={onClose}
              disabled={submitting}
              className="rounded-xl border border-slate-200 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition disabled:opacity-50"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={submitting}
              className="inline-flex items-center gap-1.5 rounded-xl bg-purple-600 hover:bg-purple-700 text-white px-4 py-2 text-xs font-semibold shadow-sm transition disabled:opacity-50"
            >
              {submitting ? (
                <>
                  <Loader2 className="h-3.5 w-3.5 animate-spin" />
                  <span>Creating Activity…</span>
                </>
              ) : (
                <>
                  <Plus className="h-3.5 w-3.5" />
                  <span>Create Activity</span>
                </>
              )}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}



// ---------------------------------------------------------------------------
// Section Component: Activities & Investigation (Section F / Stage 5H)
// ---------------------------------------------------------------------------

/**
 * Functional investigation task management system for Stage 5H:
 * - Activity Dashboard (Total, Pending, In Progress, Completed, Cancelled)
 * - Create Activity form trigger
 * - Filterable Activity List
 * - Status transitions (PENDING -> IN_PROGRESS / CANCELLED, IN_PROGRESS -> COMPLETED / CANCELLED)
 * - Overdue task alerts
 * - Full audit history preservation
 */
function ActivitiesSection({
  claim,
  activities,
  loading: activitiesLoading,
  user,
  onRefresh,
  onOpenCreateModal,
  onUpdateStatus,
  actionLoadingId,
  feedbackSuccess,
  feedbackError,
  onClearFeedback,
}) {
  const [statusFilter, setStatusFilter] = useState('ALL');

  // Adjuster assignment check
  const isAssignedAdjuster =
    user?.role === 'ADMIN' ||
    (user?.role === 'ADJUSTER' &&
      claim?.assignedAdjusterId != null &&
      Number(claim?.assignedAdjusterId) === Number(user?.userId));

  // Activity counts computed from actual records
  const totalCount = activities.length;
  const pendingCount = activities.filter((a) => (a.status || '').toUpperCase() === 'PENDING').length;
  const inProgressCount = activities.filter((a) => (a.status || '').toUpperCase() === 'IN_PROGRESS').length;
  const completedCount = activities.filter((a) => (a.status || '').toUpperCase() === 'COMPLETED').length;
  const cancelledCount = activities.filter((a) => (a.status || '').toUpperCase() === 'CANCELLED').length;

  const filteredActivities = activities.filter((a) => {
    if (statusFilter === 'ALL') return true;
    return (a.status || '').toUpperCase() === statusFilter;
  });

  const [now] = useState(() => Date.now());

  const handleCancelTask = (act) => {
    if (!window.confirm(`Are you sure you want to cancel activity #${act.id} ("${(act.activityType || '').replace(/_/g, ' ')}")? Cancelled tasks cannot be reopened.`)) {
      return;
    }
    onUpdateStatus(act.id, 'CANCELLED');
  };

  const isOverdue = (dueAt, status) => {
    if (!dueAt) return false;
    const s = (status || '').toUpperCase();
    if (s === 'COMPLETED' || s === 'CANCELLED') return false;
    return new Date(dueAt).getTime() < now;
  };

  return (
    <div className="rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm sm:p-8 space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 border-b border-slate-100 pb-4">
        <div className="flex items-center gap-3">
          <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-purple-50 text-purple-700 border border-purple-200/60">
            <Activity className="h-6 w-6" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h2 className="text-base font-bold text-slate-900">
                Activities &amp; Investigation
              </h2>
              <span className="rounded-full bg-purple-100 px-2.5 py-0.5 text-xs font-semibold text-purple-800">
                {totalCount} {totalCount === 1 ? 'task' : 'tasks'}
              </span>
            </div>
            <p className="text-xs text-slate-500">
              Assign, track and manage claim investigation tasks, field surveys and verification actions.
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={onRefresh}
            className="inline-flex items-center gap-1.5 rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition"
            title="Refresh activities list"
          >
            <RotateCw className={`h-3.5 w-3.5 ${activitiesLoading ? 'animate-spin text-purple-600' : ''}`} />
            <span>Refresh</span>
          </button>

          <button
            type="button"
            onClick={onOpenCreateModal}
            disabled={!isAssignedAdjuster}
            className="inline-flex items-center gap-1.5 rounded-xl bg-purple-600 hover:bg-purple-700 text-white px-3.5 py-2 text-xs font-semibold shadow-sm transition disabled:opacity-50"
            title={isAssignedAdjuster ? 'Create a new investigation activity' : 'Only assigned adjusters can create activities'}
          >
            <Plus className="h-3.5 w-3.5" />
            <span>Create Activity</span>
          </button>
        </div>
      </div>

      {/* Feedback Alerts */}
      {feedbackSuccess && (
        <div className="flex items-start justify-between gap-3 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-xs text-emerald-800">
          <div className="flex items-start gap-2.5">
            <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />
            <div>
              <p className="font-bold">Investigation Task Updated</p>
              <p className="mt-0.5">{feedbackSuccess}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClearFeedback}
            className="text-emerald-700 hover:text-emerald-900"
            aria-label="Dismiss alert"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {feedbackError && (
        <div className="flex items-start justify-between gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-800">
          <div className="flex items-start gap-2.5">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-red-600" />
            <div>
              <p className="font-bold">Activity Action Failed</p>
              <p className="mt-0.5">{feedbackError}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClearFeedback}
            className="text-red-700 hover:text-red-900"
            aria-label="Dismiss alert"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {/* Feature A: Activity Dashboard Metrics (5 Cards) */}
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-5">
        <div className="rounded-xl border border-slate-200 bg-slate-50/70 p-3.5">
          <div className="flex items-center justify-between">
            <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-500">
              Total Tasks
            </span>
            <Activity className="h-4 w-4 text-purple-600" />
          </div>
          <span className="mt-1 block text-2xl font-bold text-slate-900">
            {activitiesLoading ? '—' : totalCount}
          </span>
        </div>

        <div className="rounded-xl border border-amber-200/70 bg-amber-50/40 p-3.5">
          <div className="flex items-center justify-between">
            <span className="text-[10px] font-semibold uppercase tracking-wider text-amber-700">
              Pending
            </span>
            <Clock className="h-4 w-4 text-amber-600" />
          </div>
          <span className="mt-1 block text-2xl font-bold text-amber-900">
            {activitiesLoading ? '—' : pendingCount}
          </span>
        </div>

        <div className="rounded-xl border border-blue-200/70 bg-blue-50/40 p-3.5">
          <div className="flex items-center justify-between">
            <span className="text-[10px] font-semibold uppercase tracking-wider text-blue-700">
              In Progress
            </span>
            <Play className="h-4 w-4 text-blue-600" />
          </div>
          <span className="mt-1 block text-2xl font-bold text-blue-900">
            {activitiesLoading ? '—' : inProgressCount}
          </span>
        </div>

        <div className="rounded-xl border border-emerald-200/70 bg-emerald-50/40 p-3.5">
          <div className="flex items-center justify-between">
            <span className="text-[10px] font-semibold uppercase tracking-wider text-emerald-700">
              Completed
            </span>
            <CheckCircle2 className="h-4 w-4 text-emerald-600" />
          </div>
          <span className="mt-1 block text-2xl font-bold text-emerald-900">
            {activitiesLoading ? '—' : completedCount}
          </span>
        </div>

        <div className="col-span-2 sm:col-span-1 rounded-xl border border-slate-200 bg-slate-50/40 p-3.5">
          <div className="flex items-center justify-between">
            <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-500">
              Cancelled
            </span>
            <XCircle className="h-4 w-4 text-slate-400" />
          </div>
          <span className="mt-1 block text-2xl font-bold text-slate-600">
            {activitiesLoading ? '—' : cancelledCount}
          </span>
        </div>
      </div>

      {/* Filter Bar */}
      <div className="flex flex-wrap items-center justify-between gap-3 border-t border-slate-100 pt-4">
        <div className="flex flex-wrap items-center gap-1.5 text-xs">
          <span className="text-slate-400 font-medium mr-1 flex items-center gap-1">
            <Filter className="h-3.5 w-3.5" />
            Filter:
          </span>
          {[
            { id: 'ALL', label: 'All Tasks', count: totalCount },
            { id: 'PENDING', label: 'Pending', count: pendingCount },
            { id: 'IN_PROGRESS', label: 'In Progress', count: inProgressCount },
            { id: 'COMPLETED', label: 'Completed', count: completedCount },
            { id: 'CANCELLED', label: 'Cancelled', count: cancelledCount },
          ].map((tab) => (
            <button
              key={tab.id}
              type="button"
              onClick={() => setStatusFilter(tab.id)}
              className={`rounded-lg px-2.5 py-1 text-xs font-semibold transition ${
                statusFilter === tab.id
                  ? 'bg-purple-100 text-purple-800'
                  : 'bg-slate-100 text-slate-600 hover:bg-slate-200'
              }`}
            >
              {tab.label} ({tab.count})
            </button>
          ))}
        </div>

        <span className="text-xs text-slate-400">
          Showing {filteredActivities.length} of {totalCount} activities
        </span>
      </div>

      {/* Activities Table / Empty State */}
      {activitiesLoading ? (
        <div className="space-y-3">
          {[1, 2, 3].map((i) => (
            <div key={i} className="h-16 animate-pulse rounded-xl bg-slate-100" />
          ))}
        </div>
      ) : activities.length === 0 ? (
        <div className="rounded-xl border border-dashed border-slate-200 bg-slate-50 p-8 text-center space-y-3">
          <div className="mx-auto flex h-10 w-10 items-center justify-center rounded-xl bg-purple-50 text-purple-600">
            <Activity className="h-5 w-5" />
          </div>
          <h3 className="text-sm font-bold text-slate-900">No Investigation Activities Recorded</h3>
          <p className="text-xs text-slate-500 max-w-md mx-auto">
            Schedule vehicle inspections, witness interviews, garage audit visits, or police report checks to build the claim investigation dossier.
          </p>
          {isAssignedAdjuster && (
            <button
              type="button"
              onClick={onOpenCreateModal}
              className="inline-flex items-center gap-1.5 rounded-xl bg-purple-600 hover:bg-purple-700 text-white px-3.5 py-2 text-xs font-semibold shadow-sm transition"
            >
              <Plus className="h-3.5 w-3.5" />
              <span>Create First Activity</span>
            </button>
          )}
        </div>
      ) : filteredActivities.length === 0 ? (
        <div className="rounded-xl border border-dashed border-slate-200 bg-slate-50 p-6 text-center text-xs text-slate-500">
          No activities match the selected status filter &quot;{statusFilter}&quot;.
        </div>
      ) : (
        <div className="overflow-x-auto rounded-xl border border-slate-200 bg-white">
          <table className="w-full text-left text-xs">
            <thead className="bg-slate-50 text-[10px] font-semibold uppercase tracking-wider text-slate-500 border-b border-slate-200">
              <tr>
                <th className="py-3 px-3.5">ID / Task Details</th>
                <th className="py-3 px-3">Type</th>
                <th className="py-3 px-3">Status</th>
                <th className="py-3 px-3">Assigned User</th>
                <th className="py-3 px-3">Due Date</th>
                <th className="py-3 px-3">Created / Completed</th>
                <th className="py-3 px-3.5 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 text-slate-700">
              {filteredActivities.map((act) => {
                const status = (act.status || '').toUpperCase();
                const statusMeta = ACTIVITY_STATUS_META[status] || {
                  label: status,
                  badge: 'bg-slate-100 text-slate-700 border-slate-200',
                  dot: 'bg-slate-400',
                };

                const typeMeta = ACTIVITY_TYPES[act.activityType];
                const typeLabel = typeMeta ? typeMeta.label : (act.activityType || '—').replace(/_/g, ' ');
                const overdue = isOverdue(act.dueAt, act.status);
                const isUpdating = actionLoadingId === act.id;

                return (
                  <tr key={act.id} className="hover:bg-slate-50/80 transition">
                    {/* Task Description & ID */}
                    <td className="py-3 px-3.5 max-w-xs">
                      <div className="space-y-0.5">
                        <span className="font-mono text-[10px] text-purple-700 font-bold block">
                          Activity #{act.id}
                        </span>
                        <p className="font-medium text-slate-900 leading-snug line-clamp-2">
                          {act.description || <span className="italic text-slate-400">No task description</span>}
                        </p>
                      </div>
                    </td>

                    {/* Activity Type */}
                    <td className="py-3 px-3">
                      <span className="inline-block rounded-md bg-purple-50 text-purple-800 border border-purple-200/60 px-2 py-0.5 text-[10px] font-semibold">
                        {typeLabel}
                      </span>
                    </td>

                    {/* Status Badge */}
                    <td className="py-3 px-3 whitespace-nowrap">
                      <span
                        className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-[10px] font-bold uppercase tracking-wider ${statusMeta.badge}`}
                      >
                        <span className={`h-1.5 w-1.5 rounded-full ${statusMeta.dot}`} />
                        <span>{statusMeta.label}</span>
                      </span>
                    </td>

                    {/* Assigned User */}
                    <td className="py-3 px-3 whitespace-nowrap">
                      <div className="flex items-center gap-1.5 text-slate-700">
                        <User className="h-3.5 w-3.5 text-slate-400" />
                        <span className="font-medium text-[11px]">
                          Adjuster #{act.assignedUserId}
                        </span>
                      </div>
                    </td>

                    {/* Due Date */}
                    <td className="py-3 px-3 whitespace-nowrap">
                      {act.dueAt ? (
                        <div className="space-y-0.5">
                          <span className={`text-[11px] font-medium block ${overdue ? 'text-red-700 font-bold' : 'text-slate-700'}`}>
                            {formatDateTime(act.dueAt)}
                          </span>
                          {overdue && (
                            <span className="inline-block rounded bg-red-100 text-red-800 px-1.5 py-0.2 text-[9px] font-bold uppercase tracking-wider">
                              Overdue
                            </span>
                          )}
                        </div>
                      ) : (
                        <span className="text-slate-400 text-[11px]">No deadline</span>
                      )}
                    </td>

                    {/* Created / Completed Date */}
                    <td className="py-3 px-3 whitespace-nowrap text-[11px] text-slate-500">
                      <div>Created: {formatDate(act.createdAt)}</div>
                      {act.completedAt && (
                        <div className="text-emerald-700 font-medium">
                          Done: {formatDate(act.completedAt)}
                        </div>
                      )}
                    </td>

                    {/* Actions Column (Allowed Transitions) */}
                    <td className="py-3 px-3.5 text-right whitespace-nowrap">
                      {isUpdating ? (
                        <span className="inline-flex items-center gap-1 text-[11px] text-purple-600 font-medium">
                          <Loader2 className="h-3.5 w-3.5 animate-spin" />
                          <span>Updating…</span>
                        </span>
                      ) : (
                        <div className="flex items-center justify-end gap-1.5">
                          {/* Transitions from PENDING: -> IN_PROGRESS or CANCELLED */}
                          {status === 'PENDING' && (
                            <>
                              <button
                                type="button"
                                onClick={() => onUpdateStatus(act.id, 'IN_PROGRESS')}
                                disabled={!isAssignedAdjuster}
                                className="inline-flex items-center gap-1 rounded-lg bg-blue-50 hover:bg-blue-600 text-blue-700 hover:text-white border border-blue-200 px-2 py-1 text-[11px] font-semibold transition disabled:opacity-50"
                                title={isAssignedAdjuster ? 'Mark task as In Progress' : 'Assignment required'}
                              >
                                <Play className="h-3 w-3" />
                                <span>Start</span>
                              </button>
                              <button
                                type="button"
                                onClick={() => handleCancelTask(act)}
                                disabled={!isAssignedAdjuster}
                                className="inline-flex items-center gap-1 rounded-lg border border-slate-200 hover:border-red-300 bg-white hover:bg-red-50 text-slate-500 hover:text-red-700 px-2 py-1 text-[11px] font-medium transition disabled:opacity-50"
                                title={isAssignedAdjuster ? 'Cancel this task' : 'Assignment required'}
                              >
                                <XCircle className="h-3 w-3" />
                                <span>Cancel</span>
                              </button>
                            </>
                          )}

                          {/* Transitions from IN_PROGRESS: -> COMPLETED or CANCELLED */}
                          {status === 'IN_PROGRESS' && (
                            <>
                              <button
                                type="button"
                                onClick={() => onUpdateStatus(act.id, 'COMPLETED')}
                                disabled={!isAssignedAdjuster}
                                className="inline-flex items-center gap-1 rounded-lg bg-emerald-600 hover:bg-emerald-700 text-white px-2.5 py-1 text-[11px] font-semibold shadow-2xs transition disabled:opacity-50"
                                title={isAssignedAdjuster ? 'Mark task as Completed' : 'Assignment required'}
                              >
                                <CheckCircle2 className="h-3 w-3" />
                                <span>Complete</span>
                              </button>
                              <button
                                type="button"
                                onClick={() => handleCancelTask(act)}
                                disabled={!isAssignedAdjuster}
                                className="inline-flex items-center gap-1 rounded-lg border border-slate-200 hover:border-red-300 bg-white hover:bg-red-50 text-slate-500 hover:text-red-700 px-2 py-1 text-[11px] font-medium transition disabled:opacity-50"
                                title={isAssignedAdjuster ? 'Cancel this task' : 'Assignment required'}
                              >
                                <XCircle className="h-3 w-3" />
                                <span>Cancel</span>
                              </button>
                            </>
                          )}

                          {/* Terminal Statuses */}
                          {status === 'COMPLETED' && (
                            <span className="inline-flex items-center gap-1 text-[11px] font-semibold text-emerald-700">
                              <CheckCircle2 className="h-3.5 w-3.5" />
                              <span>Finished</span>
                            </span>
                          )}

                          {status === 'CANCELLED' && (
                            <span className="text-[11px] font-medium text-slate-400">
                              Cancelled
                            </span>
                          )}
                        </div>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}



// ---------------------------------------------------------------------------
// Modal Component: Claim Decision Confirmation Dialog (Stage 5G)
// ---------------------------------------------------------------------------

/**
 * Accessible confirmation dialog for Approving or Rejecting a claim.
 * Prompts for mandatory reason/justification per CreateClaimDecisionRequestDto.
 */
function DecisionConfirmationModal({
  isOpen,
  decisionType,
  claim,
  reason,
  setReason,
  validationError,
  submitting,
  onConfirm,
  onClose,
}) {
  if (!isOpen || !claim) return null;

  const isApprove = decisionType === 'APPROVED';

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="decision-modal-title"
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 backdrop-blur-xs p-4 overflow-y-auto"
    >
      <div className="relative w-full max-w-lg rounded-2xl border border-slate-200 bg-white p-6 shadow-2xl space-y-5">
        {/* Header with Close */}
        <div className="flex items-start justify-between gap-3 border-b border-slate-100 pb-4">
          <div className="flex items-center gap-3">
            <div
              className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-xl border ${
                isApprove
                  ? 'bg-emerald-50 text-emerald-600 border-emerald-200'
                  : 'bg-red-50 text-red-600 border-red-200'
              }`}
            >
              {isApprove ? (
                <CheckCircle2 className="h-6 w-6" />
              ) : (
                <XCircle className="h-6 w-6" />
              )}
            </div>
            <div>
              <h3
                id="decision-modal-title"
                className="text-base font-bold text-slate-900"
              >
                {isApprove ? 'Confirm Claim Approval' : 'Confirm Claim Rejection'}
              </h3>
              <p className="text-xs text-slate-500">
                Official determination for Claim #{claim.claimNumber}
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-600 transition disabled:opacity-50"
            aria-label="Close dialog"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Claim Snapshot Pill */}
        <div className="grid grid-cols-3 gap-2 rounded-xl border border-slate-100 bg-slate-50 p-3 text-xs">
          <div>
            <span className="text-[10px] uppercase font-semibold text-slate-400 block">
              Claim Number
            </span>
            <span className="font-mono font-bold text-slate-800 truncate block">
              {claim.claimNumber}
            </span>
          </div>
          <div>
            <span className="text-[10px] uppercase font-semibold text-slate-400 block">
              Reported Loss
            </span>
            <span className="font-bold text-slate-900 block">
              {formatCurrency(claim.reportedLoss)}
            </span>
          </div>
          <div>
            <span className="text-[10px] uppercase font-semibold text-slate-400 block">
              Current Status
            </span>
            <span className="font-medium text-slate-700 uppercase block truncate">
              {(claim.status || '—').replace(/_/g, ' ')}
            </span>
          </div>
        </div>

        {/* Advisory / Warning Notice */}
        <div
          className={`flex items-start gap-2.5 rounded-xl border p-3.5 text-xs ${
            isApprove
              ? 'border-emerald-200 bg-emerald-50/70 text-emerald-900'
              : 'border-red-200 bg-red-50/70 text-red-900'
          }`}
        >
          {isApprove ? (
            <CheckCircle2 className="h-4 w-4 text-emerald-600 shrink-0 mt-0.5" />
          ) : (
            <AlertTriangle className="h-4 w-4 text-red-600 shrink-0 mt-0.5" />
          )}
          <p className="leading-relaxed">
            {isApprove
              ? 'Approving this claim validates that the damages are substantiated by submitted evidence and fall within active coverage terms. Claim status will transition to APPROVED and become eligible for settlement.'
              : 'Rejecting this claim indicates that the reported loss is not covered, falls under policy exclusions, or lacks sufficient supporting evidence. Claim status will transition to REJECTED and be closed from settlement.'}
          </p>
        </div>

        {/* Justification Textarea */}
        <div className="space-y-1.5">
          <label
            htmlFor="decision-reason-input"
            className="block text-xs font-semibold text-slate-700"
          >
            Decision Reason / Justification <span className="text-red-500">*</span>
          </label>
          <textarea
            id="decision-reason-input"
            rows={4}
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            disabled={submitting}
            placeholder={
              isApprove
                ? 'Specify justification for approval (e.g., vehicle inspection completed, AI damage assessment verified, damage matches FNOL incident details)...'
                : 'Specify reason for rejection (e.g., pre-existing damage, loss excluded under Section 4.2 of policy, insufficient police documentation)...'
            }
            className="w-full rounded-xl border border-slate-300 p-3 text-xs text-slate-900 placeholder:text-slate-400 focus:border-indigo-600 focus:outline-none focus:ring-4 focus:ring-indigo-100 disabled:bg-slate-100 disabled:opacity-60"
          />
          {validationError && (
            <p className="flex items-center gap-1 text-xs text-red-600">
              <AlertCircle className="h-3.5 w-3.5 shrink-0" />
              <span>{validationError}</span>
            </p>
          )}
          <p className="text-[11px] text-slate-400">
            This justification will be permanently recorded in the claim decision audit log.
          </p>
        </div>

        {/* Action Buttons */}
        <div className="flex items-center justify-end gap-3 border-t border-slate-100 pt-4">
          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            className="rounded-xl border border-slate-200 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition disabled:opacity-50"
          >
            Cancel
          </button>

          <button
            type="button"
            onClick={onConfirm}
            disabled={submitting}
            className={`inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white shadow-sm transition disabled:opacity-50 ${
              isApprove
                ? 'bg-emerald-600 hover:bg-emerald-700'
                : 'bg-red-600 hover:bg-red-700'
            }`}
          >
            {submitting ? (
              <>
                <Loader2 className="h-3.5 w-3.5 animate-spin" />
                <span>Recording Decision…</span>
              </>
            ) : isApprove ? (
              <>
                <CheckCircle2 className="h-3.5 w-3.5" />
                <span>Confirm &amp; Approve Claim</span>
              </>
            ) : (
              <>
                <XCircle className="h-3.5 w-3.5" />
                <span>Confirm &amp; Reject Claim</span>
              </>
            )}
          </button>
        </div>
      </div>
    </div>
  );
}



// ---------------------------------------------------------------------------
// Section Component: Claim Decision & Adjudication (Stage 5G)
// ---------------------------------------------------------------------------

/**
 * Comprehensive Claim Decision section for Stage 5G.
 *
 * Implements:
 * - Status transition checks (UNDER_REVIEW / INVESTIGATION required)
 * - Move to UNDER_REVIEW quick action if in FNOL_RECEIVED
 * - Approval action card with modal confirmation
 * - Rejection action card with modal confirmation
 * - Duplicate submission prevention
 * - Decision History listing with metadata
 */
function ClaimDecisionSection({
  claim,
  decisions,
  decisionsLoading,
  user,
  onOpenModal,
  onStartReview,
  statusUpdating,
  decisionSuccess,
  decisionError,
  onClearFeedback,
  onRefresh,
}) {
  const currentStatus = (claim?.status || '').toUpperCase();
  const hasFinalDecision =
    ['APPROVED', 'REJECTED', 'SETTLEMENT_PENDING', 'SETTLED', 'CLOSED'].includes(
      currentStatus
    ) || decisions.length > 0;

  const isEligibleForDecision =
    ['UNDER_REVIEW', 'INVESTIGATION'].includes(currentStatus) && !hasFinalDecision;

  const isFnol = currentStatus === 'FNOL_RECEIVED';

  // Assignment check: Adjuster must match assignedAdjusterId, or user must be ADMIN
  const isAssignedAdjuster =
    user?.role === 'ADMIN' ||
    (user?.role === 'ADJUSTER' &&
      claim?.assignedAdjusterId != null &&
      Number(claim?.assignedAdjusterId) === Number(user?.userId));

  return (
    <div className="rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm sm:p-8 space-y-6">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 border-b border-slate-100 pb-4">
        <div className="flex items-center gap-3">
          <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-amber-50 text-amber-700 border border-amber-200/60">
            <Scale className="h-6 w-6" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h2 className="text-base font-bold text-slate-900">
                Claim Determination &amp; Adjudication
              </h2>
            </div>
            <p className="text-xs text-slate-500">
              Record official approval or rejection based on evidence, policy terms, and AI advisory results.
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={onRefresh}
          className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition"
        >
          <RotateCw className="h-3.5 w-3.5" />
          <span>Refresh Decisions</span>
        </button>
      </div>

      {/* Global Decision Feedback Alerts */}
      {decisionSuccess && (
        <div className="flex items-start justify-between gap-3 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-xs text-emerald-800">
          <div className="flex items-start gap-2.5">
            <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />
            <div>
              <p className="font-bold">Decision Recorded Successfully</p>
              <p className="mt-0.5">{decisionSuccess}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClearFeedback}
            className="text-emerald-700 hover:text-emerald-900"
            aria-label="Dismiss alert"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {decisionError && (
        <div className="flex items-start justify-between gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-800">
          <div className="flex items-start gap-2.5">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-red-600" />
            <div>
              <p className="font-bold">Decision Operation Failed</p>
              <p className="mt-0.5">{decisionError}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClearFeedback}
            className="text-red-700 hover:text-red-900"
            aria-label="Dismiss alert"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {/* Adjuster Assignment Restriction Warning */}
      {!isAssignedAdjuster && (
        <div className="flex items-start gap-2.5 rounded-xl border border-amber-200 bg-amber-50 p-4 text-xs text-amber-800">
          <Lock className="mt-0.5 h-4 w-4 shrink-0 text-amber-600" />
          <div className="flex-1">
            <p className="font-bold">Adjudication Access Restricted</p>
            <p className="mt-0.5">
              You are signed in as <strong>{user?.email}</strong>,
              but this claim is assigned to Adjuster #{claim?.assignedAdjusterId || 'Unassigned'}.
              Underwriting rules permit only the assigned adjuster or an administrator to record decisions.
            </p>
          </div>
        </div>
      )}

      {/* Case 1: Final Decision Already Recorded */}
      {hasFinalDecision && (
        <div className="rounded-xl border border-slate-200 bg-slate-50 p-5 space-y-2">
          <div className="flex items-center gap-2">
            <span
              className={`rounded-full border px-3 py-1 text-xs font-bold uppercase tracking-wider ${getClaimStatusBadge(
                claim.status
              )}`}
            >
              Final Status: {(claim.status || '').replace(/_/g, ' ')}
            </span>
            <span className="text-xs font-medium text-slate-500">
              Conclusive determination reached
            </span>
          </div>
          <p className="text-xs text-slate-600 leading-relaxed">
            A final decision has already been recorded for this claim. Under insurance governance,
            claims that have reached an approved or rejected outcome cannot receive secondary decision determinations.
          </p>
        </div>
      )}

      {/* Case 2: Claim is in FNOL_RECEIVED — Needs Transition to UNDER_REVIEW */}
      {isFnol && (
        <div className="rounded-xl border border-blue-200 bg-blue-50/70 p-5 space-y-3">
          <div className="flex items-start gap-2.5 text-xs text-blue-900">
            <Info className="h-4 w-4 text-blue-600 shrink-0 mt-0.5" />
            <div className="flex-1">
              <p className="font-bold">Lifecycle Requirement: Initiate Review</p>
              <p className="mt-0.5 leading-relaxed">
                This claim is currently in <strong>FNOL_RECEIVED</strong> status. The claim must
                be placed into <strong>UNDER_REVIEW</strong> before an official decision can be recorded.
              </p>
            </div>
          </div>

          <div className="pt-1">
            <button
              type="button"
              onClick={onStartReview}
              disabled={statusUpdating || !isAssignedAdjuster}
              className="inline-flex items-center gap-2 rounded-xl bg-blue-600 hover:bg-blue-700 text-white px-4 py-2 text-xs font-semibold shadow-sm transition disabled:opacity-50"
            >
              {statusUpdating ? (
                <>
                  <Loader2 className="h-3.5 w-3.5 animate-spin" />
                  <span>Updating Status…</span>
                </>
              ) : (
                <>
                  <Play className="h-3.5 w-3.5" />
                  <span>Begin Review (Move to UNDER_REVIEW)</span>
                </>
              )}
            </button>
          </div>
        </div>
      )}

      {/* Case 3: Claim Eligible for Decision (UNDER_REVIEW or INVESTIGATION) */}
      {isEligibleForDecision && (
        <div className="grid gap-4 md:grid-cols-2">
          {/* Approve Action Card */}
          <div className="flex flex-col justify-between rounded-xl border border-emerald-200 bg-emerald-50/40 p-5 shadow-2xs space-y-4">
            <div className="space-y-2">
              <div className="flex items-center gap-2">
                <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-emerald-100 text-emerald-700">
                  <CheckCircle2 className="h-5 w-5" />
                </div>
                <h3 className="text-sm font-bold text-emerald-950">
                  Approve Insurance Claim
                </h3>
              </div>
              <p className="text-xs text-slate-600 leading-relaxed">
                Authorize this claim for settlement payout following successful damage inspection and coverage validation.
                Transitions status to <strong>APPROVED</strong>.
              </p>
            </div>

            <button
              type="button"
              onClick={() => onOpenModal('APPROVED')}
              disabled={!isAssignedAdjuster}
              className="inline-flex items-center justify-center gap-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white px-4 py-2.5 text-xs font-semibold shadow-sm transition disabled:opacity-50"
            >
              <CheckCircle2 className="h-4 w-4" />
              <span>Approve Claim…</span>
            </button>
          </div>

          {/* Reject Action Card */}
          <div className="flex flex-col justify-between rounded-xl border border-red-200 bg-red-50/40 p-5 shadow-2xs space-y-4">
            <div className="space-y-2">
              <div className="flex items-center gap-2">
                <div className="flex h-8 w-8 items-center justify-center rounded-lg bg-red-100 text-red-700">
                  <XCircle className="h-5 w-5" />
                </div>
                <h3 className="text-sm font-bold text-red-950">
                  Reject Insurance Claim
                </h3>
              </div>
              <p className="text-xs text-slate-600 leading-relaxed">
                Decline this claim if damages are excluded under policy terms, unverified, or fraudulent.
                Transitions status to <strong>REJECTED</strong> and closes from settlement.
              </p>
            </div>

            <button
              type="button"
              onClick={() => onOpenModal('REJECTED')}
              disabled={!isAssignedAdjuster}
              className="inline-flex items-center justify-center gap-2 rounded-xl bg-red-600 hover:bg-red-700 text-white px-4 py-2.5 text-xs font-semibold shadow-sm transition disabled:opacity-50"
            >
              <XCircle className="h-4 w-4" />
              <span>Reject Claim…</span>
            </button>
          </div>
        </div>
      )}

      {/* Decision History Sub-section */}
      <div className="border-t border-slate-100 pt-5 space-y-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <ClipboardList className="h-4 w-4 text-slate-600" />
            <h3 className="text-sm font-bold text-slate-900">
              Recorded Decisions History
            </h3>
            <span className="rounded-full bg-slate-100 px-2 py-0.5 text-xs font-semibold text-slate-700">
              {decisions.length}
            </span>
          </div>
        </div>

        {decisionsLoading ? (
          <div className="space-y-2">
            {[1, 2].map((i) => (
              <div
                key={i}
                className="h-16 animate-pulse rounded-xl bg-slate-100"
              />
            ))}
          </div>
        ) : decisions.length === 0 ? (
          <div className="rounded-xl border border-dashed border-slate-200 bg-slate-50 p-6 text-center text-xs text-slate-500">
            No official decisions have been recorded for this claim yet.
          </div>
        ) : (
          <div className="space-y-3">
            {decisions.map((dec) => {
              const meta =
                DECISION_TYPE_META[dec.decision] || {
                  label: dec.decision || 'UNKNOWN',
                  badge: 'bg-slate-100 text-slate-700 border-slate-200',
                };

              const isApprove = (dec.decision || '').toUpperCase() === 'APPROVED';

              return (
                <div
                  key={dec.id}
                  className="flex flex-col sm:flex-row sm:items-start sm:justify-between gap-3 rounded-xl border border-slate-200 bg-white p-4 shadow-2xs hover:border-slate-300 transition"
                >
                  <div className="space-y-1.5 flex-1">
                    <div className="flex items-center gap-2.5">
                      <span
                        className={`inline-flex items-center gap-1 rounded-full border px-2.5 py-0.5 text-[10px] font-bold uppercase tracking-wider ${meta.badge}`}
                      >
                        {isApprove ? (
                          <CheckCircle2 className="h-3 w-3" />
                        ) : (
                          <XCircle className="h-3 w-3" />
                        )}
                        <span>{meta.label}</span>
                      </span>
                      <span className="text-xs font-mono font-medium text-slate-400">
                        Decision #{dec.id}
                      </span>
                    </div>

                    <div className="rounded-lg bg-slate-50 p-3 border border-slate-100">
                      <span className="text-[10px] uppercase font-semibold text-slate-400 block mb-0.5">
                        Recorded Justification:
                      </span>
                      <p className="text-xs text-slate-700 leading-relaxed">
                        {dec.reason || 'No justification recorded.'}
                      </p>
                    </div>
                  </div>

                  <div className="text-right text-xs text-slate-500 shrink-0 space-y-0.5 border-t sm:border-t-0 pt-2 sm:pt-0 border-slate-100">
                    <div className="flex items-center sm:justify-end gap-1 font-medium text-slate-700">
                      <User className="h-3.5 w-3.5 text-slate-400" />
                      <span>Deciding Adjuster #{dec.decidedBy}</span>
                    </div>
                    <p className="text-[11px] text-slate-400">
                      {formatDateTime(dec.decidedAt)}
                    </p>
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

// ---------------------------------------------------------------------------
// Modal Component: Claim Payout Confirmation Dialog (Stage 5I)
// ---------------------------------------------------------------------------

/**
 * Accessible confirmation dialog for initiating simulated claim payouts (Stage 5I).
 * Supports simulating payment success (default) or payment decline/failure for QA verification.
 */
function PayoutConfirmationModal({
  isOpen,
  claim,
  settlement,
  simulateFailure,
  setSimulateFailure,
  submitting,
  error,
  onConfirm,
  onClose,
}) {
  if (!isOpen || !claim || !settlement) return null;

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="payout-modal-title"
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 backdrop-blur-xs p-4 overflow-y-auto"
    >
      <div className="relative w-full max-w-lg rounded-2xl border border-slate-200 bg-white p-6 shadow-2xl space-y-5">
        {/* Header */}
        <div className="flex items-start justify-between gap-3 border-b border-slate-100 pb-4">
          <div className="flex items-center gap-3">
            <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-emerald-50 text-emerald-700 border border-emerald-200/60">
              <CreditCard className="h-6 w-6" />
            </div>
            <div>
              <h3 id="payout-modal-title" className="text-base font-bold text-slate-900">
                Confirm Claim Payout Disbursement
              </h3>
              <p className="text-xs text-slate-500">
                Disburse approved settlement for Claim #{claim.claimNumber}
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-600 transition disabled:opacity-50"
            aria-label="Close dialog"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Settlement Summary Pill */}
        <div className="rounded-xl border border-emerald-100 bg-emerald-50/50 p-4 space-y-3">
          <div className="flex items-center justify-between border-b border-emerald-100/80 pb-2.5">
            <span className="text-xs font-semibold text-emerald-900">
              Payable Settlement Amount
            </span>
            <span className="text-xl font-bold font-mono text-emerald-800">
              {formatCurrency(settlement.approvedAmount)} {settlement.currencyCode || 'INR'}
            </span>
          </div>

          <div className="grid grid-cols-2 gap-2 text-xs">
            <div>
              <span className="text-[10px] uppercase font-semibold text-slate-400 block">
                Settlement ID
              </span>
              <span className="font-mono font-medium text-slate-700">
                #{settlement.id}
              </span>
            </div>
            <div>
              <span className="text-[10px] uppercase font-semibold text-slate-400 block">
                Reported Loss
              </span>
              <span className="font-medium text-slate-700">
                {formatCurrency(claim.reportedLoss)}
              </span>
            </div>
          </div>
        </div>

        {/* Advisory / Warning Notice */}
        <div className="flex items-start gap-2.5 rounded-xl border border-slate-200 bg-slate-50 p-3.5 text-xs text-slate-600">
          <Info className="h-4 w-4 text-slate-500 shrink-0 mt-0.5" />
          <div className="space-y-1">
            <p className="leading-relaxed">
              This action executes the simulated disbursement of the approved settlement amount to the policyholder.
              Upon a successful transaction, the claim status will advance to <strong>SETTLED</strong> and a permanent transaction reference will be recorded.
            </p>
            <p className="text-[11px] font-semibold text-slate-500">
              Demo environment: No real money is transferred.
            </p>
          </div>
        </div>

        {/* Simulation Mode Toggle (Testing / Verification) */}
        <div className="rounded-xl border border-slate-200 p-3.5 space-y-2 bg-white">
          <label className="flex items-start gap-3 cursor-pointer select-none">
            <input
              type="checkbox"
              checked={simulateFailure}
              onChange={(e) => setSimulateFailure(e.target.checked)}
              disabled={submitting}
              className="mt-0.5 h-4 w-4 rounded border-slate-300 text-red-600 focus:ring-red-500"
            />
            <div className="space-y-0.5">
              <span className="text-xs font-bold text-slate-900 block">
                Simulate Payment Failure / Decline
              </span>
              <p className="text-[11px] text-slate-500">
                When checked, records a payment failure / transmission decline scenario. The settlement status will be marked as FAILED and the claim remains in SETTLEMENT_PENDING for retry.
              </p>
            </div>
          </label>
        </div>

        {/* Error Alert inside Modal */}
        {error && (
          <div className="flex items-center gap-2 rounded-xl border border-red-200 bg-red-50 p-3 text-xs text-red-700">
            <AlertCircle className="h-4 w-4 shrink-0 text-red-600" />
            <span>{error}</span>
          </div>
        )}

        {/* Action Buttons */}
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 border-t border-slate-100 pt-4">
          <span className="text-[11px] text-slate-500">
            Demo environment: No real money is transferred.
          </span>

          <div className="flex items-center gap-3 self-end sm:self-auto">
            <button
              type="button"
              onClick={onClose}
              disabled={submitting}
              className="rounded-xl border border-slate-200 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition disabled:opacity-50"
            >
              Cancel
            </button>

            <button
              type="button"
              onClick={onConfirm}
              disabled={submitting}
              className={`inline-flex items-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold text-white shadow-sm transition disabled:opacity-50 ${
                simulateFailure
                  ? 'bg-red-600 hover:bg-red-700'
                  : 'bg-emerald-600 hover:bg-emerald-700'
              }`}
            >
              {submitting ? (
                <>
                  <Loader2 className="h-3.5 w-3.5 animate-spin" />
                  <span>Processing Payout Disbursement…</span>
                </>
              ) : simulateFailure ? (
                <>
                  <XCircle className="h-3.5 w-3.5" />
                  <span>Record Failed Payout</span>
                </>
              ) : (
                <>
                  <CheckCircle2 className="h-3.5 w-3.5" />
                  <span>Confirm &amp; Disburse Payout</span>
                </>
              )}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}

// ---------------------------------------------------------------------------
// Section Component: Settlement & Payout Management (Stage 5I)
// ---------------------------------------------------------------------------

/**
 * Settlement & Payout Management section (Stage 5I).
 *
 * Implements:
 * - Claim status checks:
 *   - REJECTED: Not allowed for payout.
 *   - UNDER_REVIEW / INVESTIGATION / FNOL_RECEIVED: Requires approval first.
 *   - APPROVED without settlement: "Calculate & Create Settlement" trigger.
 *   - SETTLEMENT_PENDING: Payout action & confirmation modal trigger.
 *   - SETTLED: Receipt with transaction reference, disbursement timestamp, and reconciled notice.
 * - Displays approved amount, currency, payment reference, and dates.
 * - Graceful handling of payment failures with retry option.
 */
function SettlementPayoutSection({
  claim,
  settlement,
  loading: settlementLoading,
  user,
  onRefreshSettlement,
  onCreateSettlement,
  onOpenPayoutModal,
  settlementCreating,
  feedbackSuccess,
  feedbackError,
  onClearFeedback,
}) {
  const currentStatus = (claim?.status || '').toUpperCase();
  const isRejected = currentStatus === 'REJECTED' || (currentStatus === 'CLOSED' && !settlement);
  const isPreApproval = ['FNOL_RECEIVED', 'UNDER_REVIEW', 'INVESTIGATION'].includes(currentStatus);
  const isApprovedWithoutSettlement = currentStatus === 'APPROVED' && !settlement;
  const isSettled = currentStatus === 'SETTLED' || settlement?.paymentStatus === 'PAID';

  const isAssignedAdjuster =
    user?.role === 'ADMIN' ||
    (user?.role === 'ADJUSTER' &&
      claim?.assignedAdjusterId != null &&
      Number(claim?.assignedAdjusterId) === Number(user?.userId));

  const paymentStatus = (settlement?.paymentStatus || '').toUpperCase();
  const statusMeta = PAYMENT_STATUS_META[paymentStatus] || {
    label: paymentStatus || 'Pending',
    badge: 'bg-slate-100 text-slate-700 border-slate-200',
    dot: 'bg-slate-400',
    description: 'Settlement record active.',
  };

  return (
    <div className="rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm sm:p-8 space-y-6">
      {/* Section Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 border-b border-slate-100 pb-4">
        <div className="flex items-center gap-3">
          <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-emerald-50 text-emerald-700 border border-emerald-200/60">
            <Banknote className="h-6 w-6" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h2 className="text-base font-bold text-slate-900">
                Settlement &amp; Payout Management
              </h2>
            </div>
            <p className="text-xs text-slate-500">
              Calculate payable claims settlement and execute payout disbursement.
            </p>
          </div>
        </div>

        {settlement && (
          <button
            type="button"
            onClick={onRefreshSettlement}
            className="inline-flex items-center gap-1.5 self-start sm:self-auto rounded-xl border border-slate-200 bg-white px-3 py-1.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition"
            title="Refresh settlement metadata"
          >
            <RotateCw className={`h-3.5 w-3.5 ${settlementLoading ? 'animate-spin text-emerald-600' : ''}`} />
            <span>Refresh</span>
          </button>
        )}
      </div>

      {/* Feedback Alerts */}
      {feedbackSuccess && (
        <div className="flex items-start justify-between gap-3 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-xs text-emerald-800">
          <div className="flex items-start gap-2.5">
            <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />
            <div>
              <p className="font-bold">Settlement Action Succeeded</p>
              <p className="mt-0.5">{feedbackSuccess}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClearFeedback}
            className="text-emerald-700 hover:text-emerald-900"
            aria-label="Dismiss alert"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {feedbackError && (
        <div className="flex items-start justify-between gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-800">
          <div className="flex items-start gap-2.5">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-red-600" />
            <div>
              <p className="font-bold">Settlement Action Notice</p>
              <p className="mt-0.5">{feedbackError}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClearFeedback}
            className="text-red-700 hover:text-red-900"
            aria-label="Dismiss alert"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {/* State 1: Claim is REJECTED or closed as rejected */}
      {isRejected && (
        <div className="rounded-xl border border-red-200 bg-red-50/50 p-5 space-y-2">
          <div className="flex items-center gap-2 text-red-800 font-bold text-xs">
            <XCircle className="h-4 w-4 text-red-600" />
            <span>Settlement Not Applicable</span>
          </div>
          <p className="text-xs text-slate-600 leading-relaxed">
            This claim was officially rejected during underwriting determination. Per policy rules, claims in <strong>REJECTED</strong> status cannot have settlements calculated or payouts initiated.
          </p>
        </div>
      )}

      {/* State 2: Claim is in pre-approval stage (FNOL_RECEIVED, UNDER_REVIEW, INVESTIGATION) */}
      {isPreApproval && (
        <div className="rounded-xl border border-dashed border-slate-200 bg-slate-50 p-6 text-center space-y-2">
          <div className="mx-auto flex h-10 w-10 items-center justify-center rounded-xl bg-slate-100 text-slate-500">
            <Clock className="h-5 w-5" />
          </div>
          <h3 className="text-xs font-bold text-slate-800">
            Awaiting Official Claim Approval
          </h3>
          <p className="text-xs text-slate-500 max-w-md mx-auto">
            Settlement calculation and payout disbursement are available after the claim determination has been recorded as <strong>APPROVED</strong> in the adjudication section above.
          </p>
        </div>
      )}

      {/* State 3: Claim is APPROVED and settlement has not yet been calculated */}
      {isApprovedWithoutSettlement && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50/40 p-6 space-y-4">
          <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
            <div className="space-y-1">
              <div className="flex items-center gap-2">
                <CheckCircle2 className="h-4 w-4 text-emerald-600" />
                <h3 className="text-sm font-bold text-slate-900">
                  Claim Approved — Ready for Settlement Calculation
                </h3>
              </div>
              <p className="text-xs text-slate-600 max-w-xl leading-relaxed">
                Claim #{claim.claimNumber} is approved. The settlement calculation engine will evaluate applicable policy coverage limits, standard deductibles, and reported loss ({formatCurrency(claim.reportedLoss)}) to establish the payable settlement amount and advance claim status to <strong>SETTLEMENT_PENDING</strong>.
              </p>
            </div>

            <button
              type="button"
              onClick={onCreateSettlement}
              disabled={settlementCreating || !isAssignedAdjuster}
              className="inline-flex items-center justify-center gap-2 rounded-xl bg-emerald-600 hover:bg-emerald-700 text-white px-4 py-2.5 text-xs font-semibold shadow-sm transition disabled:opacity-50 shrink-0"
              title={isAssignedAdjuster ? 'Calculate and record official settlement' : 'Only assigned adjusters can generate settlements'}
            >
              {settlementCreating ? (
                <>
                  <Loader2 className="h-3.5 w-3.5 animate-spin" />
                  <span>Calculating Settlement…</span>
                </>
              ) : (
                <>
                  <Banknote className="h-4 w-4" />
                  <span>Calculate &amp; Create Settlement</span>
                </>
              )}
            </button>
          </div>

          {!isAssignedAdjuster && (
            <p className="text-[11px] text-slate-500 italic">
              * Settlement calculation can only be triggered by the assigned adjuster (Adjuster #{claim.assignedAdjusterId}) or an administrator.
            </p>
          )}
        </div>
      )}

      {/* State 4 & 5: Settlement Exists — Details, Payout Initiation, or Settled Receipt */}
      {settlement && (
        <div className="space-y-6">
          {/* Failure Alert Banner if last payment failed */}
          {paymentStatus === 'FAILED' && (
            <div className="flex items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-900">
              <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-red-600" />
              <div className="flex-1 space-y-1">
                <p className="font-bold">Payout Disbursement Declined / Failed</p>
                <p className="text-slate-700">
                  The previous payout transaction was declined or recorded as failed (Transaction Reference: <strong className="font-mono text-red-800">{settlement.paymentReference}</strong>). The claim remains in <strong>SETTLEMENT_PENDING</strong>. You may retry disbursement using the button below.
                </p>
              </div>
            </div>
          )}

          {/* Metrics Grid */}
          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
            {/* Approved Amount */}
            <div className="rounded-xl border border-emerald-100 bg-emerald-50/40 p-4">
              <span className="text-[10px] font-semibold uppercase tracking-wider text-emerald-800 block">
                Approved Settlement
              </span>
              <span className="mt-1 block text-xl font-bold font-mono text-emerald-900">
                {formatCurrency(settlement.approvedAmount)}
              </span>
              <span className="text-[10px] text-emerald-700 block mt-0.5">
                Currency: {settlement.currencyCode || 'INR'}
              </span>
            </div>

            {/* Payment Status */}
            <div className="rounded-xl border border-slate-200 bg-slate-50/70 p-4">
              <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-500 block">
                Payment Status
              </span>
              <div className="mt-1.5">
                <span
                  className={`inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-[10px] font-bold uppercase tracking-wider ${statusMeta.badge}`}
                >
                  <span className={`h-1.5 w-1.5 rounded-full ${statusMeta.dot}`} />
                  <span>{statusMeta.label}</span>
                </span>
              </div>
              <span className="text-[10px] text-slate-500 block mt-1 truncate" title={statusMeta.description}>
                {statusMeta.description}
              </span>
            </div>

            {/* Payment Reference */}
            <div className="rounded-xl border border-slate-200 bg-slate-50/70 p-4">
              <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-500 block">
                Payment Reference
              </span>
              <span className="mt-1 block text-xs font-mono font-bold text-slate-800 truncate" title={settlement.paymentReference}>
                {settlement.paymentReference || 'Pending generation'}
              </span>
              <span className="text-[10px] text-slate-400 block mt-0.5">
                Settlement #{settlement.id}
              </span>
            </div>

            {/* Dates */}
            <div className="rounded-xl border border-slate-200 bg-slate-50/70 p-4">
              <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-500 block">
                {isSettled ? 'Disbursed On' : 'Calculated On'}
              </span>
              <span className="mt-1 block text-xs font-medium text-slate-800">
                {isSettled && settlement.paidAt
                  ? formatDateTime(settlement.paidAt)
                  : formatDateTime(settlement.createdAt)}
              </span>
              <span className="text-[10px] text-slate-400 block mt-0.5">
                Claim #{claim.claimNumber}
              </span>
            </div>
          </div>

          {/* Action / Receipt Container */}
          {isSettled ? (
            /* Settled Receipt Card */
            <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 rounded-xl border border-emerald-200 bg-emerald-50/60 p-5">
              <div className="flex items-start gap-3">
                <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-emerald-100 text-emerald-800">
                  <Receipt className="h-5 w-5" />
                </div>
                <div>
                  <h4 className="text-xs font-bold text-emerald-950">
                    Payment Disbursed &amp; Claim Settled
                  </h4>
                  <p className="text-xs text-emerald-800 mt-0.5 leading-relaxed">
                    Official payout of <strong>{formatCurrency(settlement.approvedAmount)}</strong> was successfully disbursed under reference <strong className="font-mono">{settlement.paymentReference}</strong> on {formatDateTime(settlement.paidAt)}. Claim lifecycle is <strong>SETTLED</strong>.
                  </p>
                </div>
              </div>

              <div className="flex items-center gap-2 self-start sm:self-auto shrink-0">
                <span className="inline-flex items-center gap-1.5 rounded-xl bg-emerald-600 text-white px-3.5 py-2 text-xs font-semibold shadow-2xs">
                  <CheckCircle2 className="h-4 w-4" />
                  <span>Payout Completed</span>
                </span>
              </div>
            </div>
          ) : (
            /* Pending / Failed: Payout Initiation Card */
            <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 rounded-xl border border-slate-200 bg-slate-50/50 p-5">
              <div className="space-y-1">
                <h4 className="text-xs font-bold text-slate-900">
                  {paymentStatus === 'FAILED' ? 'Retry Settlement Disbursement' : 'Ready for Payout Disbursement'}
                </h4>
                <p className="text-xs text-slate-500 max-w-xl leading-relaxed">
                  Authorized adjusters can initiate simulated payout disbursement. Demo environment: No real money is transferred. The process verifies payee limits and transitions claim status to <strong>SETTLED</strong> upon completion.
                </p>
              </div>

              <button
                type="button"
                onClick={onOpenPayoutModal}
                disabled={!isAssignedAdjuster}
                className={`inline-flex items-center justify-center gap-2 rounded-xl px-4 py-2.5 text-xs font-semibold text-white shadow-sm transition disabled:opacity-50 shrink-0 ${
                  paymentStatus === 'FAILED'
                    ? 'bg-amber-600 hover:bg-amber-700'
                    : 'bg-emerald-600 hover:bg-emerald-700'
                }`}
                title={isAssignedAdjuster ? 'Initiate payout disbursement' : 'Assignment required'}
              >
                <CreditCard className="h-4 w-4" />
                <span>
                  {paymentStatus === 'FAILED'
                    ? 'Retry Payout Disbursement…'
                    : 'Initiate Payout Disbursement…'}
                </span>
              </button>
            </div>
          )}
        </div>
      )}
    </div>
  );
}

// ---------------------------------------------------------------------------
// Modal Component: Claim Closure Confirmation Dialog (Stage 5J)
// ---------------------------------------------------------------------------

/**
 * Accessible confirmation dialog for formal claim closure (Stage 5J).
 * Warns that closure is a final, permanent workflow action that records an audit log entry.
 */
function CloseClaimConfirmationModal({
  isOpen,
  claim,
  settlement,
  submitting,
  error,
  onConfirm,
  onClose,
}) {
  if (!isOpen || !claim) return null;

  const currentStatus = (claim.status || '').toUpperCase();
  const isSettled = currentStatus === 'SETTLED' || settlement?.paymentStatus === 'PAID';

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="close-modal-title"
      className="fixed inset-0 z-50 flex items-center justify-center bg-slate-900/60 backdrop-blur-xs p-4 overflow-y-auto"
    >
      <div className="relative w-full max-w-lg rounded-2xl border border-slate-200 bg-white p-6 shadow-2xl space-y-5">
        {/* Header */}
        <div className="flex items-start justify-between gap-3 border-b border-slate-100 pb-4">
          <div className="flex items-center gap-3">
            <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-slate-100 text-slate-800 border border-slate-300">
              <Archive className="h-6 w-6" />
            </div>
            <div>
              <h3 id="close-modal-title" className="text-base font-bold text-slate-900">
                Confirm Formal Claim Closure
              </h3>
              <p className="text-xs text-slate-500">
                Archive and seal Claim #{claim.claimNumber}
              </p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            className="rounded-lg p-1.5 text-slate-400 hover:bg-slate-100 hover:text-slate-600 transition disabled:opacity-50"
            aria-label="Close dialog"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Claim Snapshot Pill */}
        <div className="grid grid-cols-3 gap-2 rounded-xl border border-slate-100 bg-slate-50 p-3.5 text-xs">
          <div>
            <span className="text-[10px] uppercase font-semibold text-slate-400 block">
              Claim Number
            </span>
            <span className="font-mono font-bold text-slate-800 truncate block">
              {claim.claimNumber}
            </span>
          </div>
          <div>
            <span className="text-[10px] uppercase font-semibold text-slate-400 block">
              Current Status
            </span>
            <span className="font-semibold text-slate-900 block truncate">
              {currentStatus.replace(/_/g, ' ')}
            </span>
          </div>
          <div>
            <span className="text-[10px] uppercase font-semibold text-slate-400 block">
              Final Resolution
            </span>
            <span className="font-semibold text-slate-900 block truncate">
              {isSettled
                ? `Settled (${formatCurrency(settlement?.approvedAmount)})`
                : 'Rejected Claim'}
            </span>
          </div>
        </div>

        {/* Advisory Warning */}
        <div className="flex items-start gap-2.5 rounded-xl border border-amber-200 bg-amber-50/70 p-4 text-xs text-amber-900 leading-relaxed">
          <AlertTriangle className="h-5 w-5 text-amber-600 shrink-0 mt-0.5" />
          <div className="space-y-1">
            <p className="font-bold">Permanent Terminal Workflow Action</p>
            <p>
              Closing this claim will transition its status to <strong>CLOSED</strong>. Once closed, no further status modifications, evidence uploads, AI assessments, or investigation tasks can be added.
            </p>
            <p className="text-[11px] text-amber-800">
              Important claim actions are recorded in the system audit history for traceability (<code>CLAIM_CLOSED</code>).
            </p>
          </div>
        </div>

        {/* Error Alert inside Modal */}
        {error && (
          <div className="flex items-center gap-2 rounded-xl border border-red-200 bg-red-50 p-3 text-xs text-red-700">
            <AlertCircle className="h-4 w-4 shrink-0 text-red-600" />
            <span>{error}</span>
          </div>
        )}

        {/* Action Buttons */}
        <div className="flex items-center justify-end gap-3 border-t border-slate-100 pt-4">
          <button
            type="button"
            onClick={onClose}
            disabled={submitting}
            className="rounded-xl border border-slate-200 bg-white px-4 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition disabled:opacity-50"
          >
            Cancel
          </button>

          <button
            type="button"
            onClick={onConfirm}
            disabled={submitting}
            className="inline-flex items-center gap-1.5 rounded-xl bg-slate-900 hover:bg-black text-white px-4 py-2 text-xs font-semibold shadow-sm transition disabled:opacity-50"
          >
            {submitting ? (
              <>
                <Loader2 className="h-3.5 w-3.5 animate-spin" />
                <span>Closing Claim Dossier…</span>
              </>
            ) : (
              <>
                <Lock className="h-3.5 w-3.5" />
                <span>Confirm &amp; Finalize Closure</span>
              </>
            )}
          </button>
        </div>
      </div>
    </div>
  );
}

// ---------------------------------------------------------------------------
// Section Component: Claim Closure & Finalization (Stage 5J)
// ---------------------------------------------------------------------------

/**
 * Claim Closure & Finalization section (Stage 5J).
 *
 * Implements:
 * - Closure eligibility check (only SETTLED or REJECTED claims are eligible).
 * - Terminal CLOSED status display with audit sealing details.
 * - Ineligible status guidance explaining why closure is blocked.
 * - Assignment checks matching backend verifyCanManageClaim.
 */
function ClaimClosureSection({
  claim,
  settlement,
  user,
  onOpenCloseModal,
  closureSuccess,
  closureError,
  onClearFeedback,
}) {
  const currentStatus = (claim?.status || '').toUpperCase();
  const isClosed = currentStatus === 'CLOSED';
  const isEligibleForClosure = currentStatus === 'SETTLED' || currentStatus === 'REJECTED';
  const isSettled = currentStatus === 'SETTLED' || settlement?.paymentStatus === 'PAID';

  const isAssignedAdjuster =
    user?.role === 'ADMIN' ||
    (user?.role === 'ADJUSTER' &&
      claim?.assignedAdjusterId != null &&
      Number(claim?.assignedAdjusterId) === Number(user?.userId));

  return (
    <div className="rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm sm:p-8 space-y-6">
      {/* Section Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 border-b border-slate-100 pb-4">
        <div className="flex items-center gap-3">
          <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-slate-100 text-slate-800 border border-slate-300">
            <Archive className="h-6 w-6" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h2 className="text-base font-bold text-slate-900">
                Claim Closure &amp; Finalization
              </h2>
            </div>
            <p className="text-xs text-slate-500">
              Formally close and archive claims that have concluded adjudication or settlement.
            </p>
          </div>
        </div>

        {isClosed && (
          <span className="inline-flex items-center gap-1.5 rounded-full border border-slate-300 bg-slate-100 px-3 py-1 text-xs font-bold text-slate-800 uppercase tracking-wider self-start sm:self-auto">
            <Lock className="h-3.5 w-3.5" />
            <span>Archived &amp; Sealed</span>
          </span>
        )}
      </div>

      {/* Feedback Alerts */}
      {closureSuccess && (
        <div className="flex items-start justify-between gap-3 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-xs text-emerald-800">
          <div className="flex items-start gap-2.5">
            <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />
            <div>
              <p className="font-bold">Claim Formally Closed</p>
              <p className="mt-0.5">{closureSuccess}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClearFeedback}
            className="text-emerald-700 hover:text-emerald-900"
            aria-label="Dismiss alert"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {closureError && (
        <div className="flex items-start justify-between gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-800">
          <div className="flex items-start gap-2.5">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-red-600" />
            <div>
              <p className="font-bold">Claim Closure Notice</p>
              <p className="mt-0.5">{closureError}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClearFeedback}
            className="text-red-700 hover:text-red-900"
            aria-label="Dismiss alert"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      {/* State 1: Claim is already CLOSED */}
      {isClosed && (
        <div className="rounded-xl border border-slate-300 bg-slate-50 p-6 space-y-4">
          <div className="flex items-start gap-4">
            <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl bg-slate-800 text-white shadow-sm">
              <ShieldCheck className="h-6 w-6" />
            </div>
            <div className="space-y-1">
              <div className="flex items-center gap-2">
                <h3 className="text-sm font-bold text-slate-900">
                  Claim Dossier Permanently Closed &amp; Archived
                </h3>
                <span className="rounded-full bg-slate-200 px-2 py-0.5 text-[10px] font-bold text-slate-700 uppercase">
                  Terminal State
                </span>
              </div>
              <p className="text-xs text-slate-600 leading-relaxed max-w-2xl">
                This claim has concluded its operational lifecycle and is sealed. The complete file—including FNOL details, vehicle inspection, AI damage assessments, evidence exhibits, recorded decisions, and financial disbursements—is preserved in the system audit history for traceability.
              </p>
            </div>
          </div>

          <div className="grid grid-cols-2 gap-3 sm:grid-cols-4 border-t border-slate-200 pt-4 text-xs">
            <div>
              <span className="text-[10px] uppercase font-semibold text-slate-400 block">
                Final Status
              </span>
              <span className="font-bold text-slate-800">CLOSED</span>
            </div>
            <div>
              <span className="text-[10px] uppercase font-semibold text-slate-400 block">
                Resolution Type
              </span>
              <span className="font-medium text-slate-700">
                {isSettled
                  ? `Settled (${formatCurrency(settlement?.approvedAmount)})`
                  : 'Rejected'}
              </span>
            </div>
            <div>
              <span className="text-[10px] uppercase font-semibold text-slate-400 block">
                Claim Number
              </span>
              <span className="font-mono text-slate-700 font-bold">
                {claim.claimNumber}
              </span>
            </div>
            <div>
              <span className="text-[10px] uppercase font-semibold text-slate-400 block">
                Managing Adjuster
              </span>
              <span className="font-medium text-slate-700">
                {claim.assignedAdjusterId ? `Adjuster #${claim.assignedAdjusterId}` : 'Unassigned'}
              </span>
            </div>
          </div>
        </div>
      )}

      {/* State 2: Claim is Eligible for Closure (SETTLED or REJECTED) */}
      {!isClosed && isEligibleForClosure && (
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 rounded-xl border border-slate-200 bg-slate-50/70 p-5">
          <div className="space-y-1">
            <div className="flex items-center gap-2">
              <FileCheck className="h-4 w-4 text-slate-700" />
              <h3 className="text-sm font-bold text-slate-900">
                Claim Eligible for Final Closure
              </h3>
            </div>
            <p className="text-xs text-slate-600 max-w-xl leading-relaxed">
              Claim #{claim.claimNumber} has reached its resolution ({currentStatus === 'SETTLED' ? 'payout disbursed & settled' : 'officially rejected'}). Authorized adjusters can now execute formal closure to archive the dossier and record the final audit event.
            </p>
          </div>

          <button
            type="button"
            onClick={onOpenCloseModal}
            disabled={!isAssignedAdjuster}
            className="inline-flex items-center justify-center gap-2 rounded-xl bg-slate-900 hover:bg-black text-white px-4 py-2.5 text-xs font-semibold shadow-sm transition disabled:opacity-50 shrink-0"
            title={isAssignedAdjuster ? 'Close and archive claim' : 'Assignment required'}
          >
            <Archive className="h-4 w-4" />
            <span>Close Claim &amp; Archive…</span>
          </button>
        </div>
      )}

      {/* State 3: Claim is Ineligible for Closure (in progress) */}
      {!isClosed && !isEligibleForClosure && (
        <div className="rounded-xl border border-dashed border-slate-200 bg-slate-50 p-5 text-center space-y-2">
          <div className="mx-auto flex h-9 w-9 items-center justify-center rounded-xl bg-slate-100 text-slate-400">
            <Lock className="h-4 w-4" />
          </div>
          <h4 className="text-xs font-bold text-slate-800">
            Closure Action Unavailable
          </h4>
          <p className="text-xs text-slate-500 max-w-lg mx-auto leading-relaxed">
            Claims can only be closed from a terminal outcome: either after settlement payout is completed (<strong>SETTLED</strong>) or after an official decline decision (<strong>REJECTED</strong>). Current claim status: <span className="font-semibold text-slate-700">{currentStatus.replace(/_/g, ' ')}</span>.
          </p>
        </div>
      )}
    </div>
  );
}

// ---------------------------------------------------------------------------
// Main Component — AdjusterClaimDetailPage (Stage 5F/5G/5H/5I/5J Claim Review Workspace)
// ---------------------------------------------------------------------------

/**
 * AdjusterClaimDetailPage — MotorSure Adjuster Workspace
 *
 * Comprehensive claim investigation, review, settlement and closure workspace for adjusters.
 *
 * Logical investigation and adjudication workflow order:
 * 1. Claim Overview — claim number, status, incident details, reported loss, assigned adjuster
 * 2. Policy & Vehicle Information — policy ID reference and limitations
 * 3. Claim Evidence & AI Analysis Queue — uploaded photos/documents, downloads, AI assessment triggers
 * 4. AI Damage Assessment Results — Roboflow AI damage detections, advisory notices, historical log
 * 5. Activities & Investigation — investigation task tracking & management (Stage 5H)
 * 6. Claim Determination & Adjudication — Approve/Reject actions, confirmation modal, and decision history (Stage 5G)
 * 7. Settlement & Payout Management — settlement calculation and simulated payout disbursement (Stage 5I)
 * 8. Claim Closure & Finalization — formal closure and archiving of eligible settled/rejected claims (Stage 5J)
 */
export function AdjusterClaimDetailPage() {
  const { claimNumber } = useParams();
  const { user } = useAuth();

  // --- Core data state ---
  const [claim, setClaim] = useState(null);
  const [evidenceList, setEvidenceList] = useState([]);
  const [assessments, setAssessments] = useState([]);
  const [activities, setActivities] = useState([]);
  const [decisions, setDecisions] = useState([]);
  const [selectedAssessmentId, setSelectedAssessmentId] = useState(null);

  // --- Loading & error states ---
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [activitiesLoading, setActivitiesLoading] = useState(true);
  const [decisionsLoading, setDecisionsLoading] = useState(true);

  // --- Evidence & AI action states ---
  const [triggeringId, setTriggeringId] = useState(null);
  const [triggerError, setTriggerError] = useState('');
  const [triggerSuccess, setTriggerSuccess] = useState('');
  const [downloadingId, setDownloadingId] = useState(null);

  // --- Stage 5G Decision state ---
  const [isDecisionModalOpen, setIsDecisionModalOpen] = useState(false);
  const [decisionModalType, setDecisionModalType] = useState('APPROVED'); // 'APPROVED' | 'REJECTED'
  const [decisionReason, setDecisionReason] = useState('');
  const [decisionModalError, setDecisionModalError] = useState('');
  const [submittingDecision, setSubmittingDecision] = useState(false);
  const [decisionSuccess, setDecisionSuccess] = useState('');
  const [decisionError, setDecisionError] = useState('');
  const [statusUpdating, setStatusUpdating] = useState(false);

  // --- Stage 5H Activities & Investigation state ---
  const [isActivityModalOpen, setIsActivityModalOpen] = useState(false);
  const [activityActionLoadingId, setActivityActionLoadingId] = useState(null);
  const [activityFeedbackSuccess, setActivityFeedbackSuccess] = useState('');
  const [activityFeedbackError, setActivityFeedbackError] = useState('');
  const [activitySubmitting, setActivitySubmitting] = useState(false);

  // --- Stage 5I Settlement & Payout state ---
  const [settlement, setSettlement] = useState(null);
  const [settlementLoading, setSettlementLoading] = useState(true);
  const [isPayoutModalOpen, setIsPayoutModalOpen] = useState(false);
  const [simulateFailure, setSimulateFailure] = useState(false);
  const [payoutSubmitting, setPayoutSubmitting] = useState(false);
  const [payoutError, setPayoutError] = useState('');
  const [settlementCreating, setSettlementCreating] = useState(false);
  const [settlementFeedbackSuccess, setSettlementFeedbackSuccess] = useState('');
  const [settlementFeedbackError, setSettlementFeedbackError] = useState('');

  // --- Stage 5J Claim Closure state ---
  const [isCloseModalOpen, setIsCloseModalOpen] = useState(false);
  const [closureSubmitting, setClosureSubmitting] = useState(false);
  const [closureError, setClosureError] = useState('');
  const [closureSuccess, setClosureSuccess] = useState('');

  /**
   * Refreshes all claim data from the backend.
   */
  const loadData = useCallback(async () => {
    if (!claimNumber) return;

    setLoading(true);
    setError('');
    setActivitiesLoading(true);
    setDecisionsLoading(true);
    setSettlementLoading(true);

    // Fetch claim, evidence, assessments in parallel
    const [claimRes, evRes, assessRes] = await Promise.allSettled([
      claimApi.getClaimByNumber(claimNumber),
      claimApi.getClaimEvidence(claimNumber),
      claimApi.getClaimAssessments(claimNumber),
    ]);

    if (claimRes.status === 'fulfilled' && claimRes.value) {
      setClaim(claimRes.value);
    } else {
      setError(
        claimRes.reason?.userMessage ||
          'Unable to load claim details. Please verify your adjuster assignment.'
      );
      setLoading(false);
      setActivitiesLoading(false);
      setDecisionsLoading(false);
      setSettlementLoading(false);
      return;
    }

    if (evRes.status === 'fulfilled') {
      setEvidenceList(Array.isArray(evRes.value) ? evRes.value : []);
    }

    if (assessRes.status === 'fulfilled') {
      const list = Array.isArray(assessRes.value) ? assessRes.value : [];
      setAssessments(list);
      if (list.length > 0 && !selectedAssessmentId) {
        setSelectedAssessmentId(list[0].id);
      }
    }

    setLoading(false);

    // Fetch activities, decisions, and settlement in a second parallel batch
    const [actRes, decRes, setRes] = await Promise.allSettled([
      claimApi.getClaimActivities(claimNumber),
      claimApi.getClaimDecisions(claimNumber),
      claimApi.getClaimSettlement(claimNumber),
    ]);

    if (actRes.status === 'fulfilled') {
      setActivities(Array.isArray(actRes.value) ? actRes.value : []);
    }
    setActivitiesLoading(false);

    if (decRes.status === 'fulfilled') {
      setDecisions(Array.isArray(decRes.value) ? decRes.value : []);
    }
    setDecisionsLoading(false);

    if (setRes.status === 'fulfilled') {
      setSettlement(setRes.value);
    }
    setSettlementLoading(false);
  }, [claimNumber, selectedAssessmentId]);

  // --- Initial data fetch on mount ---
  useEffect(() => {
    let isMounted = true;

    async function fetchInitial() {
      if (!claimNumber) return;

      // Primary data: claim, evidence, assessments
      const [claimRes, evRes, assessRes] = await Promise.allSettled([
        claimApi.getClaimByNumber(claimNumber),
        claimApi.getClaimEvidence(claimNumber),
        claimApi.getClaimAssessments(claimNumber),
      ]);

      if (!isMounted) return;

      if (claimRes.status === 'fulfilled' && claimRes.value) {
        setClaim(claimRes.value);
      } else {
        setError(
          claimRes.reason?.userMessage ||
            'Unable to load claim details. Please verify your adjuster assignment.'
        );
        setLoading(false);
        setActivitiesLoading(false);
        setDecisionsLoading(false);
        setSettlementLoading(false);
        return;
      }

      if (evRes.status === 'fulfilled') {
        setEvidenceList(Array.isArray(evRes.value) ? evRes.value : []);
      }

      if (assessRes.status === 'fulfilled') {
        const list = Array.isArray(assessRes.value) ? assessRes.value : [];
        setAssessments(list);
        if (list.length > 0) {
          setSelectedAssessmentId(list[0].id);
        }
      }

      setLoading(false);

      // Secondary data: activities, decisions, and settlement
      const [actRes, decRes, setRes] = await Promise.allSettled([
        claimApi.getClaimActivities(claimNumber),
        claimApi.getClaimDecisions(claimNumber),
        claimApi.getClaimSettlement(claimNumber),
      ]);

      if (!isMounted) return;

      if (actRes.status === 'fulfilled') {
        setActivities(Array.isArray(actRes.value) ? actRes.value : []);
      }
      if (isMounted) setActivitiesLoading(false);

      if (decRes.status === 'fulfilled') {
        setDecisions(Array.isArray(decRes.value) ? decRes.value : []);
      }
      if (isMounted) setDecisionsLoading(false);

      if (setRes.status === 'fulfilled') {
        setSettlement(setRes.value);
      }
      if (isMounted) setSettlementLoading(false);
    }

    fetchInitial();

    return () => {
      isMounted = false;
    };
  }, [claimNumber]);

  /**
   * Triggers an AI Damage Assessment for a selected evidence item.
   */
  const handleTriggerAssessment = async (evidenceItem) => {
    if (!evidenceItem || !evidenceItem.id) return;

    setTriggeringId(evidenceItem.id);
    setTriggerError('');
    setTriggerSuccess('');

    try {
      const newAssessment = await claimApi.triggerDamageAssessment(
        claim.claimNumber,
        evidenceItem.id
      );

      setAssessments((prev) => [
        newAssessment,
        ...prev.filter((a) => a.id !== newAssessment.id),
      ]);
      setSelectedAssessmentId(newAssessment.id);
      setTriggerSuccess(
        `AI Assessment completed successfully for "${
          evidenceItem.originalFilename || `Evidence #${evidenceItem.id}`
        }". Severity: ${newAssessment.severity || 'Evaluated'}.`
      );
    } catch (err) {
      console.error('AI assessment trigger failed:', err);
      const msg =
        err.userMessage ||
        err.response?.data?.message ||
        'Failed to execute AI damage assessment. Please ensure image is valid and AI service is running.';
      setTriggerError(msg);
    } finally {
      setTriggeringId(null);
    }
  };

  /**
   * Downloads an evidence file using authenticated blob response.
   */
  const handleDownloadEvidence = async (evidence) => {
    if (!evidence || !evidence.id) return;

    setDownloadingId(evidence.id);
    try {
      const response = await claimApi.downloadEvidence(
        claim.claimNumber,
        evidence.id
      );
      const blob = new Blob([response.data], {
        type:
          response.headers['content-type'] ||
          evidence.contentType ||
          'application/octet-stream',
      });
      const downloadUrl = window.URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = downloadUrl;
      link.download = evidence.originalFilename || `evidence-${evidence.id}`;
      document.body.appendChild(link);
      link.click();
      link.remove();
      window.URL.revokeObjectURL(downloadUrl);
    } catch (err) {
      console.error('File download failed:', err);
    } finally {
      setDownloadingId(null);
    }
  };

  /**
   * Transitions claim from FNOL_RECEIVED to UNDER_REVIEW so decisions can be recorded.
   */
  const handleStartReview = async () => {
    if (!claim) return;
    setStatusUpdating(true);
    setDecisionError('');
    setDecisionSuccess('');

    try {
      const updated = await claimApi.updateClaimStatus(claim.claimNumber, {
        status: 'UNDER_REVIEW',
      });
      setClaim(updated);
      setDecisionSuccess(
        `Claim ${claim.claimNumber} successfully moved to UNDER_REVIEW. The claim is now eligible for approval or rejection.`
      );
    } catch (err) {
      console.error('Status transition failed:', err);
      setDecisionError(
        err.userMessage ||
          err.response?.data?.message ||
          'Failed to update claim status to UNDER_REVIEW.'
      );
    } finally {
      setStatusUpdating(false);
    }
  };

  /**
   * Opens decision modal for either 'APPROVED' or 'REJECTED'.
   */
  const handleOpenDecisionModal = (type) => {
    setDecisionModalType(type);
    setDecisionReason('');
    setDecisionModalError('');
    setIsDecisionModalOpen(true);
  };

  /**
   * Submits the official decision to POST /api/claims/{claimNumber}/decisions.
   */
  const handleConfirmDecision = async () => {
    if (!decisionReason || !decisionReason.trim()) {
      setDecisionModalError('A detailed decision reason is required by underwriting policy.');
      return;
    }

    setSubmittingDecision(true);
    setDecisionModalError('');
    setDecisionError('');
    setDecisionSuccess('');

    try {
      // Determine valid decidedBy user ID
      const decidedByUserId =
        user?.role === 'ADJUSTER'
          ? user.userId
          : (claim.assignedAdjusterId || user.userId);

      const payload = {
        decidedBy: Number(decidedByUserId),
        decision: decisionModalType,
        reason: decisionReason.trim(),
      };

      const savedDecision = await claimApi.createClaimDecision(
        claim.claimNumber,
        payload
      );

      setIsDecisionModalOpen(false);
      setDecisionReason('');

      setDecisionSuccess(
        `Claim ${claim.claimNumber} has been officially ${
          savedDecision.decision === 'APPROVED' ? 'APPROVED' : 'REJECTED'
        }. Decision record #${savedDecision.id} has been registered.`
      );

      // Re-fetch all data to refresh claim status, decision history, and timeline
      await loadData();
    } catch (err) {
      console.error('Decision submission failed:', err);
      const msg =
        err.userMessage ||
        err.response?.data?.message ||
        'Failed to record claim decision. Please check your inputs or try again.';
      setDecisionModalError(msg);
    } finally {
      setSubmittingDecision(false);
    }
  };

  /**
   * Refreshes the activities list alone.
   */
  const loadActivities = useCallback(async () => {
    if (!claimNumber) return;
    setActivitiesLoading(true);
    try {
      const data = await claimApi.getClaimActivities(claimNumber);
      setActivities(Array.isArray(data) ? data : []);
    } catch (err) {
      console.error('Failed to reload claim activities:', err);
    } finally {
      setActivitiesLoading(false);
    }
  }, [claimNumber]);

  /**
   * Creates a new claim activity via POST /api/claims/{claimNumber}/activities.
   */
  const handleCreateActivity = async (payload) => {
    setActivitySubmitting(true);
    setActivityFeedbackError('');
    setActivityFeedbackSuccess('');

    try {
      const newActivity = await claimApi.createClaimActivity(
        claim.claimNumber,
        payload
      );
      setActivities((prev) => [newActivity, ...prev]);
      setActivityFeedbackSuccess(
        `Investigation activity #${newActivity.id} ("${(newActivity.activityType || '').replace(/_/g, ' ')}") scheduled successfully.`
      );
      setIsActivityModalOpen(false);
      return true;
    } catch (err) {
      console.error('Create activity failed:', err);
      const msg =
        err.userMessage ||
        err.response?.data?.message ||
        'Failed to create investigation activity. Please ensure assignment and inputs are valid.';
      setActivityFeedbackError(msg);
      return false;
    } finally {
      setActivitySubmitting(false);
    }
  };

  /**
   * Updates an activity status via PATCH /api/claims/{claimNumber}/activities/{activityId}/status.
   */
  const handleUpdateActivityStatus = async (activityId, newStatus) => {
    if (!activityId || !newStatus) return;

    setActivityActionLoadingId(activityId);
    setActivityFeedbackError('');
    setActivityFeedbackSuccess('');

    try {
      const updated = await claimApi.updateClaimActivityStatus(
        claim.claimNumber,
        activityId,
        { status: newStatus }
      );

      setActivities((prev) =>
        prev.map((act) => (act.id === activityId ? updated : act))
      );

      const statusMeta = ACTIVITY_STATUS_META[newStatus] || { label: newStatus };
      setActivityFeedbackSuccess(
        `Activity #${activityId} successfully marked as ${statusMeta.label}.`
      );
    } catch (err) {
      console.error('Update activity status failed:', err);
      const msg =
        err.userMessage ||
        err.response?.data?.message ||
        `Failed to update status for activity #${activityId}.`;
      setActivityFeedbackError(msg);
    } finally {
      setActivityActionLoadingId(null);
    }
  };

  /**
   * Refreshes the claim settlement metadata alone.
   */
  const loadSettlement = useCallback(async () => {
    if (!claimNumber) return;
    setSettlementLoading(true);
    try {
      const data = await claimApi.getClaimSettlement(claimNumber);
      setSettlement(data);
    } catch (err) {
      console.error('Failed to reload settlement:', err);
    } finally {
      setSettlementLoading(false);
    }
  }, [claimNumber]);

  /**
   * Calculates and creates settlement for an approved claim — Stage 5I.
   * Calls POST /api/claims/{claimNumber}/settlement.
   */
  const handleCreateSettlement = async () => {
    if (!claim) return;
    setSettlementCreating(true);
    setSettlementFeedbackError('');
    setSettlementFeedbackSuccess('');

    try {
      const newSettlement = await claimApi.createClaimSettlement(claim.claimNumber);
      setSettlement(newSettlement);
      setSettlementFeedbackSuccess(
        `Settlement calculated successfully for Claim #${claim.claimNumber}. Approved Amount: ${formatCurrency(newSettlement.approvedAmount)} ${newSettlement.currencyCode || 'INR'}. Status advanced to SETTLEMENT_PENDING.`
      );
      // Reload claim to update status badge to SETTLEMENT_PENDING
      const updatedClaim = await claimApi.getClaimByNumber(claim.claimNumber);
      setClaim(updatedClaim);
    } catch (err) {
      console.error('Create settlement failed:', err);
      const msg =
        err.userMessage ||
        err.response?.data?.message ||
        'Failed to calculate and create settlement. Please ensure claim is approved and coverage terms are valid.';
      setSettlementFeedbackError(msg);
    } finally {
      setSettlementCreating(false);
    }
  };

  /**
   * Disburses simulated payout for claim in SETTLEMENT_PENDING — Stage 5I.
   * Calls POST /api/claims/{claimNumber}/settlement/payment.
   */
  const handleInitiatePayout = async () => {
    if (!claim || !settlement) return;
    setPayoutSubmitting(true);
    setPayoutError('');
    setSettlementFeedbackError('');
    setSettlementFeedbackSuccess('');

    try {
      const updatedSettlement = await claimApi.simulatePayout(claim.claimNumber, {
        simulateFailure: Boolean(simulateFailure),
      });

      setSettlement(updatedSettlement);
      setIsPayoutModalOpen(false);

      if (updatedSettlement.paymentStatus === 'PAID') {
        setSettlementFeedbackSuccess(
          `Payout disbursed successfully! Transaction Reference: ${updatedSettlement.paymentReference}. Claim status transitioned to SETTLED.`
        );
      } else {
        setSettlementFeedbackError(
          `Payout transaction was declined (Reference: ${updatedSettlement.paymentReference}). Claim remains in SETTLEMENT_PENDING for retry.`
        );
      }

      // Reload claim to update status to SETTLED (or retain state)
      const updatedClaim = await claimApi.getClaimByNumber(claim.claimNumber);
      setClaim(updatedClaim);
    } catch (err) {
      console.error('Simulate payout failed:', err);
      const msg =
        err.userMessage ||
        err.response?.data?.message ||
        'Failed to process payout transaction. Please verify claim status.';
      setPayoutError(msg);
    } finally {
      setPayoutSubmitting(false);
    }
  };

  /**
   * Closes an eligible claim (SETTLED or REJECTED) — Stage 5J.
   * Calls POST /api/claims/{claimNumber}/close.
   */
  const handleCloseClaim = async () => {
    if (!claim) return;
    setClosureSubmitting(true);
    setClosureError('');
    setClosureSuccess('');

    try {
      const closedClaim = await claimApi.closeClaim(claim.claimNumber);
      setClaim(closedClaim);
      setIsCloseModalOpen(false);
      setClosureSuccess(
        `Claim #${claim.claimNumber} has been officially CLOSED and archived. Audit record registered.`
      );
      // Reload all claim data to ensure complete synchronization
      await loadData();
    } catch (err) {
      console.error('Claim closure failed:', err);
      const msg =
        err.userMessage ||
        err.response?.data?.message ||
        'Failed to close claim. Ensure claim status is SETTLED or REJECTED and you have adjuster authorization.';
      setClosureError(msg);
    } finally {
      setClosureSubmitting(false);
    }
  };

  // Find the currently selected assessment
  const activeAssessment =
    assessments.find((a) => a.id === selectedAssessmentId) ||
    assessments[0] ||
    null;

  // =========================================================================
  // Loading State
  // =========================================================================
  if (loading) {
    return (
      <div className="space-y-6 pb-12">
        <div className="h-6 w-40 animate-pulse rounded bg-slate-200" />
        <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm space-y-6">
          <div className="h-8 w-64 animate-pulse rounded bg-slate-200" />
          <div className="grid gap-4 sm:grid-cols-4">
            {[1, 2, 3, 4].map((i) => (
              <div
                key={i}
                className="h-20 animate-pulse rounded-xl bg-slate-100"
              />
            ))}
          </div>
        </div>
        <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm">
          <div className="h-6 w-48 animate-pulse rounded bg-slate-200 mb-4" />
          <div className="grid gap-4 sm:grid-cols-2">
            {[1, 2].map((i) => (
              <div
                key={i}
                className="h-24 animate-pulse rounded-xl bg-slate-100"
              />
            ))}
          </div>
        </div>
      </div>
    );
  }

  // =========================================================================
  // Error State
  // =========================================================================
  if (error || !claim) {
    return (
      <div className="space-y-6 pb-12">
        <Link
          to="/adjuster"
          className="inline-flex items-center gap-2 text-sm font-semibold text-slate-600 hover:text-slate-900 transition"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to Assigned Claims Queue</span>
        </Link>

        <div
          role="alert"
          className="flex items-start gap-4 rounded-2xl border border-red-200 bg-red-50 p-6 shadow-sm"
        >
          <AlertCircle className="mt-0.5 h-6 w-6 shrink-0 text-red-600" />
          <div className="flex-1">
            <h2 className="text-base font-bold text-red-900">
              Claim Access Restricted
            </h2>
            <p className="mt-1 text-sm text-red-700">
              {error || 'Claim not found or not assigned.'}
            </p>
            <div className="mt-4">
              <Link
                to="/adjuster"
                className="rounded-lg bg-red-700 px-4 py-2 text-xs font-semibold text-white shadow hover:bg-red-800"
              >
                Return to Claims Queue
              </Link>
            </div>
          </div>
        </div>
      </div>
    );
  }

  // =========================================================================
  // Main Claim Review Workspace
  // =========================================================================
  return (
    <div className="space-y-8 pb-12">
      {/* ================================================================ */}
      {/* TOP NAV & ACTIONS                                                */}
      {/* ================================================================ */}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
        <Link
          to="/adjuster"
          className="inline-flex items-center gap-2 text-sm font-semibold text-slate-600 hover:text-blue-600 transition"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to Assigned Claims Queue</span>
        </Link>

        <button
          type="button"
          onClick={loadData}
          className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-3.5 py-1.5 text-xs font-semibold text-slate-700 shadow-sm transition hover:bg-slate-50 hover:text-slate-900"
        >
          <RotateCw className="h-3.5 w-3.5" />
          <span>Refresh All Sections</span>
        </button>
      </div>

      {/* ================================================================ */}
      {/* SECTION A: CLAIM OVERVIEW                                        */}
      {/* ================================================================ */}
      <div className="rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm sm:p-8">
        <div className="flex flex-col gap-6 lg:flex-row lg:items-start lg:justify-between">
          <div className="space-y-3">
            <div className="flex flex-wrap items-center gap-3">
              <span className="font-mono text-xl font-bold tracking-tight text-slate-900 sm:text-2xl">
                {claim.claimNumber}
              </span>

              <span
                className={`inline-block rounded-full border px-3 py-1 text-xs font-semibold uppercase tracking-wider ${getClaimStatusBadge(
                  claim.status
                )}`}
              >
                {(claim.status || '—').replace(/_/g, ' ')}
              </span>

              <span className="rounded-md bg-amber-50 px-2.5 py-0.5 text-xs font-semibold text-amber-800 border border-amber-200">
                Claim Review Workspace
              </span>
            </div>

            <p className="text-xs text-slate-500">
              Policy ID:{' '}
              <strong className="text-slate-700 font-mono">
                #{claim.policyId}
              </strong>{' '}
              · Incident Date: {formatDateTime(claim.incidentDate)}
              {claim.assignedAdjusterId && (
                <>
                  {' '}
                  · Assigned Adjuster ID:{' '}
                  <strong className="text-slate-700 font-mono">
                    #{claim.assignedAdjusterId}
                  </strong>
                </>
              )}
            </p>
          </div>

          {/* Quick Metrics */}
          <div className="flex flex-wrap items-center gap-4 border-t border-slate-100 pt-4 lg:border-t-0 lg:pt-0">
            <div className="rounded-xl border border-slate-100 bg-slate-50 p-4 min-w-[150px]">
              <span className="text-[10px] uppercase font-semibold text-slate-400 block">
                Reported Loss
              </span>
              <span className="text-lg font-bold text-slate-900">
                {formatCurrency(claim.reportedLoss)}
              </span>
            </div>

            <div className="rounded-xl border border-slate-100 bg-slate-50 p-4 min-w-[150px]">
              <span className="text-[10px] uppercase font-semibold text-slate-400 block">
                Evidence Attached
              </span>
              <span className="text-lg font-bold text-indigo-700">
                {evidenceList.length} files
              </span>
            </div>

            <div className="rounded-xl border border-slate-100 bg-slate-50 p-4 min-w-[150px]">
              <span className="text-[10px] uppercase font-semibold text-slate-400 block">
                AI Assessments
              </span>
              <span className="text-lg font-bold text-purple-700">
                {assessments.length}
              </span>
            </div>
          </div>
        </div>

        {/* Location & Description */}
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

        {/* Claim Metadata Row */}
        <div className="mt-4 border-t border-slate-100 pt-4 grid gap-4 sm:grid-cols-4">
          <div>
            <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-400 block">
              Claim ID
            </span>
            <span className="text-sm font-bold text-slate-900 font-mono">
              #{claim.id}
            </span>
          </div>
          <div>
            <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-400 block">
              Incident Date
            </span>
            <span className="text-sm font-medium text-slate-700 flex items-center gap-1">
              <Calendar className="h-3.5 w-3.5 text-slate-400" />
              {formatDate(claim.incidentDate)}
            </span>
          </div>
          <div>
            <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-400 block">
              Assigned Adjuster
            </span>
            <span className="text-sm font-medium text-slate-700 flex items-center gap-1">
              <User className="h-3.5 w-3.5 text-slate-400" />
              {claim.assignedAdjusterId
                ? `Adjuster #${claim.assignedAdjusterId}`
                : 'Unassigned'}
            </span>
          </div>
          <div>
            <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-400 block">
              Current Status
            </span>
            <span
              className={`inline-block rounded-full border px-2.5 py-0.5 text-[10px] font-semibold uppercase tracking-wider mt-0.5 ${getClaimStatusBadge(
                claim.status
              )}`}
            >
              {(claim.status || '—').replace(/_/g, ' ')}
            </span>
          </div>
        </div>
      </div>

      {/* ================================================================ */}
      {/* 2. POLICY & VEHICLE INFORMATION                                  */}
      {/* ================================================================ */}
      <PolicyVehicleSection policyId={claim.policyId} />

      {/* ================================================================ */}
      {/* 3. CLAIM EVIDENCE & AI ANALYSIS QUEUE                            */}
      {/* ================================================================ */}
      <EvidenceSection
        evidenceList={evidenceList}
        assessments={assessments}
        triggeringId={triggeringId}
        downloadingId={downloadingId}
        onTriggerAssessment={handleTriggerAssessment}
        onDownloadEvidence={handleDownloadEvidence}
        onSelectAssessment={setSelectedAssessmentId}
      />

      {/* ================================================================ */}
      {/* 4. AI DAMAGE ASSESSMENT RESULTS                                  */}
      {/* ================================================================ */}
      <div className="space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-2">
          <div className="flex items-center gap-2">
            <Sparkles className="h-5 w-5 text-indigo-600" />
            <h2 className="text-lg font-bold text-slate-900">
              AI Damage Assessment Results
            </h2>
            <span className="rounded-full bg-indigo-100 px-2.5 py-0.5 text-xs font-semibold text-indigo-800">
              {assessments.length}{' '}
              {assessments.length === 1 ? 'assessment' : 'assessments'}
            </span>
          </div>

          {/* Historical Assessment Selector (if multiple) */}
          {assessments.length > 1 && (
            <div className="flex items-center gap-2 text-xs">
              <History className="h-4 w-4 text-slate-400" />
              <span className="text-slate-500 font-medium">
                Select Evaluation:
              </span>
              <select
                value={selectedAssessmentId || ''}
                onChange={(e) =>
                  setSelectedAssessmentId(Number(e.target.value))
                }
                className="rounded-lg border border-slate-300 bg-white py-1 px-2.5 text-xs text-slate-800 font-medium focus:border-indigo-600 focus:outline-none"
              >
                {assessments.map((a, i) => (
                  <option key={a.id} value={a.id}>
                    #{a.id} · {a.severity || 'EVAL'} ·{' '}
                    {formatDateTime(a.createdAt)} {i === 0 ? '(Latest)' : ''}
                  </option>
                ))}
              </select>
            </div>
          )}
        </div>

        {/* Feedback Alerts from Trigger */}
        {triggerError && (
          <div className="flex items-start gap-2.5 rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-800">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-red-600" />
            <div className="flex-1">
              <p className="font-semibold">AI Assessment Request Failed</p>
              <p className="mt-0.5">{triggerError}</p>
            </div>
          </div>
        )}

        {triggerSuccess && (
          <div className="flex items-start gap-2.5 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-xs text-emerald-800">
            <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600" />
            <div className="flex-1">
              <p className="font-semibold">Inference Succeeded</p>
              <p className="mt-0.5">{triggerSuccess}</p>
            </div>
          </div>
        )}

        {/* Active Assessment Display Card or Empty State */}
        {activeAssessment ? (
          <AssessmentResultCard
            assessment={activeAssessment}
            evidenceList={evidenceList}
          />
        ) : (
          <div className="rounded-2xl border border-dashed border-slate-300 bg-white p-10 text-center shadow-sm space-y-3">
            <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-xl bg-indigo-50 text-indigo-600">
              <Cpu className="h-6 w-6" />
            </div>
            <h3 className="text-sm font-bold text-slate-900">
              No AI Damage Assessments Yet
            </h3>
            <p className="text-xs text-slate-500 max-w-md mx-auto">
              Select an uploaded damage photo from the evidence queue above and
              click <strong>&quot;Run AI Damage Assessment&quot;</strong> to
              evaluate vehicle damage using the trained Roboflow vision model.
            </p>
          </div>
        )}
      </div>

      {/* Historical AI Assessments Log */}
      {assessments.length > 0 && (
        <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm sm:p-8 space-y-4">
          <div className="flex items-center gap-2 border-b border-slate-100 pb-4">
            <History className="h-4 w-4 text-slate-500" />
            <h3 className="text-sm font-bold text-slate-900">
              Historical AI Assessments Log
            </h3>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-slate-50 text-[10px] font-semibold uppercase tracking-wider text-slate-500 border-b border-slate-200">
                <tr>
                  <th className="py-2.5 px-3">ID</th>
                  <th className="py-2.5 px-3">Evidence</th>
                  <th className="py-2.5 px-3">Severity</th>
                  <th className="py-2.5 px-3">Confidence</th>
                  <th className="py-2.5 px-3">Model</th>
                  <th className="py-2.5 px-3">Status</th>
                  <th className="py-2.5 px-3">Date</th>
                  <th className="py-2.5 px-3 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 text-slate-700">
                {assessments.map((a) => {
                  const sMeta = DAMAGE_SEVERITY_META[a.severity];
                  const isSelected = a.id === selectedAssessmentId;

                  return (
                    <tr
                      key={a.id}
                      className={`hover:bg-slate-50/80 transition ${
                        isSelected ? 'bg-indigo-50/40 font-semibold' : ''
                      }`}
                    >
                      <td className="py-2.5 px-3 font-mono">#{a.id}</td>
                      <td className="py-2.5 px-3">
                        Evidence #{a.evidenceId}
                      </td>
                      <td className="py-2.5 px-3">
                        <span
                          className={`rounded-full border px-2 py-0.5 text-[9px] font-bold uppercase ${
                            sMeta?.badge || 'bg-slate-100 text-slate-700'
                          }`}
                        >
                          {a.severity || 'UNKNOWN'}
                        </span>
                      </td>
                      <td className="py-2.5 px-3 font-mono text-indigo-700">
                        {a.confidence != null
                          ? `${(a.confidence * 100).toFixed(1)}%`
                          : '—'}
                      </td>
                      <td className="py-2.5 px-3 text-slate-500">
                        {a.modelName || 'car-damage'}
                      </td>
                      <td className="py-2.5 px-3 font-medium text-[11px]">
                        {a.assessmentStatus}
                      </td>
                      <td className="py-2.5 px-3 text-slate-400">
                        {formatDateTime(a.createdAt)}
                      </td>
                      <td className="py-2.5 px-3 text-right">
                        <button
                          type="button"
                          onClick={() => setSelectedAssessmentId(a.id)}
                          className="font-semibold text-indigo-600 hover:text-indigo-800"
                        >
                          {isSelected ? 'Viewing' : 'Inspect'}
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* ================================================================ */}
      {/* 5. ACTIVITIES & INVESTIGATION                                    */}
      {/* ================================================================ */}
      <ActivitiesSection
        claim={claim}
        activities={activities}
        loading={activitiesLoading}
        user={user}
        onRefresh={loadActivities}
        onOpenCreateModal={() => {
          setActivityFeedbackError('');
          setIsActivityModalOpen(true);
        }}
        onUpdateStatus={handleUpdateActivityStatus}
        actionLoadingId={activityActionLoadingId}
        feedbackSuccess={activityFeedbackSuccess}
        feedbackError={activityFeedbackError}
        onClearFeedback={() => {
          setActivityFeedbackSuccess('');
          setActivityFeedbackError('');
        }}
      />

      {/* ================================================================ */}
      {/* 6. CLAIM DETERMINATION & ADJUDICATION                            */}
      {/* ================================================================ */}
      <ClaimDecisionSection
        claim={claim}
        decisions={decisions}
        decisionsLoading={decisionsLoading}
        user={user}
        onOpenModal={handleOpenDecisionModal}
        onStartReview={handleStartReview}
        statusUpdating={statusUpdating}
        decisionSuccess={decisionSuccess}
        decisionError={decisionError}
        onClearFeedback={() => {
          setDecisionSuccess('');
          setDecisionError('');
        }}
        onRefresh={loadData}
      />

      {/* ================================================================ */}
      {/* 7. SETTLEMENT & PAYOUT MANAGEMENT (Stage 5I)                     */}
      {/* ================================================================ */}
      <SettlementPayoutSection
        claim={claim}
        settlement={settlement}
        loading={settlementLoading}
        user={user}
        onRefreshSettlement={loadSettlement}
        onCreateSettlement={handleCreateSettlement}
        onOpenPayoutModal={() => {
          setPayoutError('');
          setIsPayoutModalOpen(true);
        }}
        settlementCreating={settlementCreating}
        feedbackSuccess={settlementFeedbackSuccess}
        feedbackError={settlementFeedbackError}
        onClearFeedback={() => {
          setSettlementFeedbackSuccess('');
          setSettlementFeedbackError('');
        }}
      />

      {/* ================================================================ */}
      {/* 8. CLAIM CLOSURE & FINALIZATION (Stage 5J)                       */}
      {/* ================================================================ */}
      <ClaimClosureSection
        claim={claim}
        settlement={settlement}
        user={user}
        onOpenCloseModal={() => {
          setClosureError('');
          setIsCloseModalOpen(true);
        }}
        closureSuccess={closureSuccess}
        closureError={closureError}
        onClearFeedback={() => {
          setClosureSuccess('');
          setClosureError('');
        }}
      />

      {/* ================================================================ */}
      {/* MODALS                                                           */}
      {/* ================================================================ */}
      {/* Create Activity Modal */}
      <CreateActivityModal
        isOpen={isActivityModalOpen}
        onClose={() => {
          if (!activitySubmitting) {
            setIsActivityModalOpen(false);
          }
        }}
        onSubmit={handleCreateActivity}
        submitting={activitySubmitting}
        claim={claim}
        user={user}
      />

      {/* Decision Confirmation Modal */}
      <DecisionConfirmationModal
        isOpen={isDecisionModalOpen}
        decisionType={decisionModalType}
        claim={claim}
        reason={decisionReason}
        setReason={setDecisionReason}
        validationError={decisionModalError}
        submitting={submittingDecision}
        onConfirm={handleConfirmDecision}
        onClose={() => {
          if (!submittingDecision) {
            setIsDecisionModalOpen(false);
            setDecisionModalError('');
          }
        }}
      />

      {/* Payout Confirmation Modal (Stage 5I) */}
      <PayoutConfirmationModal
        isOpen={isPayoutModalOpen}
        claim={claim}
        settlement={settlement}
        simulateFailure={simulateFailure}
        setSimulateFailure={setSimulateFailure}
        submitting={payoutSubmitting}
        error={payoutError}
        onConfirm={handleInitiatePayout}
        onClose={() => {
          if (!payoutSubmitting) {
            setIsPayoutModalOpen(false);
            setPayoutError('');
          }
        }}
      />

      {/* Close Claim Confirmation Modal (Stage 5J) */}
      <CloseClaimConfirmationModal
        isOpen={isCloseModalOpen}
        claim={claim}
        settlement={settlement}
        submitting={closureSubmitting}
        error={closureError}
        onConfirm={handleCloseClaim}
        onClose={() => {
          if (!closureSubmitting) {
            setIsCloseModalOpen(false);
            setClosureError('');
          }
        }}
      />
    </div>
  );
}



export default AdjusterClaimDetailPage;

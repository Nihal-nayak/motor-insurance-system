import { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertCircle,
  AlertTriangle,
  Car,
  CheckCircle2,
  ChevronRight,
  ClipboardList,
  FileText,
  Loader2,
  MapPin,
  Shield,
  ShieldAlert,
  TriangleAlert,
} from 'lucide-react';
import { policyApi } from '../../api/policyApi';
import { vehicleApi } from '../../api/vehicleApi';
import { claimApi } from '../../api/claimApi';
import { COVERAGE_TYPES, STORAGE_KEYS } from '../../utils/constants';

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
 * Formats a LocalDateTime string from the backend (e.g. "2026-11-20T16:45:00")
 * into a readable display string.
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
 * Returns a human-readable label for a coverage type string.
 */
function coverageLabel(type) {
  switch (type) {
    case COVERAGE_TYPES.COMPREHENSIVE:
      return 'Comprehensive Cover';
    case COVERAGE_TYPES.THIRD_PARTY:
      return 'Third-Party Liability';
    case COVERAGE_TYPES.ZERO_DEPRECIATION:
      return 'Zero Depreciation';
    case COVERAGE_TYPES.OWN_DAMAGE:
      return 'Standalone Own Damage';
    default:
      return type || '—';
  }
}

/**
 * Returns the CSS badge classes for a claim status string.
 */
function claimStatusBadge(status) {
  switch ((status || '').toUpperCase()) {
    case 'FNOL_RECEIVED':
      return 'bg-blue-50 text-blue-700 border-blue-200';
    case 'UNDER_REVIEW':
      return 'bg-amber-50 text-amber-700 border-amber-200';
    case 'APPROVED':
      return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    case 'REJECTED':
      return 'bg-red-50 text-red-700 border-red-200';
    default:
      return 'bg-slate-100 text-slate-700 border-slate-200';
  }
}

/**
 * Converts a date-time string from an <input type="datetime-local"> to the
 * exact format expected by Spring Boot's LocalDateTime deserialization:
 * "YYYY-MM-DDTHH:mm:ss" (no timezone offset, no milliseconds).
 *
 * Browser datetime-local inputs produce "YYYY-MM-DDTHH:mm" (without seconds).
 * Appending ":00" if seconds are absent gives Spring Boot what it needs.
 *
 * @param {string} datetimeLocalValue - value from <input type="datetime-local">
 * @returns {string} - ISO local datetime string with seconds
 */
function toLocalDateTimeString(datetimeLocalValue) {
  if (!datetimeLocalValue) return '';
  // "YYYY-MM-DDTHH:mm" → "YYYY-MM-DDTHH:mm:ss"
  return datetimeLocalValue.length === 16
    ? `${datetimeLocalValue}:00`
    : datetimeLocalValue;
}

/**
 * Builds the datetime-local input's max attribute value (now, truncated to minute).
 * Used to prevent selecting future dates on the incident date/time field.
 */
function nowForDatetimeInput() {
  const now = new Date();
  // Format as "YYYY-MM-DDTHH:mm"
  const pad = (n) => String(n).padStart(2, '0');
  return (
    `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}` +
    `T${pad(now.getHours())}:${pad(now.getMinutes())}`
  );
}

// ---------------------------------------------------------------------------
// Claim number localStorage helpers
// ---------------------------------------------------------------------------

/**
 * Reads the array of submitted claim numbers from localStorage.
 * Returns an empty array if the key is absent or the value is invalid.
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
 * Appends a new claim number to localStorage, avoiding duplicates.
 * Does not store any personal information or authentication tokens.
 *
 * @param {string} claimNumber - e.g. "CLM-20261120-A1B2C3D4"
 */
function storeClaimNumber(claimNumber) {
  if (!claimNumber) return;
  const existing = readStoredClaimNumbers();
  if (existing.includes(claimNumber)) return; // No duplicate
  localStorage.setItem(
    STORAGE_KEYS.SUBMITTED_CLAIM_NUMBERS,
    JSON.stringify([...existing, claimNumber])
  );
}

// ---------------------------------------------------------------------------
// Incident type options (backend accepts any non-blank string; common values)
// ---------------------------------------------------------------------------
const INCIDENT_TYPE_OPTIONS = [
  { value: 'ACCIDENT', label: 'Accident / Collision' },
  { value: 'THEFT',    label: 'Theft / Attempted Theft' },
];

// ---------------------------------------------------------------------------
// Standalone Sub-components (declared outside to satisfy react-hooks/static-components)
// ---------------------------------------------------------------------------

/** Page heading */
function PageHeader() {
  return (
    <div className="flex items-start gap-4">
      <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-xl bg-blue-600 text-white shadow-sm">
        <ShieldAlert className="h-6 w-6" />
      </div>
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
          Report a Claim
        </h1>
        <p className="mt-1 text-sm text-slate-500">
          First Notice of Loss (FNOL) — MotorSure Claims Portal
        </p>
      </div>
    </div>
  );
}

/** Form section card */
function FormSection({ icon, title, subtitle, children }) {
  return (
    <div className="rounded-2xl border border-slate-200 bg-white shadow-sm overflow-hidden">
      {/* Section header */}
      <div className="flex items-center gap-3 border-b border-slate-100 bg-slate-50/60 px-6 py-4">
        <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-blue-50 text-blue-600">
          {icon}
        </div>
        <div>
          <h2 className="text-sm font-bold text-slate-900">{title}</h2>
          {subtitle && <p className="text-xs text-slate-500">{subtitle}</p>}
        </div>
      </div>
      {/* Section body */}
      <div className="space-y-5 p-6">{children}</div>
    </div>
  );
}

/** Info row for the success panel */
function InfoRow({ label, children }) {
  return (
    <div className="rounded-lg border border-slate-100 bg-slate-50 p-3">
      <p className="text-xs font-semibold uppercase tracking-wider text-slate-400">
        {label}
      </p>
      <div className="mt-1 text-sm font-medium text-slate-900">{children}</div>
    </div>
  );
}

/** Red asterisk for required fields */
function RequiredMark() {
  return <span className="ml-0.5 text-red-500">*</span>;
}

/** Field validation error message */
function FieldError({ error }) {
  if (!error) return null;
  return (
    <p className="mt-1 flex items-center gap-1 text-xs text-red-600">
      <AlertCircle className="h-3.5 w-3.5 shrink-0" />
      {error}
    </p>
  );
}

// ---------------------------------------------------------------------------
// Main page component
// ---------------------------------------------------------------------------

/**
 * ReportClaimPage — MotorSure Stage 5A
 *
 * Implements the FNOL (First Notice of Loss) claim registration form for
 * the authenticated POLICYHOLDER role.
 *
 * Data flow:
 * 1. Load policyholder's active policies (GET /api/policies/my).
 * 2. Load policyholder's vehicles (GET /api/vehicles/my).
 * 3. When a policy is selected, resolve its associated vehicle from the map.
 * 4. Display only the coverage types that exist on the selected policy
 *    (from PolicyResponseDto.coverages[].coverageType).
 * 5. On submit, POST /api/claims with the exact CreateClaimRequestDto fields.
 * 6. On success (HTTP 201), store the claim number in localStorage and show
 *    the confirmation panel.
 */
export function ReportClaimPage() {
  // ---- Data loading state ----
  const [policies, setPolicies] = useState([]);
  const [vehicles, setVehicles] = useState([]);
  const [loadingData, setLoadingData] = useState(true);
  const [loadError, setLoadError] = useState('');

  // ---- Form field state ----
  const [selectedPolicyNumber, setSelectedPolicyNumber] = useState('');
  const [incidentType, setIncidentType] = useState('');
  const [coverageType, setCoverageType] = useState('');
  const [incidentDate, setIncidentDate] = useState('');
  const [incidentLocation, setIncidentLocation] = useState('');
  const [incidentDescription, setIncidentDescription] = useState('');
  const [reportedLoss, setReportedLoss] = useState('');

  // ---- Submission state ----
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState('');
  const [successResult, setSuccessResult] = useState(null); // ClaimRegistrationResponseDto

  // ---- Field-level validation errors ----
  const [fieldErrors, setFieldErrors] = useState({});

  // ---------------------------------------------------------------------------
  // Data fetching
  // ---------------------------------------------------------------------------

  const handleRetry = useCallback(async () => {
    setLoadingData(true);
    setLoadError('');

    const [policiesResult, vehiclesResult] = await Promise.allSettled([
      policyApi.getMyPolicies(),
      vehicleApi.getMyVehicles(),
    ]);

    let policiesList = [];
    let vehiclesList = [];

    if (policiesResult.status === 'fulfilled') {
      policiesList = Array.isArray(policiesResult.value) ? policiesResult.value : [];
    } else {
      setLoadError(
        policiesResult.reason?.userMessage ||
          'Unable to load your policies. Please check your connection or try again later.'
      );
    }

    if (vehiclesResult.status === 'fulfilled') {
      vehiclesList = Array.isArray(vehiclesResult.value) ? vehiclesResult.value : [];
    }

    setPolicies(policiesList);
    setVehicles(vehiclesList);
    setLoadingData(false);
  }, []);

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
        setLoadError(
          policiesResult.reason?.userMessage ||
            'Unable to load your policies. Please check your connection or try again later.'
        );
      }

      if (vehiclesResult.status === 'fulfilled') {
        setVehicles(Array.isArray(vehiclesResult.value) ? vehiclesResult.value : []);
      }

      setLoadingData(false);
    }

    fetchInitialData();

    return () => {
      isMounted = false;
    };
  }, []);

  // ---------------------------------------------------------------------------
  // Derived state
  // ---------------------------------------------------------------------------

  // Filter to only ACTIVE policies.
  const activePolicies = policies.filter(
    (p) => (p.status || '').toUpperCase() === 'ACTIVE'
  );

  // Build a vehicle lookup map keyed by vehicleId (number).
  const vehicleMap = new Map();
  vehicles.forEach((v) => {
    if (v.vehicleId != null) {
      vehicleMap.set(v.vehicleId, v);
    }
  });

  // Resolve the currently selected policy object.
  const selectedPolicy = activePolicies.find(
    (p) => p.policyNumber === selectedPolicyNumber
  ) || null;

  // Resolve the vehicle associated with the selected policy.
  // PolicyResponseDto.vehicleId is a Long that links to VehicleResponseDto.vehicleId.
  const selectedVehicle = selectedPolicy
    ? vehicleMap.get(selectedPolicy.vehicleId) || null
    : null;

  // Extract coverage types available on the selected policy.
  // PolicyResponseDto.coverages is List<CoverageResponseDto> where each has .coverageType (string).
  const availableCoverageTypes =
    selectedPolicy && Array.isArray(selectedPolicy.coverages)
      ? selectedPolicy.coverages
          .map((c) => c.coverageType)
          .filter(Boolean)
      : [];

  // ---------------------------------------------------------------------------
  // Policy select handler (resets dependent coverage and errors)
  // ---------------------------------------------------------------------------
  const handlePolicyChange = (e) => {
    const value = e.target.value;
    setSelectedPolicyNumber(value);
    setCoverageType('');
    setFieldErrors((prev) => {
      const next = { ...prev };
      delete next.policyNumber;
      delete next.coverageType;
      return next;
    });
  };

  // ---------------------------------------------------------------------------
  // Validation
  // ---------------------------------------------------------------------------

  function validate() {
    const errors = {};

    if (!selectedPolicyNumber)
      errors.policyNumber = 'Please select an active policy.';

    if (!incidentDate)
      errors.incidentDate = 'Incident date and time is required.';
    else if (new Date(incidentDate) > new Date())
      errors.incidentDate = 'Incident date cannot be in the future.';

    if (!incidentLocation.trim())
      errors.incidentLocation = 'Incident location is required.';

    if (!incidentDescription.trim())
      errors.incidentDescription = 'Incident description is required.';

    if (!incidentType)
      errors.incidentType = 'Please select an incident type.';

    if (!coverageType)
      errors.coverageType = 'Please select the coverage type to claim under.';

    const lossNum = Number(reportedLoss);
    if (!reportedLoss || isNaN(lossNum) || lossNum < 0.01)
      errors.reportedLoss = 'Reported loss must be at least ₹0.01.';

    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  }

  // ---------------------------------------------------------------------------
  // Form submission
  // ---------------------------------------------------------------------------

  async function handleSubmit(e) {
    e.preventDefault();
    setSubmitError('');

    if (!validate()) return;

    // Guard: vehicleId must be resolvable.
    if (!selectedVehicle) {
      setSubmitError(
        'Could not resolve the vehicle associated with this policy. ' +
          'Please refresh the page and try again.'
      );
      return;
    }

    // Build the exact CreateClaimRequestDto payload.
    // incidentDate: browser datetime-local gives "YYYY-MM-DDTHH:mm"; append ":00" for seconds.
    const payload = {
      policyNumber: selectedPolicy.policyNumber,
      vehicleId: selectedVehicle.vehicleId,
      incidentDate: toLocalDateTimeString(incidentDate),
      incidentLocation: incidentLocation.trim(),
      incidentDescription: incidentDescription.trim(),
      incidentType: incidentType,
      coverageType: coverageType,
      reportedLoss: parseFloat(Number(reportedLoss).toFixed(2)),
    };

    setSubmitting(true);
    try {
      // POST /api/claims → ClaimRegistrationResponseDto
      const result = await claimApi.createClaim(payload);

      // Store the returned claim number in localStorage (no personal data).
      if (result?.claim?.claimNumber) {
        storeClaimNumber(result.claim.claimNumber);
      }

      setSuccessResult(result);
    } catch (err) {
      console.error('FNOL submission failed:', err);
      setSubmitError(
        err.userMessage ||
          err.response?.data?.message ||
          'Failed to submit the claim. Please try again.'
      );
    } finally {
      setSubmitting(false);
    }
  }

  // ---------------------------------------------------------------------------
  // Reset form to file another claim
  // ---------------------------------------------------------------------------
  function handleResetForm() {
    setSuccessResult(null);
    setSelectedPolicyNumber('');
    setIncidentType('');
    setCoverageType('');
    setIncidentDate('');
    setIncidentLocation('');
    setIncidentDescription('');
    setReportedLoss('');
    setSubmitError('');
    setFieldErrors({});
  }

  // ---------------------------------------------------------------------------
  // Loading skeleton
  // ---------------------------------------------------------------------------
  if (loadingData) {
    return (
      <div className="space-y-6 pb-12">
        <div className="flex items-center gap-3">
          <div className="h-10 w-10 animate-pulse rounded-xl bg-slate-200" />
          <div className="space-y-1">
            <div className="h-5 w-48 animate-pulse rounded bg-slate-200" />
            <div className="h-3 w-72 animate-pulse rounded bg-slate-100" />
          </div>
        </div>
        <div className="rounded-2xl border border-slate-200 bg-white p-8 shadow-sm space-y-5">
          {[1, 2, 3, 4].map((i) => (
            <div key={i} className="space-y-2">
              <div className="h-3 w-24 animate-pulse rounded bg-slate-200" />
              <div className="h-10 w-full animate-pulse rounded-lg bg-slate-100" />
            </div>
          ))}
        </div>
      </div>
    );
  }

  // ---------------------------------------------------------------------------
  // Data load error
  // ---------------------------------------------------------------------------
  if (loadError) {
    return (
      <div className="space-y-6 pb-12">
        <PageHeader />
        <div
          role="alert"
          className="flex items-start gap-4 rounded-2xl border border-red-200 bg-red-50 p-6 shadow-sm"
        >
          <AlertCircle className="mt-0.5 h-6 w-6 shrink-0 text-red-600" />
          <div className="flex-1">
            <p className="font-semibold text-red-900">Unable to load your data</p>
            <p className="mt-1 text-sm text-red-700">{loadError}</p>
          </div>
          <button
            type="button"
            onClick={handleRetry}
            className="rounded-lg border border-red-300 bg-white px-4 py-2 text-sm font-semibold text-red-700 shadow-sm hover:bg-red-50"
          >
            Retry
          </button>
        </div>
      </div>
    );
  }

  // ---------------------------------------------------------------------------
  // No active policies
  // ---------------------------------------------------------------------------
  if (activePolicies.length === 0) {
    return (
      <div className="space-y-6 pb-12">
        <PageHeader />
        <div className="rounded-2xl border border-amber-200 bg-amber-50 p-8 text-center shadow-sm">
          <div className="mx-auto mb-4 flex h-14 w-14 items-center justify-center rounded-2xl bg-amber-100 text-amber-600">
            <ShieldAlert className="h-7 w-7" />
          </div>
          <h2 className="text-lg font-bold text-amber-900">
            No Active Policy Found
          </h2>
          <p className="mx-auto mt-2 max-w-sm text-sm text-amber-700">
            You need at least one <strong>ACTIVE</strong> insurance policy to report a
            claim. Please{' '}
            <Link
              to="/policyholder/quote"
              className="font-semibold underline underline-offset-2"
            >
              get a quote and purchase a policy
            </Link>{' '}
            first.
          </p>
          <Link
            to="/policyholder"
            className="mt-5 inline-flex items-center gap-2 rounded-xl bg-amber-700 px-5 py-2.5 text-sm font-semibold text-white shadow hover:bg-amber-800 transition"
          >
            Back to Dashboard
          </Link>
        </div>
      </div>
    );
  }

  // ---------------------------------------------------------------------------
  // Success confirmation panel
  // ---------------------------------------------------------------------------
  if (successResult) {
    const claim = successResult.claim || {};
    const validation = successResult.policyValidation || {};

    return (
      <div className="space-y-6 pb-12">
        <PageHeader />
        <div className="rounded-2xl border border-emerald-200 bg-white shadow-sm overflow-hidden">
          {/* Green header band */}
          <div className="bg-emerald-600 px-8 py-6 text-white">
            <div className="flex items-center gap-3">
              <div className="flex h-12 w-12 items-center justify-center rounded-full bg-white/20">
                <CheckCircle2 className="h-7 w-7" />
              </div>
              <div>
                <p className="text-sm font-medium text-emerald-100">
                  Claim Successfully Registered
                </p>
                <h2 className="text-xl font-bold tracking-tight">
                  FNOL Submitted
                </h2>
              </div>
            </div>
          </div>

          {/* Claim details */}
          <div className="p-8 space-y-6">
            {/* Claim Number — prominent */}
            <div className="rounded-xl border border-emerald-200 bg-emerald-50 p-5 text-center">
              <p className="text-xs font-semibold uppercase tracking-widest text-emerald-700">
                Your Claim Number
              </p>
              <p className="mt-1 font-mono text-2xl font-bold tracking-wider text-emerald-900">
                {claim.claimNumber || '—'}
              </p>
              <p className="mt-1 text-xs text-emerald-600">
                Save this number to track your claim
              </p>
            </div>

            {/* Status + details grid */}
            <div className="grid gap-4 sm:grid-cols-2">
              <InfoRow label="Claim Status">
                <span
                  className={`inline-block rounded-full border px-2.5 py-0.5 text-xs font-semibold uppercase tracking-wider ${claimStatusBadge(claim.status)}`}
                >
                  {(claim.status || '—').replace(/_/g, ' ')}
                </span>
              </InfoRow>
              <InfoRow label="Reported Loss">
                {formatCurrency(claim.reportedLoss)}
              </InfoRow>
              <InfoRow label="Incident Date">
                {formatDateTime(claim.incidentDate)}
              </InfoRow>
              <InfoRow label="Policy ID">
                #{claim.policyId || '—'}
              </InfoRow>
            </div>

            {/* Policy validation note */}
            {validation.validationMessage && (
              <div className="flex items-start gap-3 rounded-xl border border-blue-200 bg-blue-50 p-4 text-sm text-blue-800">
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-blue-600" />
                <p>{validation.validationMessage}</p>
              </div>
            )}

            <p className="text-sm text-slate-500">
              Your claim has been registered with status{' '}
              <strong className="text-slate-700">FNOL Received</strong>. An
              adjuster will be assigned and will review your claim shortly. You can
              track your claim using the number above.
            </p>

            {/* Actions */}
            <div className="flex flex-wrap gap-3 pt-2">
              <button
                type="button"
                onClick={handleResetForm}
                className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-5 py-2.5 text-sm font-semibold text-slate-700 shadow-sm hover:bg-slate-50 transition"
              >
                File Another Claim
              </button>
              <Link
                to="/policyholder"
                className="inline-flex items-center gap-2 rounded-xl bg-blue-600 px-5 py-2.5 text-sm font-semibold text-white shadow hover:bg-blue-700 transition"
              >
                Back to Dashboard
                <ChevronRight className="h-4 w-4" />
              </Link>
            </div>
          </div>
        </div>
      </div>
    );
  }

  // ---------------------------------------------------------------------------
  // FNOL Form
  // ---------------------------------------------------------------------------
  return (
    <div className="space-y-6 pb-12">
      <PageHeader />

      {/* Intro note */}
      <div className="flex items-start gap-3 rounded-xl border border-blue-200 bg-blue-50 p-4 text-sm text-blue-800">
        <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-blue-600" />
        <p>
          Complete the form below to file a First Notice of Loss (FNOL). All
          fields are required. Only your <strong>active</strong> policies are
          shown.
        </p>
      </div>

      <form onSubmit={handleSubmit} noValidate className="space-y-6">
        {/* ================================================================ */}
        {/* SECTION 1 — Policy & Vehicle                                     */}
        {/* ================================================================ */}
        <FormSection
          icon={<Shield className="h-5 w-5" />}
          title="Policy & Vehicle"
          subtitle="Select the active policy under which you are reporting this claim."
        >
          {/* Policy dropdown */}
          <div>
            <label htmlFor="policyNumber" className="form-label">
              Active Policy <RequiredMark />
            </label>
            <select
              id="policyNumber"
              value={selectedPolicyNumber}
              onChange={handlePolicyChange}
              className={`form-select ${fieldErrors.policyNumber ? 'border-red-400 ring-1 ring-red-400' : ''}`}
              disabled={submitting}
            >
              <option value="">— Select a policy —</option>
              {activePolicies.map((p) => {
                const vehicle = vehicleMap.get(p.vehicleId);
                const vehicleLabel = vehicle
                  ? ` · ${vehicle.make} ${vehicle.model} (${vehicle.registrationNumber})`
                  : '';
                return (
                  <option key={p.policyNumber} value={p.policyNumber}>
                    {p.policyNumber}
                    {vehicleLabel}
                  </option>
                );
              })}
            </select>
            <FieldError error={fieldErrors.policyNumber} />
          </div>

          {/* Associated vehicle (auto-resolved, read-only display) */}
          {selectedPolicy && (
            <div className="mt-4 rounded-xl border border-slate-200 bg-slate-50 p-4">
              <p className="mb-2 text-xs font-semibold uppercase tracking-wider text-slate-500">
                Associated Vehicle
              </p>
              {selectedVehicle ? (
                <div className="flex items-center gap-3">
                  <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-lg bg-indigo-100 text-indigo-600">
                    <Car className="h-5 w-5" />
                  </div>
                  <div>
                    <p className="font-semibold text-slate-900">
                      {selectedVehicle.make} {selectedVehicle.model}{' '}
                      <span className="font-normal text-slate-500">
                        ({selectedVehicle.year})
                      </span>
                    </p>
                    <p className="font-mono text-xs text-slate-500">
                      {selectedVehicle.registrationNumber}
                    </p>
                  </div>
                  <div className="ml-auto text-right">
                    <p className="text-xs text-slate-400">IDV</p>
                    <p className="text-sm font-semibold text-slate-700">
                      {formatCurrency(selectedVehicle.defaultInsuredDeclaredValue)}
                    </p>
                  </div>
                </div>
              ) : (
                <div className="flex items-center gap-2 text-sm text-amber-700">
                  <TriangleAlert className="h-4 w-4" />
                  <span>
                    Vehicle details could not be resolved for this policy. The
                    vehicleId ({selectedPolicy.vehicleId}) may not be in your
                    registered vehicles list.
                  </span>
                </div>
              )}
            </div>
          )}
        </FormSection>

        {/* ================================================================ */}
        {/* SECTION 2 — Incident Details                                     */}
        {/* ================================================================ */}
        <FormSection
          icon={<AlertTriangle className="h-5 w-5" />}
          title="Incident Details"
          subtitle="Provide accurate information about when and where the incident occurred."
        >
          {/* Incident date & time — no future dates allowed */}
          <div>
            <label htmlFor="incidentDate" className="form-label">
              Incident Date &amp; Time <RequiredMark />
            </label>
            <input
              type="datetime-local"
              id="incidentDate"
              value={incidentDate}
              onChange={(e) => setIncidentDate(e.target.value)}
              max={nowForDatetimeInput()}
              className={`form-input ${fieldErrors.incidentDate ? 'border-red-400 ring-1 ring-red-400' : ''}`}
              disabled={submitting}
            />
            <FieldError error={fieldErrors.incidentDate} />
          </div>

          {/* Incident location */}
          <div>
            <label htmlFor="incidentLocation" className="form-label">
              Incident Location <RequiredMark />
            </label>
            <div className="relative">
              <MapPin className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
              <input
                type="text"
                id="incidentLocation"
                value={incidentLocation}
                onChange={(e) => setIncidentLocation(e.target.value)}
                placeholder="e.g. MG Road, Bangalore"
                className={`form-input pl-9 ${fieldErrors.incidentLocation ? 'border-red-400 ring-1 ring-red-400' : ''}`}
                disabled={submitting}
                maxLength={500}
              />
            </div>
            <FieldError error={fieldErrors.incidentLocation} />
          </div>

          {/* Incident type */}
          <div>
            <label htmlFor="incidentType" className="form-label">
              Incident Type <RequiredMark />
            </label>
            <select
              id="incidentType"
              value={incidentType}
              onChange={(e) => setIncidentType(e.target.value)}
              className={`form-select ${fieldErrors.incidentType ? 'border-red-400 ring-1 ring-red-400' : ''}`}
              disabled={submitting}
            >
              <option value="">— Select incident type —</option>
              {INCIDENT_TYPE_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
            <FieldError error={fieldErrors.incidentType} />
          </div>

          {/* Incident description */}
          <div>
            <label htmlFor="incidentDescription" className="form-label">
              Incident Description <RequiredMark />
            </label>
            <textarea
              id="incidentDescription"
              value={incidentDescription}
              onChange={(e) => setIncidentDescription(e.target.value)}
              rows={4}
              placeholder="Describe what happened in detail — the sequence of events, other parties involved, road conditions, etc."
              className={`form-input resize-none ${fieldErrors.incidentDescription ? 'border-red-400 ring-1 ring-red-400' : ''}`}
              disabled={submitting}
              maxLength={2000}
            />
            <div className="mt-1 flex justify-between">
              <FieldError error={fieldErrors.incidentDescription} />
              <span className="ml-auto text-xs text-slate-400">
                {incidentDescription.length}/2000
              </span>
            </div>
          </div>
        </FormSection>

        {/* ================================================================ */}
        {/* SECTION 3 — Coverage & Loss                                      */}
        {/* ================================================================ */}
        <FormSection
          icon={<FileText className="h-5 w-5" />}
          title="Coverage &amp; Reported Loss"
          subtitle="Select the coverage you are claiming under and provide your estimated financial loss."
        >
          {/* Coverage type — derived from selected policy's actual coverages */}
          <div>
            <label htmlFor="coverageType" className="form-label">
              Coverage Type <RequiredMark />
            </label>
            {!selectedPolicy ? (
              <p className="mt-1 rounded-lg border border-slate-200 bg-slate-50 p-3 text-sm text-slate-500">
                Select a policy above to see its available coverage types.
              </p>
            ) : availableCoverageTypes.length === 0 ? (
              <div className="mt-1 flex items-center gap-2 rounded-lg border border-amber-200 bg-amber-50 p-3 text-sm text-amber-700">
                <AlertCircle className="h-4 w-4 shrink-0" />
                No coverage types found on this policy. The policy may not have
                associated coverage records.
              </div>
            ) : (
              <select
                id="coverageType"
                value={coverageType}
                onChange={(e) => setCoverageType(e.target.value)}
                className={`form-select ${fieldErrors.coverageType ? 'border-red-400 ring-1 ring-red-400' : ''}`}
                disabled={submitting}
              >
                <option value="">— Select coverage type —</option>
                {availableCoverageTypes.map((ct) => (
                  <option key={ct} value={ct}>
                    {coverageLabel(ct)}
                  </option>
                ))}
              </select>
            )}
            <FieldError error={fieldErrors.coverageType} />
          </div>

          {/* Reported loss */}
          <div>
            <label htmlFor="reportedLoss" className="form-label">
              Reported Loss (₹) <RequiredMark />
            </label>
            <div className="relative">
              <span className="pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-sm font-medium text-slate-500">
                ₹
              </span>
              <input
                type="number"
                id="reportedLoss"
                value={reportedLoss}
                onChange={(e) => setReportedLoss(e.target.value)}
                placeholder="0.00"
                min="0.01"
                step="0.01"
                className={`form-input pl-7 ${fieldErrors.reportedLoss ? 'border-red-400 ring-1 ring-red-400' : ''}`}
                disabled={submitting}
              />
            </div>
            <p className="mt-1 text-xs text-slate-400">
              Enter your estimated financial loss. The adjuster will verify this
              amount during investigation.
            </p>
            <FieldError error={fieldErrors.reportedLoss} />
          </div>
        </FormSection>

        {/* ================================================================ */}
        {/* Submission error                                                 */}
        {/* ================================================================ */}
        {submitError && (
          <div
            role="alert"
            className="flex items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800"
          >
            <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-red-600" />
            <div>
              <p className="font-semibold">Claim submission failed</p>
              <p className="mt-0.5 text-xs text-red-700">{submitError}</p>
            </div>
          </div>
        )}

        {/* ================================================================ */}
        {/* Submit button                                                    */}
        {/* ================================================================ */}
        <div className="flex flex-wrap items-center justify-between gap-4 rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
          <div>
            <p className="text-sm font-semibold text-slate-900">
              Ready to submit your claim?
            </p>
            <p className="text-xs text-slate-500">
              Ensure all details are accurate before submission.
            </p>
          </div>
          <button
            type="submit"
            disabled={submitting}
            className="inline-flex items-center gap-2.5 rounded-xl bg-blue-600 px-6 py-3 text-sm font-semibold text-white shadow hover:bg-blue-700 disabled:cursor-not-allowed disabled:opacity-60 transition focus:outline-none focus:ring-4 focus:ring-blue-200"
          >
            {submitting ? (
              <>
                <Loader2 className="h-4 w-4 animate-spin" />
                Submitting Claim…
              </>
            ) : (
              <>
                <ClipboardList className="h-4 w-4" />
                Submit FNOL Claim
              </>
            )}
          </button>
        </div>
      </form>
    </div>
  );
}

export default ReportClaimPage;

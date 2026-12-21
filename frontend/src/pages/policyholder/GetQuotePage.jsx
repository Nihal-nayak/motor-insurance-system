import { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import {
  Car,
  Shield,
  Sparkles,
  AlertCircle,
  RotateCw,
  ArrowLeft,
  Calendar,
  Fuel,
  Info,
  Layers,
  Percent,
  Check,
  ChevronRight,
  CreditCard,
  Copy,
  Printer,
  ShieldCheck,
  Building2,
  Lock,
  Wallet,
  AlertTriangle,
  PlusCircle,
} from 'lucide-react';
import { vehicleApi } from '../../api/vehicleApi';
import { quoteApi } from '../../api/quoteApi';
import { policyApi } from '../../api/policyApi';
import {
  COVERAGE_TYPES,
  COVERAGE_DETAILS,
  SIMULATED_PAYMENT_METHODS,
} from '../../utils/constants';

/**
 * Formats a numeric currency amount into INR currency representation.
 *
 * @param {number|string} amount
 * @param {string} [currency='INR']
 * @returns {string}
 */
function formatCurrency(amount, currency = 'INR') {
  if (amount === null || amount === undefined || amount === '') return '—';
  const num = Number(amount);
  if (isNaN(num)) return String(amount);

  try {
    return new Intl.NumberFormat('en-IN', {
      style: 'currency',
      currency: currency || 'INR',
      maximumFractionDigits: 2,
    }).format(num);
  } catch {
    return `₹${num.toLocaleString('en-IN')}`;
  }
}

/**
 * Formats ISO date or date-time into a readable date string.
 *
 * @param {string} dateStr
 * @param {boolean} [includeTime=false]
 * @returns {string}
 */
function formatDate(dateStr, includeTime = false) {
  if (!dateStr) return '—';
  try {
    const d = new Date(dateStr);
    if (isNaN(d.getTime())) return dateStr;

    const options = {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
    };
    if (includeTime) {
      options.hour = '2-digit';
      options.minute = '2-digit';
    }
    return d.toLocaleDateString('en-IN', options);
  } catch {
    return dateStr;
  }
}

/**
 * MotorSure Policy Quote & Issuance Portal (Stage 4A & 4B).
 *
 * Workflow:
 * 1. Step 1: Select registered vehicle from GET /api/vehicles/my.
 * 2. Step 2: Configure coverage plan tier and optional custom IDV.
 * 3. Step 3: Generate actuarial quote via POST /api/quotes.
 * 4. Step 4: Review actuarial breakdown and proceed to simulated checkout.
 * 5. Step 5: Authorize simulated payment via POST /api/quotes/purchase.
 * 6. Step 6: Instant policy issuance confirmation, digital certificate, and printing.
 */
export function GetQuotePage() {
  // Vehicle selection state
  const [vehicles, setVehicles] = useState([]);
  const [vehiclesLoading, setVehiclesLoading] = useState(true);
  const [vehiclesError, setVehiclesError] = useState('');

  // Form input states (Stage 4A)
  const [selectedVehicleId, setSelectedVehicleId] = useState(null);
  const [coverageType, setCoverageType] = useState(COVERAGE_TYPES.COMPREHENSIVE);
  const [isCustomIdv, setIsCustomIdv] = useState(false);
  const [customIdvValue, setCustomIdvValue] = useState('');
  const [idvValidationError, setIdvValidationError] = useState('');

  // Quote calculation state (Stage 4A)
  const [isCalculating, setIsCalculating] = useState(false);
  const [calculationError, setCalculationError] = useState('');
  const [quoteResult, setQuoteResult] = useState(null);

  // Policy purchase & checkout state (Stage 4B)
  const [isCheckoutOpen, setIsCheckoutOpen] = useState(false);
  const [selectedPaymentMethod, setSelectedPaymentMethod] = useState('SIMULATED_NET_BANKING');
  const [simulateFailure, setSimulateFailure] = useState(false);
  const [isPurchasing, setIsPurchasing] = useState(false);
  const [purchaseError, setPurchaseError] = useState('');
  const [purchaseResult, setPurchaseResult] = useState(null);

  // Copy feedback state for clipboard actions
  const [copiedField, setCopiedField] = useState(null);

  /**
   * Copies text to user clipboard with visual feedback.
   */
  const handleCopy = async (text, fieldKey) => {
    try {
      await navigator.clipboard.writeText(text);
      setCopiedField(fieldKey);
      setTimeout(() => setCopiedField(null), 2000);
    } catch (err) {
      console.error('Failed to copy to clipboard', err);
    }
  };

  /**
   * Fetches the policyholder's registered vehicles.
   */
  const loadVehicles = useCallback(async () => {
    setVehiclesLoading(true);
    setVehiclesError('');
    try {
      const data = await vehicleApi.getMyVehicles();
      const list = Array.isArray(data) ? data : [];
      setVehicles(list);

      if (list.length > 0 && !selectedVehicleId) {
        setSelectedVehicleId(list[0].vehicleId);
        if (list[0].defaultInsuredDeclaredValue) {
          setCustomIdvValue(String(list[0].defaultInsuredDeclaredValue));
        }
      }
    } catch (err) {
      console.error('Failed to load vehicles for quote:', err);
      setVehiclesError(
        err.userMessage ||
          err.response?.data?.message ||
          'Failed to load registered vehicles. Please check your connection or try again later.'
      );
    } finally {
      setVehiclesLoading(false);
    }
  }, [selectedVehicleId]);

  // Initial load
  useEffect(() => {
    let isMounted = true;

    async function fetchInitial() {
      try {
        const data = await vehicleApi.getMyVehicles();
        if (!isMounted) return;
        const list = Array.isArray(data) ? data : [];
        setVehicles(list);
        if (list.length > 0) {
          setSelectedVehicleId(list[0].vehicleId);
          if (list[0].defaultInsuredDeclaredValue) {
            setCustomIdvValue(String(list[0].defaultInsuredDeclaredValue));
          }
        }
      } catch (err) {
        if (!isMounted) return;
        setVehiclesError(
          err.userMessage ||
            err.response?.data?.message ||
            'Failed to load registered vehicles.'
        );
      } finally {
        if (isMounted) {
          setVehiclesLoading(false);
        }
      }
    }

    fetchInitial();

    return () => {
      isMounted = false;
    };
  }, []);

  // Currently selected vehicle object
  const selectedVehicle = vehicles.find((v) => v.vehicleId === selectedVehicleId) || null;

  // Handler when user selects a vehicle
  const handleSelectVehicle = (vehicle) => {
    setSelectedVehicleId(vehicle.vehicleId);
    setQuoteResult(null);
    setPurchaseResult(null);
    setIsCheckoutOpen(false);
    setCalculationError('');
    setPurchaseError('');

    if (vehicle.defaultInsuredDeclaredValue) {
      setCustomIdvValue(String(vehicle.defaultInsuredDeclaredValue));
    }
  };

  // Handler when user changes coverage tier
  const handleSelectCoverage = (type) => {
    setCoverageType(type);
    setQuoteResult(null);
    setPurchaseResult(null);
    setIsCheckoutOpen(false);
    setCalculationError('');
    setPurchaseError('');
  };

  // Handler when user toggles custom IDV
  const handleToggleCustomIdv = (checked) => {
    setIsCustomIdv(checked);
    setIdvValidationError('');
    setQuoteResult(null);
    setPurchaseResult(null);
    setIsCheckoutOpen(false);

    if (checked && selectedVehicle?.defaultInsuredDeclaredValue) {
      setCustomIdvValue(String(selectedVehicle.defaultInsuredDeclaredValue));
    }
  };

  // Handler for custom IDV input with inline validation
  const handleCustomIdvChange = (val) => {
    setCustomIdvValue(val);
    setQuoteResult(null);
    setPurchaseResult(null);
    setIsCheckoutOpen(false);

    if (!val || val.trim() === '') {
      setIdvValidationError('Please enter a valid Insured Declared Value (IDV).');
      return;
    }

    const num = Number(val);
    if (isNaN(num) || num <= 0) {
      setIdvValidationError('IDV must be a positive number greater than 0.');
    } else {
      setIdvValidationError('');
    }
  };

  // Generate Quote submission (Stage 4A)
  const handleGenerateQuote = async (e) => {
    e.preventDefault();

    if (!selectedVehicleId) {
      setCalculationError('Please select a registered vehicle.');
      return;
    }

    if (!coverageType) {
      setCalculationError('Please choose a coverage type.');
      return;
    }

    let payloadIdv = null;
    if (isCustomIdv) {
      const num = Number(customIdvValue);
      if (isNaN(num) || num <= 0) {
        setIdvValidationError('IDV must be a positive number greater than 0.');
        return;
      }
      payloadIdv = num;
    }

    setIsCalculating(true);
    setCalculationError('');
    setQuoteResult(null);
    setPurchaseResult(null);
    setIsCheckoutOpen(false);
    setPurchaseError('');

    try {
      const requestPayload = {
        vehicleId: selectedVehicleId,
        coverageType: coverageType,
        insuredDeclaredValue: payloadIdv,
      };

      const quote = await quoteApi.generateQuote(requestPayload);
      setQuoteResult(quote);

      // Scroll smoothly to quote result section
      setTimeout(() => {
        const el = document.getElementById('quote-result-section');
        if (el) {
          el.scrollIntoView({ behavior: 'smooth', block: 'start' });
        }
      }, 100);
    } catch (err) {
      console.error('Quote calculation failed:', err);
      setCalculationError(
        err.userMessage ||
          err.response?.data?.message ||
          'Unable to calculate insurance quote. Please verify vehicle and coverage details.'
      );
    } finally {
      setIsCalculating(false);
    }
  };

  // Open Checkout section (Stage 4B)
  const handleOpenCheckout = () => {
    setIsCheckoutOpen(true);
    setPurchaseError('');

    setTimeout(() => {
      const el = document.getElementById('checkout-issuance-section');
      if (el) {
        el.scrollIntoView({ behavior: 'smooth', block: 'start' });
      }
    }, 100);
  };

  // Policy Purchase & Issuance submission (Stage 4B)
  const handleConfirmPurchase = async (e) => {
    e.preventDefault();

    if (!selectedVehicleId || !quoteResult) {
      setPurchaseError('Valid quote and vehicle selection are required.');
      return;
    }

    setIsPurchasing(true);
    setPurchaseError('');

    try {
      const purchasePayload = {
        vehicleId: selectedVehicleId,
        coverageType: quoteResult.coverageType,
        insuredDeclaredValue: quoteResult.insuredDeclaredValue,
        paymentMethod: selectedPaymentMethod,
        simulatePaymentFailure: simulateFailure,
        clientSuppliedPremium: quoteResult.finalPremium,
      };

      const response = await quoteApi.purchasePolicy(purchasePayload);
      setPurchaseResult(response);
      setIsCheckoutOpen(false);

      // Trigger background policy refresh to ensure synchronized state
      policyApi.getMyPolicies().catch((err) => {
        console.warn('Background policy refresh warning:', err);
      });

      // Scroll smoothly to issued policy certificate
      setTimeout(() => {
        const el = document.getElementById('policy-certificate-section');
        if (el) {
          el.scrollIntoView({ behavior: 'smooth', block: 'start' });
        }
      }, 150);
    } catch (err) {
      console.error('Policy purchase failed:', err);
      // Keep user in checkout view on error so they can uncheck simulateFailure and retry
      setPurchaseError(
        err.userMessage ||
          err.response?.data?.message ||
          'Payment authorization failed or active policy already exists.'
      );
    } finally {
      setIsPurchasing(false);
    }
  };

  // Reset entire flow to calculate a new quote
  const handleResetFlow = () => {
    setQuoteResult(null);
    setPurchaseResult(null);
    setIsCheckoutOpen(false);
    setCalculationError('');
    setPurchaseError('');
    setSimulateFailure(false);
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  return (
    <div className="space-y-8 pb-16">
      {/* ======================================================== */}
      {/* 1. TOP HEADER & BREADCRUMBS                              */}
      {/* ======================================================== */}
      <div className="space-y-2 no-print">
        <div className="flex items-center gap-2 text-xs text-slate-500">
          <Link
            to="/policyholder"
            className="inline-flex items-center gap-1 font-medium hover:text-blue-600 transition-colors"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            <span>Dashboard</span>
          </Link>
          <ChevronRight className="h-3.5 w-3.5 text-slate-400" />
          <span className="font-semibold text-slate-700">Insurance Quote & Policy Issuance</span>
        </div>

        <div className="flex flex-col gap-2 sm:flex-row sm:items-center sm:justify-between">
          <div>
            <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
              Get an Insurance Quote & Bind Policy
            </h1>
            <p className="text-sm text-slate-500">
              Generate real-time actuarial pricing, complete payment authorization, and receive an instant policy certificate.
            </p>
          </div>

          <Link
            to="/policyholder"
            className="inline-flex items-center gap-1.5 self-start rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700 shadow-sm transition hover:bg-slate-50 hover:text-slate-900 sm:self-auto"
          >
            <ArrowLeft className="h-3.5 w-3.5" />
            <span>Back to Dashboard</span>
          </Link>
        </div>
      </div>

      {/* ======================================================== */}
      {/* 2. VEHICLE SELECTION (STEP 1) - Hidden if purchased      */}
      {/* ======================================================== */}
      {!purchaseResult && (
        <div className="rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm sm:p-8 space-y-5 no-print">
          <div className="flex items-center justify-between border-b border-slate-100 pb-4">
            <div className="flex items-center gap-3">
              <span className="flex h-7 w-7 items-center justify-center rounded-full bg-blue-600 text-xs font-bold text-white">
                1
              </span>
              <div>
                <h2 className="text-base font-bold text-slate-900 sm:text-lg">
                  Select Vehicle to Insure
                </h2>
                <p className="text-xs text-slate-500">
                  Choose from your registered vehicles linked to this account
                </p>
              </div>
            </div>

            {!vehiclesLoading && vehicles.length > 0 && (
              <span className="text-xs font-medium text-slate-500">
                {vehicles.length} vehicle{vehicles.length !== 1 ? 's' : ''} available
              </span>
            )}
          </div>

          {/* Loading State */}
          {vehiclesLoading && (
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {[1, 2, 3].map((n) => (
                <div
                  key={n}
                  className="animate-pulse rounded-xl border border-slate-200 bg-slate-50/50 p-5 space-y-3"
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
                <p className="font-semibold">Unable to load registered vehicles</p>
                <p className="text-xs text-red-700 mt-0.5">{vehiclesError}</p>
              </div>
              <button
                type="button"
                onClick={loadVehicles}
                className="inline-flex items-center gap-1.5 rounded-lg bg-white px-3 py-1.5 text-xs font-semibold text-red-700 border border-red-300 shadow-sm hover:bg-red-50"
              >
                <RotateCw className="h-3 w-3" />
                <span>Retry</span>
              </button>
            </div>
          )}

          {/* Empty State */}
          {!vehiclesLoading && !vehiclesError && vehicles.length === 0 && (
            <div className="rounded-xl border border-dashed border-slate-300 bg-slate-50/60 p-8 text-center">
              <div className="mx-auto flex h-12 w-12 items-center justify-center rounded-xl bg-amber-50 text-amber-600 mb-3 border border-amber-200">
                <Car className="h-6 w-6" />
              </div>
              <h3 className="text-sm font-bold text-slate-900">No Registered Vehicles Found</h3>
              <p className="mx-auto mt-1 max-w-md text-xs text-slate-500">
                You must have at least one vehicle registered under your policyholder profile to generate an insurance quote.
              </p>
              <div className="mt-4 flex items-center justify-center gap-3">
                <Link
                  to="/policyholder/vehicles/register"
                  className="inline-flex items-center gap-1.5 rounded-lg bg-blue-600 px-4 py-2 text-xs font-semibold text-white shadow-sm hover:bg-blue-700 transition-colors"
                >
                  <PlusCircle className="h-3.5 w-3.5" />
                  <span>Register a Vehicle</span>
                </Link>
                <Link
                  to="/policyholder"
                  className="inline-flex items-center gap-1.5 rounded-lg border border-slate-300 bg-white px-4 py-2 text-xs font-semibold text-slate-700 shadow-sm hover:bg-slate-50 transition-colors"
                >
                  <span>Return to Dashboard</span>
                </Link>
              </div>
            </div>
          )}

          {/* Vehicle Selection Cards */}
          {!vehiclesLoading && !vehiclesError && vehicles.length > 0 && (
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
              {vehicles.map((vehicle) => {
                const isSelected = selectedVehicleId === vehicle.vehicleId;

                return (
                  <button
                    type="button"
                    key={vehicle.vehicleId}
                    onClick={() => handleSelectVehicle(vehicle)}
                    className={`group relative flex flex-col justify-between rounded-xl border p-5 text-left transition-all ${
                      isSelected
                        ? 'border-blue-600 bg-blue-50/40 shadow-sm ring-2 ring-blue-500/20'
                        : 'border-slate-200/80 bg-white hover:border-slate-300 hover:shadow-sm'
                    }`}
                  >
                    <div className="flex items-center justify-between gap-2">
                      <span className="font-mono text-xs font-bold uppercase tracking-wider text-slate-800 bg-amber-50 border border-slate-400 px-2.5 py-0.5 rounded shadow-xs">
                        {vehicle.registrationNumber}
                      </span>
                      <div
                        className={`flex h-5 w-5 items-center justify-center rounded-full transition-colors ${
                          isSelected
                            ? 'bg-blue-600 text-white'
                            : 'border border-slate-300 text-transparent group-hover:border-slate-400'
                        }`}
                      >
                        <Check className="h-3 w-3 stroke-[3]" />
                      </div>
                    </div>

                    <div className="mt-3">
                      <h3 className="text-base font-bold text-slate-900">
                        {vehicle.make} {vehicle.model}
                      </h3>
                      <p className="text-xs text-slate-500 mt-0.5">
                        Year: <span className="font-semibold text-slate-700">{vehicle.year}</span>
                      </p>
                    </div>

                    <div className="mt-4 flex items-center justify-between border-t border-slate-100 pt-3 text-xs">
                      <div className="flex items-center gap-1 text-slate-500">
                        <Fuel className="h-3.5 w-3.5 text-slate-400" />
                        <span className="uppercase font-medium">{vehicle.fuelType || 'Petrol'}</span>
                      </div>
                      <div className="text-right">
                        <span className="text-[10px] uppercase text-slate-400 block leading-tight">
                          Default IDV
                        </span>
                        <span className="font-semibold text-slate-800">
                          {formatCurrency(vehicle.defaultInsuredDeclaredValue)}
                        </span>
                      </div>
                    </div>
                  </button>
                );
              })}
            </div>
          )}
        </div>
      )}

      {/* ======================================================== */}
      {/* 3. COVERAGE CONFIGURATION (STEP 2) - Hidden if purchased */}
      {/* ======================================================== */}
      {selectedVehicle && !purchaseResult && (
        <form
          onSubmit={handleGenerateQuote}
          className="rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm sm:p-8 space-y-8 no-print"
        >
          <div className="flex items-center justify-between border-b border-slate-100 pb-4">
            <div className="flex items-center gap-3">
              <span className="flex h-7 w-7 items-center justify-center rounded-full bg-blue-600 text-xs font-bold text-white">
                2
              </span>
              <div>
                <h2 className="text-base font-bold text-slate-900 sm:text-lg">
                  Configure Coverage Plan
                </h2>
                <p className="text-xs text-slate-500">
                  Select policy coverage tier and verify Insured Declared Value (IDV)
                </p>
              </div>
            </div>

            <div className="hidden sm:flex items-center gap-2 rounded-lg bg-slate-50 px-3 py-1.5 border border-slate-200">
              <Car className="h-4 w-4 text-blue-600" />
              <span className="text-xs font-medium text-slate-700">
                {selectedVehicle.year} {selectedVehicle.make} {selectedVehicle.model} ({selectedVehicle.registrationNumber})
              </span>
            </div>
          </div>

          {/* Coverage Tier Options */}
          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <label className="text-sm font-bold text-slate-900">
                Choose Coverage Tier <span className="text-red-500">*</span>
              </label>
              <span className="text-xs text-slate-500">Statutory and comprehensive plans</span>
            </div>

            <div className="grid gap-4 md:grid-cols-2">
              {Object.values(COVERAGE_DETAILS).map((plan) => {
                const isChecked = coverageType === plan.id;

                return (
                  <div
                    key={plan.id}
                    onClick={() => handleSelectCoverage(plan.id)}
                    className={`relative cursor-pointer rounded-xl border p-5 transition-all ${
                      isChecked
                        ? 'border-blue-600 bg-blue-50/30 shadow-sm ring-2 ring-blue-500/20'
                        : 'border-slate-200/80 bg-white hover:border-slate-300'
                    }`}
                  >
                    <div className="flex items-start justify-between gap-3">
                      <div>
                        <div className="flex items-center gap-2">
                          <h3 className="text-sm font-bold text-slate-900">{plan.label}</h3>
                          <span className="rounded-full bg-blue-100 px-2 py-0.5 text-[10px] font-semibold text-blue-800">
                            {plan.badge}
                          </span>
                        </div>
                        <p className="text-xs text-slate-500 mt-0.5">{plan.subtitle}</p>
                      </div>

                      <div
                        className={`flex h-5 w-5 shrink-0 items-center justify-center rounded-full transition-colors ${
                          isChecked
                            ? 'bg-blue-600 text-white'
                            : 'border border-slate-300 text-transparent'
                        }`}
                      >
                        <Check className="h-3 w-3 stroke-[3]" />
                      </div>
                    </div>

                    <p className="mt-3 text-xs text-slate-600 leading-relaxed">
                      {plan.description}
                    </p>

                    <div className="mt-4 flex flex-wrap items-center gap-2 border-t border-slate-100 pt-3 text-[11px] text-slate-600">
                      <span className="inline-flex items-center gap-1 rounded bg-slate-100 px-2 py-0.5 font-medium text-slate-700">
                        <Shield className="h-3 w-3 text-slate-500" />
                        {plan.basePremium}
                      </span>
                      <span className="inline-flex items-center gap-1 rounded bg-slate-100 px-2 py-0.5 font-medium text-slate-700">
                        <Percent className="h-3 w-3 text-slate-500" />
                        OD: {plan.odRate}
                      </span>
                      <span className="inline-flex items-center gap-1 rounded bg-slate-100 px-2 py-0.5 font-medium text-slate-700">
                        <Layers className="h-3 w-3 text-slate-500" />
                        {plan.deductible}
                      </span>
                    </div>
                  </div>
                );
              })}
            </div>
          </div>

          {/* Insured Declared Value (IDV) Configuration */}
          <div className="rounded-xl border border-slate-200 bg-slate-50/50 p-5 space-y-4">
            <div className="flex flex-col gap-1 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <h3 className="text-sm font-bold text-slate-900">
                  Insured Declared Value (IDV)
                </h3>
                <p className="text-xs text-slate-500">
                  The maximum sum insured payable in case of total loss or theft
                </p>
              </div>

              <label className="flex items-center gap-2 cursor-pointer self-start sm:self-auto">
                <input
                  type="checkbox"
                  checked={isCustomIdv}
                  onChange={(e) => handleToggleCustomIdv(e.target.checked)}
                  className="h-4 w-4 rounded border-slate-300 text-blue-600 focus:ring-blue-500"
                />
                <span className="text-xs font-semibold text-slate-700">Customize IDV</span>
              </label>
            </div>

            {!isCustomIdv ? (
              <div className="flex items-center justify-between rounded-lg bg-white p-3.5 border border-slate-200">
                <div className="flex items-center gap-2 text-xs text-slate-600">
                  <Info className="h-4 w-4 text-blue-600" />
                  <span>Using recommended actuarial market value for this vehicle model:</span>
                </div>
                <span className="font-bold text-sm text-slate-900">
                  {formatCurrency(selectedVehicle.defaultInsuredDeclaredValue)}
                </span>
              </div>
            ) : (
              <div className="space-y-2">
                <div className="relative max-w-sm">
                  <span className="absolute inset-y-0 left-0 flex items-center pl-3 text-sm font-semibold text-slate-500">
                    ₹
                  </span>
                  <input
                    type="number"
                    step="1000"
                    min="10000"
                    value={customIdvValue}
                    onChange={(e) => handleCustomIdvChange(e.target.value)}
                    placeholder="e.g. 750000"
                    className={`block w-full rounded-xl border pl-8 pr-4 py-2.5 text-sm text-slate-900 shadow-sm focus:outline-none focus:ring-2 ${
                      idvValidationError
                        ? 'border-red-300 focus:border-red-500 focus:ring-red-200'
                        : 'border-slate-300 focus:border-blue-500 focus:ring-blue-100'
                    }`}
                  />
                </div>
                {idvValidationError ? (
                  <p className="text-xs text-red-600 flex items-center gap-1">
                    <AlertCircle className="h-3.5 w-3.5" />
                    <span>{idvValidationError}</span>
                  </p>
                ) : (
                  <p className="text-xs text-slate-500">
                    Recommended baseline: {formatCurrency(selectedVehicle.defaultInsuredDeclaredValue)}
                  </p>
                )}
              </div>
            )}
          </div>

          {/* Error Banner */}
          {calculationError && (
            <div
              role="alert"
              className="flex items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800"
            >
              <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-red-600" />
              <div className="flex-1">
                <p className="font-semibold">Quote Calculation Error</p>
                <p className="text-xs text-red-700 mt-0.5">{calculationError}</p>
              </div>
            </div>
          )}

          {/* Submit Action */}
          <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-end border-t border-slate-100 pt-4">
            <button
              type="submit"
              disabled={isCalculating || !!idvValidationError}
              className="inline-flex items-center justify-center gap-2 rounded-xl bg-blue-600 px-6 py-3 text-sm font-bold text-white shadow-sm transition hover:bg-blue-700 focus:outline-none focus:ring-4 focus:ring-blue-100 disabled:opacity-50 cursor-pointer"
            >
              {isCalculating ? (
                <>
                  <RotateCw className="h-4 w-4 animate-spin" />
                  <span>Calculating Premium with Actuarial Rules...</span>
                </>
              ) : (
                <>
                  <Sparkles className="h-4 w-4" />
                  <span>Calculate Instant Quote</span>
                </>
              )}
            </button>
          </div>
        </form>
      )}

      {/* ======================================================== */}
      {/* 4. QUOTE RESULT BREAKDOWN (STEP 3) - Hidden if purchased */}
      {/* ======================================================== */}
      {quoteResult && !purchaseResult && (
        <section
          id="quote-result-section"
          className="rounded-2xl border-2 border-blue-500/30 bg-white p-6 shadow-md sm:p-8 space-y-6 no-print"
        >
          {/* Top Bar: Quote ID & Expiration */}
          <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between border-b border-slate-100 pb-5">
            <div>
              <div className="flex items-center gap-2">
                <span className="rounded-md bg-emerald-50 px-2.5 py-0.5 text-xs font-bold uppercase tracking-wider text-emerald-700 border border-emerald-200">
                  Quote Generated
                </span>
                <span className="font-mono text-xs font-semibold text-slate-500">
                  Ref: {quoteResult.quoteId}
                </span>
              </div>
              <h2 className="mt-1 text-xl font-bold text-slate-900 sm:text-2xl">
                Official Premium Quotation
              </h2>
            </div>

            <div className="flex items-center gap-1.5 text-xs text-slate-500 bg-slate-50 px-3 py-1.5 rounded-lg border border-slate-200">
              <Calendar className="h-3.5 w-3.5 text-slate-400" />
              <span>Valid until: </span>
              <strong className="text-slate-800">{formatDate(quoteResult.expiresAt, true)}</strong>
            </div>
          </div>

          {/* Vehicle & Coverage Hero Card */}
          <div className="grid gap-4 rounded-xl bg-slate-50/80 p-5 sm:grid-cols-3 border border-slate-200/70">
            <div>
              <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-400">
                Insured Vehicle
              </span>
              <p className="font-bold text-slate-900 text-sm sm:text-base">
                {quoteResult.vehicleYear} {quoteResult.vehicleMake} {quoteResult.vehicleModel}
              </p>
              <p className="font-mono text-xs font-semibold text-slate-600">
                {quoteResult.vehicleRegistrationNumber}
              </p>
            </div>

            <div>
              <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-400">
                Coverage Plan
              </span>
              <p className="font-bold text-blue-700 text-sm sm:text-base">
                {quoteResult.coverageType}
              </p>
              <p className="text-xs text-slate-500">
                Limit: {formatCurrency(quoteResult.coverageLimit, quoteResult.currencyCode)}
              </p>
            </div>

            <div>
              <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-400">
                Insured Declared Value (IDV)
              </span>
              <p className="font-bold text-slate-900 text-sm sm:text-base">
                {formatCurrency(quoteResult.insuredDeclaredValue, quoteResult.currencyCode)}
              </p>
              <p className="text-xs text-slate-500">
                Deductible: {formatCurrency(quoteResult.deductibleAmount, quoteResult.currencyCode)}
              </p>
            </div>
          </div>

          {/* Financial Breakdown Table */}
          <div className="space-y-3">
            <h3 className="text-sm font-bold uppercase tracking-wider text-slate-700">
              Transparent Actuarial Calculation Breakdown
            </h3>

            <div className="overflow-hidden rounded-xl border border-slate-200 bg-white">
              <table className="min-w-full divide-y divide-slate-100 text-xs">
                <thead className="bg-slate-50 text-slate-500 uppercase tracking-wider text-[10px] font-semibold">
                  <tr>
                    <th scope="col" className="px-4 py-3 text-left">Cost Component</th>
                    <th scope="col" className="px-4 py-3 text-left">Calculation Basis</th>
                    <th scope="col" className="px-4 py-3 text-right">Amount (INR)</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 text-slate-700">
                  <tr>
                    <td className="px-4 py-3 font-medium text-slate-900">Base Policy Premium</td>
                    <td className="px-4 py-3 text-slate-500">Statutory administrative baseline</td>
                    <td className="px-4 py-3 text-right font-medium">
                      {formatCurrency(quoteResult.basePremium, quoteResult.currencyCode)}
                    </td>
                  </tr>

                  <tr>
                    <td className="px-4 py-3 font-medium text-slate-900">Own Damage Component</td>
                    <td className="px-4 py-3 text-slate-500">
                      {quoteResult.coverageRatePercent}% of IDV ({formatCurrency(quoteResult.insuredDeclaredValue)})
                    </td>
                    <td className="px-4 py-3 text-right font-medium">
                      {formatCurrency(
                        (quoteResult.insuredDeclaredValue * quoteResult.coverageRatePercent) / 100,
                        quoteResult.currencyCode
                      )}
                    </td>
                  </tr>

                  {Number(quoteResult.discountAmount) > 0 && (
                    <tr className="bg-emerald-50/40 text-emerald-800">
                      <td className="px-4 py-3 font-medium">Online Risk Discount</td>
                      <td className="px-4 py-3 text-emerald-700">Platform promotional reduction</td>
                      <td className="px-4 py-3 text-right font-semibold">
                        - {formatCurrency(quoteResult.discountAmount, quoteResult.currencyCode)}
                      </td>
                    </tr>
                  )}

                  {Number(quoteResult.loadingAmount) > 0 && (
                    <tr className="bg-amber-50/40 text-amber-900">
                      <td className="px-4 py-3 font-medium">Vehicle Age Loading</td>
                      <td className="px-4 py-3 text-amber-700">Surcharge for vehicles &gt; 5 years</td>
                      <td className="px-4 py-3 text-right font-semibold">
                        + {formatCurrency(quoteResult.loadingAmount, quoteResult.currencyCode)}
                      </td>
                    </tr>
                  )}

                  <tr className="bg-slate-50/60 font-semibold text-slate-900">
                    <td className="px-4 py-3">Net Taxable Premium</td>
                    <td className="px-4 py-3 text-slate-500 font-normal">Base + OD - Discount + Loading</td>
                    <td className="px-4 py-3 text-right">
                      {formatCurrency(quoteResult.netPremium, quoteResult.currencyCode)}
                    </td>
                  </tr>

                  <tr>
                    <td className="px-4 py-3 font-medium text-slate-900">
                      Statutory GST ({quoteResult.gstRatePercent}%)
                    </td>
                    <td className="px-4 py-3 text-slate-500">Government indirect tax liability</td>
                    <td className="px-4 py-3 text-right font-medium">
                      + {formatCurrency(quoteResult.gstAmount, quoteResult.currencyCode)}
                    </td>
                  </tr>

                  <tr className="bg-blue-50/80 font-bold text-slate-900 text-sm">
                    <td className="px-4 py-3.5 text-blue-900">Total Payable Premium</td>
                    <td className="px-4 py-3.5 text-blue-800 font-medium text-xs">
                      Net Premium + 18% GST (All inclusive)
                    </td>
                    <td className="px-4 py-3.5 text-right text-base text-blue-900">
                      {formatCurrency(quoteResult.finalPremium, quoteResult.currencyCode)}
                    </td>
                  </tr>
                </tbody>
              </table>
            </div>
          </div>

          {/* Action Row: Proceed to Policy Issuance */}
          <div className="flex flex-col-reverse gap-3 sm:flex-row sm:items-center sm:justify-between border-t border-slate-100 pt-5">
            <button
              type="button"
              onClick={handleResetFlow}
              className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-xs font-semibold text-slate-700 shadow-sm hover:bg-slate-50"
            >
              <RotateCw className="h-3.5 w-3.5" />
              <span>Modify Details / New Quote</span>
            </button>

            {!isCheckoutOpen && (
              <button
                type="button"
                onClick={handleOpenCheckout}
                className="inline-flex items-center justify-center gap-2 rounded-xl bg-emerald-600 px-6 py-3 text-sm font-bold text-white shadow-sm transition hover:bg-emerald-700 focus:outline-none focus:ring-4 focus:ring-emerald-100 cursor-pointer"
              >
                <CreditCard className="h-4 w-4" />
                <span>Proceed to Policy Issuance ({formatCurrency(quoteResult.finalPremium)})</span>
              </button>
            )}
          </div>
        </section>
      )}

      {/* ======================================================== */}
      {/* 5. CHECKOUT & SIMULATED PAYMENT (STEP 4)                 */}
      {/* ======================================================== */}
      {isCheckoutOpen && !purchaseResult && quoteResult && (
        <section
          id="checkout-issuance-section"
          className="rounded-2xl border-2 border-emerald-500/40 bg-white p-6 shadow-lg sm:p-8 space-y-6 no-print"
        >
          {/* Header */}
          <div className="flex items-center justify-between border-b border-slate-100 pb-4">
            <div className="flex items-center gap-3">
              <span className="flex h-7 w-7 items-center justify-center rounded-full bg-emerald-600 text-xs font-bold text-white">
                3
              </span>
              <div>
                <h2 className="text-base font-bold text-slate-900 sm:text-lg">
                  Payment &amp; Policy Issuance
                </h2>
                <p className="text-xs text-slate-500">
                  Select your payment method and authorize payment to issue your active policy
                </p>
              </div>
            </div>

            <span className="inline-flex items-center gap-1 rounded-full bg-emerald-50 px-2.5 py-0.5 text-xs font-semibold text-emerald-700 border border-emerald-200">
              <Lock className="h-3 w-3" />
              Secure Checkout
            </span>
          </div>

          {/* Demo Environment Disclaimer */}
          <div className="flex items-center gap-2 rounded-xl bg-blue-50/70 border border-blue-200/60 px-3.5 py-2.5 text-xs text-blue-800">
            <Info className="h-4 w-4 shrink-0 text-blue-600" />
            <span>Payment processing is simulated for this application. Demo environment: No real money is transferred.</span>
          </div>

          {/* Checkout Parameters Summary Strip */}
          <div className="grid gap-3 rounded-xl bg-slate-50 p-4 text-xs sm:grid-cols-4 border border-slate-200">
            <div>
              <span className="text-slate-400 block uppercase font-medium text-[10px]">
                Registration Plate
              </span>
              <span className="font-mono font-bold text-slate-800 text-sm">
                {quoteResult.vehicleRegistrationNumber}
              </span>
            </div>

            <div>
              <span className="text-slate-400 block uppercase font-medium text-[10px]">
                Coverage Type
              </span>
              <span className="font-bold text-slate-800">
                {quoteResult.coverageType}
              </span>
            </div>

            <div>
              <span className="text-slate-400 block uppercase font-medium text-[10px]">
                Insured Declared Value (IDV)
              </span>
              <span className="font-semibold text-slate-800">
                {formatCurrency(quoteResult.insuredDeclaredValue)}
              </span>
            </div>

            <div className="sm:text-right">
              <span className="text-slate-400 block uppercase font-medium text-[10px]">
                Payable Premium (incl. 18% GST)
              </span>
              <span className="text-base font-bold text-emerald-700">
                {formatCurrency(quoteResult.finalPremium)}
              </span>
            </div>
          </div>

          {/* Payment Method Selector */}
          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <label className="text-sm font-bold text-slate-900">
                Select Payment Method <span className="text-red-500">*</span>
              </label>
              <span className="text-xs text-slate-500">Instant authorization</span>
            </div>

            <div className="grid gap-3 sm:grid-cols-2">
              {Object.values(SIMULATED_PAYMENT_METHODS).map((method) => {
                const isSelected = selectedPaymentMethod === method.id;

                return (
                  <div
                    key={method.id}
                    onClick={() => setSelectedPaymentMethod(method.id)}
                    className={`cursor-pointer rounded-xl border p-4 transition-all ${
                      isSelected
                        ? 'border-emerald-600 bg-emerald-50/30 shadow-xs ring-2 ring-emerald-500/20'
                        : 'border-slate-200/80 bg-white hover:border-slate-300'
                    }`}
                  >
                    <div className="flex items-start justify-between gap-2">
                      <div className="flex items-center gap-2.5">
                        <div
                          className={`flex h-8 w-8 items-center justify-center rounded-lg ${
                            isSelected
                              ? 'bg-emerald-600 text-white'
                              : 'bg-slate-100 text-slate-600'
                          }`}
                        >
                          {method.id === 'SIMULATED_UPI' ? (
                            <Wallet className="h-4 w-4" />
                          ) : method.id === 'SIMULATED_NET_BANKING' ? (
                            <Building2 className="h-4 w-4" />
                          ) : (
                            <CreditCard className="h-4 w-4" />
                          )}
                        </div>
                        <div>
                          <h4 className="text-xs font-bold text-slate-900">{method.label}</h4>
                          <span className="text-[10px] text-slate-500">{method.subtitle}</span>
                        </div>
                      </div>

                      <div
                        className={`flex h-4 w-4 items-center justify-center rounded-full transition-colors ${
                          isSelected
                            ? 'bg-emerald-600 text-white'
                            : 'border border-slate-300 text-transparent'
                        }`}
                      >
                        <Check className="h-2.5 w-2.5 stroke-[3]" />
                      </div>
                    </div>
                    <p className="mt-2 text-[11px] text-slate-600 leading-normal">
                      {method.description}
                    </p>
                  </div>
                );
              })}
            </div>
          </div>

          {/* Demo Mode / Failure Simulation Toggle */}
          <div className="rounded-xl border border-amber-200 bg-amber-50/60 p-4">
            <div className="flex items-start gap-3">
              <AlertTriangle className="mt-0.5 h-5 w-5 shrink-0 text-amber-600" />
              <div className="flex-1 space-y-1">
                <div className="flex items-center justify-between">
                  <h4 className="text-xs font-bold text-amber-900">
                    Developer & Testing Simulation
                  </h4>
                  <label className="flex items-center gap-2 cursor-pointer">
                    <input
                      type="checkbox"
                      checked={simulateFailure}
                      onChange={(e) => setSimulateFailure(e.target.checked)}
                      className="h-4 w-4 rounded border-amber-300 text-amber-600 focus:ring-amber-500"
                    />
                    <span className="text-xs font-semibold text-amber-900">
                      Simulate Payment Failure
                    </span>
                  </label>
                </div>
                <p className="text-[11px] text-amber-800 leading-relaxed">
                  When enabled, passes <code>simulatePaymentFailure: true</code> to test transaction rollback and issuer decline handling.
                </p>
              </div>
            </div>
          </div>

          {/* Backend Error Alert */}
          {purchaseError && (
            <div
              role="alert"
              className="flex items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800"
            >
              <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-red-600" />
              <div className="flex-1">
                <p className="font-semibold">Policy Issuance Blocked</p>
                <p className="text-xs text-red-700 mt-0.5">{purchaseError}</p>
                {simulateFailure && (
                  <p className="text-[11px] text-red-600 mt-2 font-medium">
                    Tip: Uncheck the &quot;Simulate Payment Failure&quot; option above to proceed with a successful payment authorization.
                  </p>
                )}
              </div>
            </div>
          )}

          {/* Checkout Actions */}
          <div className="flex flex-col-reverse gap-3 sm:flex-row sm:items-center sm:justify-between border-t border-slate-100 pt-4">
            <button
              type="button"
              onClick={() => setIsCheckoutOpen(false)}
              disabled={isPurchasing}
              className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-xs font-semibold text-slate-700 shadow-sm hover:bg-slate-50 disabled:opacity-50"
            >
              <ArrowLeft className="h-3.5 w-3.5" />
              <span>Back to Quote</span>
            </button>

            <div className="flex flex-col items-stretch sm:items-end gap-1">
              <button
                type="button"
                onClick={handleConfirmPurchase}
                disabled={isPurchasing}
                className="inline-flex items-center justify-center gap-2 rounded-xl bg-emerald-600 px-6 py-3 text-sm font-bold text-white shadow-sm transition hover:bg-emerald-700 focus:outline-none focus:ring-4 focus:ring-emerald-100 disabled:opacity-50 cursor-pointer"
              >
                {isPurchasing ? (
                  <>
                    <RotateCw className="h-4 w-4 animate-spin" />
                    <span>Processing Authorization & Issuing Policy...</span>
                  </>
                ) : (
                  <>
                    <Lock className="h-4 w-4" />
                    <span>Confirm & Authorize Payment ({formatCurrency(quoteResult.finalPremium)})</span>
                  </>
                )}
              </button>
              <span className="text-[11px] text-slate-500 text-center sm:text-right">
                Demo environment: No real money is transferred.
              </span>
            </div>
          </div>
        </section>
      )}

      {/* ======================================================== */}
      {/* 6. SUCCESS CONFIRMATION & CERTIFICATE (STAGE 4B)         */}
      {/* ======================================================== */}
      {purchaseResult && (
        <section
          id="policy-certificate-section"
          className="space-y-6 animate-fadeIn"
        >
          {/* Top Success Banner (Hidden during print) */}
          <div className="rounded-2xl border border-emerald-200 bg-emerald-50/90 p-6 sm:p-8 no-print">
            <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
              <div className="flex items-start gap-4">
                <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl bg-emerald-600 text-white shadow-sm">
                  <ShieldCheck className="h-7 w-7" />
                </div>
                <div>
                  <span className="rounded-md bg-emerald-100 px-2 py-0.5 text-[10px] font-bold uppercase tracking-wider text-emerald-800">
                    Payment Authorized & Issued
                  </span>
                  <h2 className="text-xl font-bold text-emerald-950 sm:text-2xl mt-1">
                    Insurance Policy Issued Successfully!
                  </h2>
                  <p className="text-xs text-emerald-800 mt-0.5">
                    {purchaseResult.message || 'Your coverage has been activated on the Guidewire platform.'}
                  </p>
                </div>
              </div>

              {/* Action Buttons */}
              <div className="flex items-center gap-3">
                <button
                  type="button"
                  onClick={() => window.print()}
                  className="inline-flex items-center gap-1.5 rounded-xl border border-emerald-300 bg-white px-4 py-2.5 text-xs font-bold text-emerald-900 shadow-sm transition hover:bg-emerald-50 cursor-pointer"
                  title="Print official policy certificate"
                >
                  <Printer className="h-3.5 w-3.5 text-emerald-700" />
                  <span>Print Certificate</span>
                </button>

                <Link
                  to="/policyholder"
                  className="inline-flex items-center gap-1.5 rounded-xl bg-slate-900 px-4 py-2.5 text-xs font-bold text-white shadow-sm transition hover:bg-slate-800"
                >
                  <Shield className="h-3.5 w-3.5 text-emerald-400" />
                  <span>View My Policies</span>
                </Link>
              </div>
            </div>
          </div>

          {/* Official Policy Certificate Card (Printed cleanly with window.print()) */}
          <div
            id="policy-certificate-print"
            className="rounded-2xl border-2 border-slate-200 bg-white p-6 sm:p-10 shadow-sm space-y-8"
          >
            {/* Certificate Header */}
            <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between border-b border-slate-200 pb-6 gap-4">
              <div className="flex items-center gap-3">
                <div className="flex h-12 w-12 items-center justify-center rounded-xl bg-blue-600 text-white shadow-sm">
                  <Shield className="h-7 w-7" />
                </div>
                <div>
                  <h3 className="text-lg font-bold text-slate-900 tracking-tight">MotorSure Insurance</h3>
                  <p className="text-xs text-slate-500 uppercase tracking-wider font-semibold">
                    Certificate of Motor Insurance & Policy Schedule
                  </p>
                </div>
              </div>

              <div className="flex items-center gap-2">
                <span className="rounded-full bg-emerald-50 px-3 py-1 text-xs font-bold uppercase tracking-wider text-emerald-700 border border-emerald-200 ring-2 ring-emerald-500/20">
                  {purchaseResult.policy?.status || 'ACTIVE'} COVERAGE
                </span>
              </div>
            </div>

            {/* Reference Numbers Grid */}
            <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4 rounded-xl bg-slate-50/80 p-5 border border-slate-200">
              {/* Policy Number */}
              <div>
                <span className="text-[10px] uppercase font-semibold text-slate-400 block">
                  Policy Number
                </span>
                <div className="flex items-center gap-1.5 mt-0.5">
                  <span className="font-mono text-sm font-bold text-slate-900">
                    {purchaseResult.policy?.policyNumber}
                  </span>
                  <button
                    type="button"
                    onClick={() => handleCopy(purchaseResult.policy?.policyNumber, 'policyNumber')}
                    className="no-print text-slate-400 hover:text-blue-600 transition-colors p-1"
                    title="Copy Policy Number"
                  >
                    {copiedField === 'policyNumber' ? (
                      <Check className="h-3.5 w-3.5 text-emerald-600" />
                    ) : (
                      <Copy className="h-3.5 w-3.5" />
                    )}
                  </button>
                </div>
              </div>

              {/* Transaction Reference */}
              <div>
                <span className="text-[10px] uppercase font-semibold text-slate-400 block">
                  Transaction Reference
                </span>
                <div className="flex items-center gap-1.5 mt-0.5">
                  <span className="font-mono text-xs font-semibold text-slate-800">
                    {purchaseResult.transactionReference}
                  </span>
                  <button
                    type="button"
                    onClick={() => handleCopy(purchaseResult.transactionReference, 'txnRef')}
                    className="no-print text-slate-400 hover:text-blue-600 transition-colors p-1"
                    title="Copy Transaction Reference"
                  >
                    {copiedField === 'txnRef' ? (
                      <Check className="h-3.5 w-3.5 text-emerald-600" />
                    ) : (
                      <Copy className="h-3.5 w-3.5" />
                    )}
                  </button>
                </div>
              </div>

              {/* Amount Paid */}
              <div>
                <span className="text-[10px] uppercase font-semibold text-slate-400 block">
                  Amount Paid
                </span>
                <span className="text-sm font-bold text-emerald-700">
                  {formatCurrency(purchaseResult.amountPaid, purchaseResult.currencyCode)}
                </span>
                <span className="text-[10px] text-slate-500 block">Status: {purchaseResult.paymentStatus}</span>
              </div>

              {/* Issue Date */}
              <div>
                <span className="text-[10px] uppercase font-semibold text-slate-400 block">
                  Payment Timestamp
                </span>
                <span className="text-xs font-semibold text-slate-800">
                  {formatDate(purchaseResult.paymentTimestamp, true)}
                </span>
              </div>
            </div>

            {/* Insured Vehicle & Plan Details */}
            <div className="grid gap-6 md:grid-cols-2">
              {/* Vehicle Specifications */}
              <div className="space-y-3 rounded-xl border border-slate-200 p-5">
                <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-slate-600 border-b border-slate-100 pb-2">
                  <Car className="h-4 w-4 text-blue-600" />
                  <span>Covered Vehicle Specifications</span>
                </div>

                <div className="space-y-2 text-xs">
                  <div className="flex justify-between py-1 border-b border-slate-50">
                    <span className="text-slate-500">Registration Number</span>
                    <span className="font-mono font-bold text-slate-900 bg-amber-50 px-2 py-0.5 rounded border border-slate-300">
                      {selectedVehicle?.registrationNumber}
                    </span>
                  </div>
                  <div className="flex justify-between py-1 border-b border-slate-50">
                    <span className="text-slate-500">Make & Model</span>
                    <span className="font-semibold text-slate-800">
                      {selectedVehicle?.make} {selectedVehicle?.model}
                    </span>
                  </div>
                  <div className="flex justify-between py-1 border-b border-slate-50">
                    <span className="text-slate-500">Year of Manufacture</span>
                    <span className="font-semibold text-slate-800">{selectedVehicle?.year}</span>
                  </div>
                  <div className="flex justify-between py-1">
                    <span className="text-slate-500">Fuel Type</span>
                    <span className="font-semibold text-slate-800 uppercase">{selectedVehicle?.fuelType || 'Petrol'}</span>
                  </div>
                </div>
              </div>

              {/* Policy & Coverage Terms */}
              <div className="space-y-3 rounded-xl border border-slate-200 p-5">
                <div className="flex items-center gap-2 text-xs font-bold uppercase tracking-wider text-slate-600 border-b border-slate-100 pb-2">
                  <ShieldCheck className="h-4 w-4 text-emerald-600" />
                  <span>Coverage & Policy Terms</span>
                </div>

                <div className="space-y-2 text-xs">
                  <div className="flex justify-between py-1 border-b border-slate-50">
                    <span className="text-slate-500">Plan Tier</span>
                    <span className="font-bold text-blue-700">
                      {purchaseResult.policy?.coverages?.[0]?.coverageType || quoteResult?.coverageType}
                    </span>
                  </div>
                  <div className="flex justify-between py-1 border-b border-slate-50">
                    <span className="text-slate-500">Coverage Limit (Sum Insured)</span>
                    <span className="font-semibold text-slate-800">
                      {formatCurrency(
                        purchaseResult.policy?.coverages?.[0]?.limitAmount || quoteResult?.coverageLimit
                      )}
                    </span>
                  </div>
                  <div className="flex justify-between py-1 border-b border-slate-50">
                    <span className="text-slate-500">Compulsory Deductible</span>
                    <span className="font-semibold text-slate-800">
                      {formatCurrency(
                        purchaseResult.policy?.coverages?.[0]?.deductibleAmount || quoteResult?.deductibleAmount
                      )}
                    </span>
                  </div>
                  <div className="flex justify-between py-1">
                    <span className="text-slate-500">Period of Insurance</span>
                    <span className="font-semibold text-slate-900">
                      {formatDate(purchaseResult.policy?.startDate)} — {formatDate(purchaseResult.policy?.endDate)}
                    </span>
                  </div>
                </div>
              </div>
            </div>

            {/* Standard Statutory Exclusions Note */}
            <div className="rounded-xl bg-slate-50 p-4 border border-slate-200 text-xs text-slate-600 space-y-1">
              <span className="font-bold text-slate-800 block uppercase text-[10px] tracking-wider">
                Statutory Exclusions & Conditions
              </span>
              <p className="text-[11px] leading-relaxed">
                Subject to standard Indian Motor Tariff terms: EXCL-01 (Driving under the influence of alcohol or narcotics), EXCL-02 (Racing, pace-making, or speed reliability contests), and claims arising from driving without a valid driving license.
              </p>
            </div>

            {/* Certificate Footer */}
            <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between border-t border-slate-200 pt-6 text-[11px] text-slate-400 gap-2">
              <div>
                <span>Guidewire Automated Policy Engine • Electronically generated on </span>
                <span className="text-slate-600 font-medium">{formatDate(new Date(), true)}</span>
              </div>
              <span className="font-mono">Doc ID: {purchaseResult.policy?.policyNumber}</span>
            </div>
          </div>

          {/* Bottom Navigation Row (Hidden during print) */}
          <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3 pt-4 no-print">
            <button
              type="button"
              onClick={handleResetFlow}
              className="inline-flex items-center justify-center gap-1.5 rounded-xl border border-slate-200 bg-white px-4 py-2.5 text-xs font-semibold text-slate-700 shadow-sm hover:bg-slate-50"
            >
              <RotateCw className="h-3.5 w-3.5" />
              <span>Calculate Another Quote</span>
            </button>

            <Link
              to="/policyholder"
              className="inline-flex items-center justify-center gap-2 rounded-xl bg-blue-600 px-6 py-2.5 text-xs font-bold text-white shadow-sm transition hover:bg-blue-700"
            >
              <span>Return to Dashboard</span>
              <ChevronRight className="h-4 w-4" />
            </Link>
          </div>
        </section>
      )}
    </div>
  );
}

export default GetQuotePage;

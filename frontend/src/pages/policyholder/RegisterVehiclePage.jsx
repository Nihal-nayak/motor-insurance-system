import { useState, useMemo } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  Car,
  ChevronRight,
  Shield,
  CheckCircle2,
  AlertCircle,
  RotateCw,
  Sparkles,
  ArrowRight,
  PlusCircle,
  Info,
} from 'lucide-react';
import { vehicleApi } from '../../api/vehicleApi';

// ---------------------------------------------------------------------------
// Helpers — declared at module scope for ESLint compliance
// ---------------------------------------------------------------------------

function formatCurrency(amount) {
  if (amount == null || amount === '') return '₹0';
  const num = Number(amount);
  if (Number.isNaN(num)) return `₹${amount}`;
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 0,
  }).format(num);
}

// Popular Indian vehicle makes for quick selection
const POPULAR_MAKES = [
  'Hyundai',
  'Maruti Suzuki',
  'Tata',
  'Mahindra',
  'Honda',
  'Toyota',
  'Kia',
  'Volkswagen',
];

/**
 * RegisterVehiclePage allows an authenticated POLICYHOLDER to add a motor vehicle
 * to their customer profile.
 *
 * Mapped to Spring Boot:
 * POST /api/vehicles
 */
export function RegisterVehiclePage() {
  const navigate = useNavigate();
  const currentYear = useMemo(() => new Date().getFullYear(), []);

  // Form input state
  const [formData, setFormData] = useState({
    registrationNumber: '',
    make: '',
    model: '',
    manufactureYear: currentYear,
  });

  // UI state
  const [formErrors, setFormErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);
  const [submitError, setSubmitError] = useState('');
  const [registeredVehicle, setRegisteredVehicle] = useState(null);

  // Available manufacture years: current calendar year down to 1990
  const availableYears = useMemo(() => {
    const years = [];
    for (let y = currentYear; y >= 1990; y -= 1) {
      years.push(y);
    }
    return years;
  }, [currentYear]);

  /**
   * Handles input value changes with real-time field error clearing.
   */
  const handleInputChange = (e) => {
    const { name, value } = e.target;

    // Automatically uppercase registration numbers
    const processedValue =
      name === 'registrationNumber' ? value.toUpperCase() : value;

    setFormData((prev) => ({
      ...prev,
      [name]: name === 'manufactureYear' ? (value ? Number(value) : '') : processedValue,
    }));

    if (formErrors[name]) {
      setFormErrors((prev) => ({ ...prev, [name]: undefined }));
    }
    if (submitError) {
      setSubmitError('');
    }
  };

  /**
   * Validates form inputs before submitting to the Spring Boot backend.
   */
  const validateForm = () => {
    const errors = {};
    const regNum = (formData.registrationNumber || '').trim();
    const make = (formData.make || '').trim();
    const model = (formData.model || '').trim();
    const year = Number(formData.manufactureYear);

    if (!regNum) {
      errors.registrationNumber = 'Registration number is required.';
    } else if (regNum.length < 4 || regNum.length > 30) {
      errors.registrationNumber = 'Registration number must be between 4 and 30 characters.';
    }

    if (!make) {
      errors.make = 'Vehicle make is required.';
    } else if (make.length > 80) {
      errors.make = 'Vehicle make cannot exceed 80 characters.';
    }

    if (!model) {
      errors.model = 'Vehicle model is required.';
    } else if (model.length > 80) {
      errors.model = 'Vehicle model cannot exceed 80 characters.';
    }

    if (!formData.manufactureYear || Number.isNaN(year)) {
      errors.manufactureYear = 'Manufacture year is required.';
    } else if (year < 1990) {
      errors.manufactureYear = 'Manufacture year cannot be earlier than 1990.';
    } else if (year > currentYear) {
      errors.manufactureYear = `Manufacture year cannot be in the future (max ${currentYear}).`;
    }

    setFormErrors(errors);
    return Object.keys(errors).length === 0;
  };

  /**
   * Submits the vehicle payload to POST /api/vehicles.
   */
  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitError('');

    if (!validateForm()) {
      return;
    }

    setSubmitting(true);

    try {
      const payload = {
        registrationNumber: formData.registrationNumber.trim().toUpperCase(),
        make: formData.make.trim(),
        model: formData.model.trim(),
        manufactureYear: Number(formData.manufactureYear),
      };

      const result = await vehicleApi.registerVehicle(payload);
      setRegisteredVehicle(result);
    } catch (err) {
      console.error('Failed to register vehicle:', err);
      const status = err.response?.status;
      const backendMessage = err.response?.data?.message;

      if (status === 409) {
        setSubmitError(
          backendMessage ||
            `A vehicle with registration number "${formData.registrationNumber.trim().toUpperCase()}" is already registered in the system.`
        );
      } else if (status === 400) {
        if (err.response?.data?.errors) {
          // Field validation errors map from backend
          setFormErrors(err.response.data.errors);
          setSubmitError('Please correct the highlighted form errors.');
        } else {
          setSubmitError(backendMessage || 'Invalid vehicle details provided.');
        }
      } else if (status === 401) {
        setSubmitError('Your session has expired. Please log in again to register a vehicle.');
      } else if (status === 403) {
        setSubmitError('Access denied: You must be an authorized policyholder to register vehicles.');
      } else {
        setSubmitError(
          err.userMessage ||
            backendMessage ||
            'An unexpected error occurred while registering your vehicle. Please check your connection or try again later.'
        );
      }
    } finally {
      setSubmitting(false);
    }
  };

  /**
   * Resets form to allow registering another vehicle.
   */
  const handleRegisterAnother = () => {
    setRegisteredVehicle(null);
    setFormData({
      registrationNumber: '',
      make: '',
      model: '',
      manufactureYear: currentYear,
    });
    setFormErrors({});
    setSubmitError('');
  };

  return (
    <div className="space-y-8 pb-12">
      {/* ======================================================== */}
      {/* 1. HEADER & BREADCRUMBS                                   */}
      {/* ======================================================== */}
      <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between border-b border-slate-200/80 pb-6">
        <div className="space-y-1">
          <nav aria-label="Breadcrumb" className="flex items-center gap-1.5 text-xs text-slate-500 mb-1">
            <Link to="/policyholder" className="hover:text-slate-800 transition">
              Dashboard
            </Link>
            <ChevronRight className="h-3 w-3 text-slate-400" />
            <span className="font-semibold text-slate-800">Register Vehicle</span>
          </nav>
          <div className="flex items-center gap-3">
            <h1 className="text-2xl font-bold tracking-tight text-slate-900 sm:text-3xl">
              Register a Vehicle
            </h1>
            <span className="rounded-full bg-blue-50 text-blue-700 border border-blue-200/60 px-3 py-0.5 text-xs font-semibold uppercase tracking-wider">
              Policyholder
            </span>
          </div>
          <p className="text-xs text-slate-500 max-w-2xl">
            Add your personal motor vehicle to your MotorSure profile to calculate quotes, enroll in comprehensive coverage, and file claims.
          </p>
        </div>

        <div className="flex items-center gap-2 self-start sm:self-auto">
          <Link
            to="/policyholder"
            className="inline-flex items-center gap-2 rounded-xl border border-slate-200 bg-white px-4 py-2 text-xs font-semibold text-slate-700 shadow-sm transition hover:bg-slate-50"
          >
            <span>Back to Dashboard</span>
          </Link>
        </div>
      </div>

      {/* ======================================================== */}
      {/* 2. SUCCESS VIEW (If Vehicle Successfully Registered)     */}
      {/* ======================================================== */}
      {registeredVehicle ? (
        <div className="rounded-2xl border border-emerald-200/80 bg-white p-6 shadow-sm sm:p-8 space-y-6">
          <div className="flex flex-col sm:flex-row sm:items-center gap-4 border-b border-slate-100 pb-6">
            <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl bg-emerald-50 text-emerald-600 border border-emerald-100">
              <CheckCircle2 className="h-6 w-6" />
            </div>
            <div>
              <div className="flex items-center gap-2">
                <h2 className="text-lg font-bold text-slate-900">Vehicle Successfully Registered!</h2>
                <span className="rounded-full bg-emerald-100 text-emerald-800 px-2.5 py-0.5 text-[10px] font-bold uppercase tracking-wider">
                  Active
                </span>
              </div>
              <p className="text-xs text-slate-500 mt-0.5">
                Your vehicle has been securely linked to your customer profile.
              </p>
            </div>
          </div>

          {/* Vehicle Card Summary */}
          <div className="rounded-xl border border-slate-200 bg-slate-50/60 p-5 space-y-4">
            <div className="flex items-start justify-between gap-3">
              <div>
                <span className="text-[10px] font-semibold uppercase tracking-wider text-slate-500">
                  Registration Plate
                </span>
                <div className="mt-1">
                  <span className="font-mono text-sm font-bold uppercase tracking-wider text-slate-900 bg-amber-50 border-2 border-slate-700 px-3 py-1 rounded shadow-inner inline-block">
                    {registeredVehicle.registrationNumber}
                  </span>
                </div>
              </div>
              <span className="rounded-full bg-slate-200/80 text-slate-700 px-2.5 py-1 text-xs font-semibold">
                Vehicle ID #{registeredVehicle.vehicleId}
              </span>
            </div>

            <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 border-t border-slate-200/60 pt-4 text-xs">
              <div>
                <span className="text-slate-400 block mb-0.5">Make &amp; Model</span>
                <strong className="text-slate-900">{registeredVehicle.make} {registeredVehicle.model}</strong>
              </div>
              <div>
                <span className="text-slate-400 block mb-0.5">Manufacture Year</span>
                <strong className="text-slate-900">{registeredVehicle.year}</strong>
              </div>
              <div>
                <span className="text-slate-400 block mb-0.5">Estimated IDV</span>
                <strong className="text-emerald-700 font-bold">
                  {formatCurrency(registeredVehicle.defaultInsuredDeclaredValue)}
                </strong>
              </div>
              <div>
                <span className="text-slate-400 block mb-0.5">Fuel Type</span>
                <strong className="text-slate-900">{registeredVehicle.fuelType || 'PETROL'}</strong>
              </div>
            </div>
          </div>

          {/* Next Steps Actions */}
          <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pt-2">
            <button
              type="button"
              onClick={handleRegisterAnother}
              className="inline-flex items-center gap-2 rounded-xl border border-slate-200 px-4 py-2.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition"
            >
              <PlusCircle className="h-4 w-4" />
              <span>Register Another Vehicle</span>
            </button>

            <div className="flex items-center gap-3">
              <button
                type="button"
                onClick={() => navigate('/policyholder')}
                className="rounded-xl border border-slate-200 px-4 py-2.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition"
              >
                Go to Dashboard
              </button>
              <Link
                to="/policyholder/quote"
                className="inline-flex items-center gap-2 rounded-xl bg-blue-600 px-5 py-2.5 text-xs font-semibold text-white shadow-sm hover:bg-blue-700 transition"
              >
                <Sparkles className="h-4 w-4" />
                <span>Get an Insurance Quote</span>
                <ArrowRight className="h-4 w-4" />
              </Link>
            </div>
          </div>
        </div>
      ) : (
        /* ======================================================== */
        /* 3. REGISTRATION FORM                                     */
        /* ======================================================== */
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-8">
          {/* Main Form Container */}
          <div className="lg:col-span-2 rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm sm:p-8 space-y-6">
            <div className="border-b border-slate-100 pb-4">
              <div className="flex items-center gap-2.5">
                <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-blue-50 text-blue-600">
                  <Car className="h-5 w-5" />
                </div>
                <div>
                  <h2 className="text-base font-bold text-slate-900">Vehicle Specification</h2>
                  <p className="text-xs text-slate-500">Provide official details as indicated in your vehicle RC book.</p>
                </div>
              </div>
            </div>

            {/* Error Banner */}
            {submitError && (
              <div
                role="alert"
                className="flex items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-xs text-red-900 shadow-sm"
              >
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-red-600" />
                <div className="flex-1 space-y-1">
                  <p className="font-bold">Vehicle Registration Failed</p>
                  <p>{submitError}</p>
                </div>
              </div>
            )}

            <form onSubmit={handleSubmit} className="space-y-6">
              {/* Registration Number Field */}
              <div className="space-y-1.5">
                <div className="flex items-center justify-between">
                  <label htmlFor="registrationNumber" className="block text-xs font-bold text-slate-700">
                    Registration Number (License Plate) <span className="text-red-500">*</span>
                  </label>
                  <span className="text-[11px] text-slate-400">e.g. KA-05-MC-5678 or MH12AB1234</span>
                </div>
                <div className="relative">
                  <input
                    id="registrationNumber"
                    name="registrationNumber"
                    type="text"
                    required
                    maxLength={30}
                    placeholder="KA-05-MC-5678"
                    value={formData.registrationNumber}
                    onChange={handleInputChange}
                    disabled={submitting}
                    className={`w-full font-mono uppercase rounded-xl border bg-white px-3.5 py-2.5 text-xs text-slate-900 placeholder-slate-400 shadow-sm transition focus:outline-none focus:ring-2 ${
                      formErrors.registrationNumber
                        ? 'border-red-300 focus:border-red-500 focus:ring-red-200'
                        : 'border-slate-300 focus:border-blue-600 focus:ring-blue-100'
                    }`}
                  />
                </div>
                {formErrors.registrationNumber && (
                  <p className="text-[11px] font-semibold text-red-600">{formErrors.registrationNumber}</p>
                )}
                <p className="text-[11px] text-slate-500">
                  Unique license plate number issued by the Regional Transport Office (RTO).
                </p>
              </div>

              {/* Vehicle Make Field */}
              <div className="space-y-1.5">
                <label htmlFor="make" className="block text-xs font-bold text-slate-700">
                  Vehicle Manufacturer (Make) <span className="text-red-500">*</span>
                </label>
                <input
                  id="make"
                  name="make"
                  type="text"
                  required
                  maxLength={80}
                  placeholder="e.g. Hyundai, Honda, Maruti Suzuki"
                  value={formData.make}
                  onChange={handleInputChange}
                  disabled={submitting}
                  className={`w-full rounded-xl border bg-white px-3.5 py-2.5 text-xs text-slate-900 placeholder-slate-400 shadow-sm transition focus:outline-none focus:ring-2 ${
                    formErrors.make
                      ? 'border-red-300 focus:border-red-500 focus:ring-red-200'
                      : 'border-slate-300 focus:border-blue-600 focus:ring-blue-100'
                  }`}
                />
                {formErrors.make && (
                  <p className="text-[11px] font-semibold text-red-600">{formErrors.make}</p>
                )}

                {/* Popular Make Chips */}
                <div className="pt-1 flex flex-wrap items-center gap-1.5">
                  <span className="text-[10px] text-slate-400">Quick select:</span>
                  {POPULAR_MAKES.map((m) => (
                    <button
                      key={m}
                      type="button"
                      disabled={submitting}
                      onClick={() => {
                        setFormData((prev) => ({ ...prev, make: m }));
                        if (formErrors.make) setFormErrors((prev) => ({ ...prev, make: undefined }));
                      }}
                      className={`text-[10px] px-2 py-0.5 rounded-lg border transition ${
                        formData.make === m
                          ? 'bg-blue-50 border-blue-300 text-blue-700 font-semibold'
                          : 'bg-slate-50 border-slate-200 text-slate-600 hover:bg-slate-100'
                      }`}
                    >
                      {m}
                    </button>
                  ))}
                </div>
              </div>

              {/* Vehicle Model Field */}
              <div className="space-y-1.5">
                <label htmlFor="model" className="block text-xs font-bold text-slate-700">
                  Vehicle Model <span className="text-red-500">*</span>
                </label>
                <input
                  id="model"
                  name="model"
                  type="text"
                  required
                  maxLength={80}
                  placeholder="e.g. i20, Swift, City, Nexon"
                  value={formData.model}
                  onChange={handleInputChange}
                  disabled={submitting}
                  className={`w-full rounded-xl border bg-white px-3.5 py-2.5 text-xs text-slate-900 placeholder-slate-400 shadow-sm transition focus:outline-none focus:ring-2 ${
                    formErrors.model
                      ? 'border-red-300 focus:border-red-500 focus:ring-red-200'
                      : 'border-slate-300 focus:border-blue-600 focus:ring-blue-100'
                  }`}
                />
                {formErrors.model && (
                  <p className="text-[11px] font-semibold text-red-600">{formErrors.model}</p>
                )}
              </div>

              {/* Manufacture Year Field */}
              <div className="space-y-1.5">
                <label htmlFor="manufactureYear" className="block text-xs font-bold text-slate-700">
                  Year of Manufacture <span className="text-red-500">*</span>
                </label>
                <select
                  id="manufactureYear"
                  name="manufactureYear"
                  required
                  value={formData.manufactureYear}
                  onChange={handleInputChange}
                  disabled={submitting}
                  className={`w-full rounded-xl border bg-white px-3.5 py-2.5 text-xs text-slate-900 shadow-sm transition focus:outline-none focus:ring-2 ${
                    formErrors.manufactureYear
                      ? 'border-red-300 focus:border-red-500 focus:ring-red-200'
                      : 'border-slate-300 focus:border-blue-600 focus:ring-blue-100'
                  }`}
                >
                  {availableYears.map((yr) => (
                    <option key={yr} value={yr}>
                      {yr} {yr === currentYear ? '(Current Year)' : ''}
                    </option>
                  ))}
                </select>
                {formErrors.manufactureYear && (
                  <p className="text-[11px] font-semibold text-red-600">{formErrors.manufactureYear}</p>
                )}
                <p className="text-[11px] text-slate-500">
                  Select the manufacture year specified on the registration certificate (1990 – {currentYear}).
                </p>
              </div>

              {/* Submit Buttons */}
              <div className="flex items-center justify-end gap-3 pt-4 border-t border-slate-100">
                <Link
                  to="/policyholder"
                  className="rounded-xl border border-slate-200 px-4 py-2.5 text-xs font-semibold text-slate-700 hover:bg-slate-50 transition"
                >
                  Cancel
                </Link>
                <button
                  type="submit"
                  disabled={submitting}
                  className="inline-flex items-center gap-2 rounded-xl bg-blue-600 hover:bg-blue-700 px-5 py-2.5 text-xs font-semibold text-white shadow-sm transition disabled:opacity-50"
                >
                  {submitting ? (
                    <>
                      <RotateCw className="h-4 w-4 animate-spin" />
                      <span>Registering Vehicle...</span>
                    </>
                  ) : (
                    <>
                      <Car className="h-4 w-4" />
                      <span>Register Vehicle</span>
                    </>
                  )}
                </button>
              </div>
            </form>
          </div>

          {/* Right Information & Guidance Sidebar */}
          <div className="space-y-6">
            {/* Why register card */}
            <div className="rounded-2xl border border-slate-200/80 bg-white p-6 shadow-sm space-y-4">
              <div className="flex items-center gap-2.5 text-slate-900 border-b border-slate-100 pb-3">
                <Shield className="h-5 w-5 text-blue-600" />
                <h3 className="text-sm font-bold">Why Register Your Vehicle?</h3>
              </div>
              <ul className="space-y-3 text-xs text-slate-600">
                <li className="flex items-start gap-2">
                  <span className="h-1.5 w-1.5 rounded-full bg-blue-600 mt-1.5 shrink-0"></span>
                  <span><strong>Instant Premium Calculation:</strong> Calculate quotes for Comprehensive, Third-Party, or Zero-Depreciation plans in seconds.</span>
                </li>
                <li className="flex items-start gap-2">
                  <span className="h-1.5 w-1.5 rounded-full bg-blue-600 mt-1.5 shrink-0"></span>
                  <span><strong>Automated IDV Valuation:</strong> The platform estimates standard Insured Declared Value (IDV) with age-adjusted depreciation.</span>
                </li>
                <li className="flex items-start gap-2">
                  <span className="h-1.5 w-1.5 rounded-full bg-blue-600 mt-1.5 shrink-0"></span>
                  <span><strong>Seamless FNOL Claim Filing:</strong> Easily report accidents and upload damage evidence mapped to your insured vehicle.</span>
                </li>
              </ul>
            </div>

            {/* Ownership & Security Notice */}
            <div className="rounded-2xl border border-blue-200/80 bg-blue-50/50 p-5 shadow-sm space-y-2">
              <div className="flex items-center gap-2 text-blue-900">
                <Info className="h-4 w-4 text-blue-600 shrink-0" />
                <h4 className="text-xs font-bold">Ownership &amp; Data Security</h4>
              </div>
              <p className="text-[11px] text-blue-800 leading-relaxed">
                Vehicles registered on MotorSure are strictly bound to your authenticated policyholder account. Your registration information is protected by industry-standard encryption and will never be shared with third parties.
              </p>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  ShieldCheck,
  User,
  Mail,
  Phone,
  Lock,
  Eye,
  EyeOff,
  AlertCircle,
  Loader2,
  ArrowRight,
  CheckCircle2,
  Sparkles,
  FileText,
  Car,
  Shield,
} from 'lucide-react';
import { useAuth } from '../../hooks/useAuth';

/**
 * Premium MotorSure Policyholder Registration Page.
 *
 * Features:
 * - Responsive split-screen layout matching the MotorSure login page.
 * - Captures the four backend-required registration fields:
 *   1. Full Name (fullName)
 *   2. Email Address (email)
 *   3. Phone Number (phone)
 *   4. Password (password - min 8 characters)
 * - Real-time client-side field validation.
 * - Password visibility toggle.
 * - Submission deduplication and loading spinner.
 * - Meaningful error presentation (including backend field validation errors).
 * - Clear post-registration success confirmation with automated redirect to /login.
 */
export function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();

  // Form input state matching backend RegistrationRequestDto
  const [formData, setFormData] = useState({
    fullName: '',
    email: '',
    phone: '',
    password: '',
  });

  // UI state
  const [showPassword, setShowPassword] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [errorMessage, setErrorMessage] = useState('');
  const [isSuccess, setIsSuccess] = useState(false);

  /**
   * Handles input changes and clears field-specific validation errors on edit.
   */
  const handleInputChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));

    // Clear field-specific error as the user types
    if (fieldErrors[name]) {
      setFieldErrors((prev) => ({ ...prev, [name]: '' }));
    }
    if (errorMessage) {
      setErrorMessage('');
    }
  };

  /**
   * Validates form inputs before submission.
   *
   * Enforces backend constraints:
   * - fullName: @NotBlank, max 255 chars
   * - email: @NotBlank, valid email format
   * - phone: @NotBlank, max 20 chars, valid phone pattern
   * - password: @NotBlank, min 8 chars
   *
   * @returns {boolean} true if all fields are valid, false otherwise
   */
  const validateForm = () => {
    const errors = {};
    const nameTrimmed = formData.fullName.trim();
    const emailTrimmed = formData.email.trim();
    const phoneTrimmed = formData.phone.trim();

    // Full name validation
    if (!nameTrimmed) {
      errors.fullName = 'Full name is required';
    } else if (nameTrimmed.length < 2) {
      errors.fullName = 'Full name must be at least 2 characters';
    } else if (nameTrimmed.length > 255) {
      errors.fullName = 'Full name must not exceed 255 characters';
    }

    // Email validation
    if (!emailTrimmed) {
      errors.email = 'Email address is required';
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(emailTrimmed)) {
      errors.email = 'Please enter a valid email address';
    }

    // Phone validation
    if (!phoneTrimmed) {
      errors.phone = 'Phone number is required';
    } else if (phoneTrimmed.length > 20) {
      errors.phone = 'Phone number must not exceed 20 characters';
    } else if (!/^[+]?[\d\s-]{7,20}$/.test(phoneTrimmed)) {
      errors.phone = 'Please enter a valid phone number (e.g. +91 9876543210)';
    }

    // Password validation (backend requires min 8 characters)
    if (!formData.password) {
      errors.password = 'Password is required';
    } else if (formData.password.length < 8) {
      errors.password = 'Password must be at least 8 characters';
    }

    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  };

  /**
   * Handles registration form submission.
   */
  const handleSubmit = async (e) => {
    e.preventDefault();

    // Guard against duplicate concurrent submissions
    if (isSubmitting || isSuccess) {
      return;
    }

    setErrorMessage('');

    if (!validateForm()) {
      return;
    }

    setIsSubmitting(true);

    try {
      // Build the exact payload expected by backend RegistrationRequestDto
      const registrationPayload = {
        fullName: formData.fullName.trim(),
        email: formData.email.trim(),
        phone: formData.phone.trim(),
        password: formData.password,
      };

      // Call the existing useAuth().register() method
      await register(registrationPayload);

      // Indicate success to the user
      setIsSuccess(true);

      // Redirect to /login after a brief delay so user reads the confirmation
      setTimeout(() => {
        navigate('/login', {
          replace: true,
          state: {
            registrationSuccess: true,
            registeredEmail: registrationPayload.email,
          },
        });
      }, 2000);
    } catch (err) {
      console.error('Registration error:', err);

      // If backend returns field-specific validation errors (MethodArgumentNotValidException)
      const backendFieldErrors = err.response?.data?.fieldErrors;
      if (backendFieldErrors && typeof backendFieldErrors === 'object') {
        setFieldErrors(backendFieldErrors);
      }

      // Format a meaningful error message (e.g. duplicate email from backend)
      const message =
        err.userMessage ||
        err.response?.data?.message ||
        err.message ||
        'Registration failed. Please check your information and try again.';
      setErrorMessage(message);
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="flex min-h-screen w-full bg-slate-900">
      {/* ======================================================== */}
      {/* LEFT SIDE: Brand Showcase (Visible on lg and larger)     */}
      {/* ======================================================== */}
      <div className="relative hidden w-full flex-col justify-between overflow-hidden bg-gradient-to-br from-slate-950 via-slate-900 to-blue-950 p-10 text-white lg:flex lg:w-1/2 xl:w-5/12 xl:p-14">
        {/* Decorative background glow */}
        <div className="pointer-events-none absolute -left-20 -top-20 h-96 w-96 rounded-full bg-blue-600/10 blur-3xl" />
        <div className="pointer-events-none absolute -bottom-24 -right-24 h-96 w-96 rounded-full bg-indigo-600/15 blur-3xl" />

        {/* Top Header: Brand Name */}
        <div className="relative z-10 flex items-center gap-3">
          <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-gradient-to-tr from-blue-600 to-blue-400 text-white shadow-lg shadow-blue-500/25">
            <ShieldCheck className="h-6 w-6" />
          </div>
          <div className="flex items-center gap-2">
            <span className="text-xl font-bold tracking-tight text-white">MotorSure</span>
            <span className="rounded-md bg-blue-500/10 px-2 py-0.5 text-[10px] font-semibold tracking-wider text-blue-300 ring-1 ring-blue-500/20">
              POLICYHOLDER
            </span>
          </div>
        </div>

        {/* Middle Showcase Content */}
        <div className="relative z-10 my-auto max-w-lg space-y-8 py-8">
          <div className="space-y-4">
            <div className="inline-flex items-center gap-2 rounded-full bg-blue-500/10 px-3 py-1 text-xs font-medium text-blue-300 ring-1 ring-blue-500/20">
              <Sparkles className="h-3.5 w-3.5 text-blue-400" />
              <span>Join MotorSure Today</span>
            </div>
            <h1 className="text-3xl font-extrabold tracking-tight text-white xl:text-4xl">
              Smarter Motor Insurance.{' '}
              <span className="block bg-gradient-to-r from-blue-400 via-sky-300 to-indigo-300 bg-clip-text text-transparent">
                Simpler Claims.
              </span>
            </h1>
            <p className="text-sm leading-relaxed text-slate-300 xl:text-base">
              Create your policyholder profile to buy custom motor coverage, manage your vehicles,
              and experience automated computer-vision claim settlements.
            </p>
          </div>

          {/* Feature Highlights for Policyholders */}
          <div className="space-y-3.5">
            <div className="flex items-start gap-3.5 rounded-xl border border-slate-800 bg-slate-900/60 p-3.5 backdrop-blur-sm">
              <div className="mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-blue-500/20 text-blue-400">
                <Shield className="h-4 w-4" />
              </div>
              <div>
                <h3 className="text-sm font-semibold text-white">Digital Policy Management</h3>
                <p className="text-xs text-slate-400">
                  Select comprehensive or third-party coverage, simulate quotes, and bind policies online.
                </p>
              </div>
            </div>

            <div className="flex items-start gap-3.5 rounded-xl border border-slate-800 bg-slate-900/60 p-3.5 backdrop-blur-sm">
              <div className="mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-indigo-500/20 text-indigo-400">
                <Car className="h-4 w-4" />
              </div>
              <div>
                <h3 className="text-sm font-semibold text-white">Vehicle Registration</h3>
                <p className="text-xs text-slate-400">
                  Register your private cars and commercial vehicles seamlessly under one account.
                </p>
              </div>
            </div>

            <div className="flex items-start gap-3.5 rounded-xl border border-slate-800 bg-slate-900/60 p-3.5 backdrop-blur-sm">
              <div className="mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-emerald-500/20 text-emerald-400">
                <FileText className="h-4 w-4" />
              </div>
              <div>
                <h3 className="text-sm font-semibold text-white">Fast-Track FNOL Filing</h3>
                <p className="text-xs text-slate-400">
                  Submit First Notice of Loss in minutes and upload accident evidence directly.
                </p>
              </div>
            </div>
          </div>
        </div>

        {/* Bottom Trust Note */}
        <div className="relative z-10 flex items-center justify-between border-t border-slate-800/80 pt-6 text-xs text-slate-400">
          <div className="flex items-center gap-2">
            <ShieldCheck className="h-3.5 w-3.5 text-blue-400" />
            <span>Secure Policyholder Registration</span>
          </div>
          <span>Policyholder Portal</span>
        </div>
      </div>

      {/* ======================================================== */}
      {/* RIGHT SIDE: Registration Form Card                       */}
      {/* ======================================================== */}
      <div className="flex min-h-screen w-full flex-col justify-center bg-slate-50 px-4 py-12 sm:px-6 lg:w-1/2 lg:px-8 xl:w-7/12">
        <div className="mx-auto w-full max-w-md">
          {/* Mobile-only Branding Header */}
          <div className="mb-8 flex flex-col items-center text-center lg:hidden">
            <div className="mb-3 flex h-12 w-12 items-center justify-center rounded-xl bg-blue-600 text-white shadow-md shadow-blue-500/20">
              <ShieldCheck className="h-7 w-7" />
            </div>
            <h2 className="text-2xl font-bold tracking-tight text-slate-900">MotorSure</h2>
            <p className="text-xs text-slate-500">Smarter Motor Insurance. Simpler Claims.</p>
          </div>

          {/* Form Card */}
          <div className="rounded-2xl bg-white p-8 shadow-xl shadow-slate-200/60 ring-1 ring-slate-200/80 sm:p-10">
            {isSuccess ? (
              /* Success Confirmation View */
              <div className="space-y-6 py-4 text-center">
                <div className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-emerald-100 text-emerald-600 shadow-inner">
                  <CheckCircle2 className="h-10 w-10 animate-bounce" />
                </div>
                <div className="space-y-2">
                  <h2 className="text-2xl font-bold text-slate-900">Account Created!</h2>
                  <p className="text-sm text-slate-600">
                    Your policyholder profile has been registered successfully.
                  </p>
                  <p className="text-xs text-slate-500">
                    Redirecting you to sign in with your new credentials...
                  </p>
                </div>

                <div className="pt-2">
                  <Link
                    to="/login"
                    className="flex w-full items-center justify-center gap-2 rounded-xl bg-blue-600 px-4 py-3 text-sm font-semibold text-white shadow-md shadow-blue-500/25 transition-all hover:bg-blue-700 active:bg-blue-800"
                  >
                    <span>Proceed to Sign In Now</span>
                    <ArrowRight className="h-4 w-4" />
                  </Link>
                </div>
              </div>
            ) : (
              /* Registration Form View */
              <>
                {/* Card Header */}
                <div className="mb-6 space-y-1 text-left">
                  <h2 className="text-2xl font-bold text-slate-900">Create an account</h2>
                  <p className="text-sm text-slate-500">
                    Register as a policyholder to manage policies, vehicles, and claims.
                  </p>
                </div>

                {/* Error Alert Banner */}
                {errorMessage && (
                  <div
                    role="alert"
                    className="mb-6 flex items-start gap-3 rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-800"
                  >
                    <AlertCircle className="mt-0.5 h-5 w-5 shrink-0 text-red-600" />
                    <div className="flex-1 font-medium leading-relaxed">{errorMessage}</div>
                  </div>
                )}

                {/* Registration Form */}
                <form onSubmit={handleSubmit} noValidate className="space-y-4">
                  {/* Full Name Input Field */}
                  <div className="space-y-1.5 text-left">
                    <label
                      htmlFor="fullName"
                      className="block text-xs font-semibold uppercase tracking-wider text-slate-700"
                    >
                      Full Name
                    </label>
                    <div className="relative rounded-xl shadow-sm">
                      <div className="pointer-events-none absolute inset-y-0 left-0 flex items-center pl-3.5 text-slate-400">
                        <User className="h-4 w-4" />
                      </div>
                      <input
                        id="fullName"
                        name="fullName"
                        type="text"
                        autoComplete="name"
                        disabled={isSubmitting}
                        value={formData.fullName}
                        onChange={handleInputChange}
                        placeholder="e.g. John Doe"
                        className={`block w-full rounded-xl border py-2.5 pl-10 pr-3 text-sm text-slate-900 placeholder:text-slate-400 transition-all focus:outline-none focus:ring-4 disabled:bg-slate-50 disabled:text-slate-500 ${
                          fieldErrors.fullName
                            ? 'border-red-400 focus:border-red-500 focus:ring-red-100'
                            : 'border-slate-300 focus:border-blue-600 focus:ring-blue-100'
                        }`}
                      />
                    </div>
                    {fieldErrors.fullName && (
                      <p className="text-xs font-medium text-red-600">{fieldErrors.fullName}</p>
                    )}
                  </div>

                  {/* Email Input Field */}
                  <div className="space-y-1.5 text-left">
                    <label
                      htmlFor="email"
                      className="block text-xs font-semibold uppercase tracking-wider text-slate-700"
                    >
                      Email Address
                    </label>
                    <div className="relative rounded-xl shadow-sm">
                      <div className="pointer-events-none absolute inset-y-0 left-0 flex items-center pl-3.5 text-slate-400">
                        <Mail className="h-4 w-4" />
                      </div>
                      <input
                        id="email"
                        name="email"
                        type="email"
                        autoComplete="email"
                        disabled={isSubmitting}
                        value={formData.email}
                        onChange={handleInputChange}
                        placeholder="you@example.com"
                        className={`block w-full rounded-xl border py-2.5 pl-10 pr-3 text-sm text-slate-900 placeholder:text-slate-400 transition-all focus:outline-none focus:ring-4 disabled:bg-slate-50 disabled:text-slate-500 ${
                          fieldErrors.email
                            ? 'border-red-400 focus:border-red-500 focus:ring-red-100'
                            : 'border-slate-300 focus:border-blue-600 focus:ring-blue-100'
                        }`}
                      />
                    </div>
                    {fieldErrors.email && (
                      <p className="text-xs font-medium text-red-600">{fieldErrors.email}</p>
                    )}
                  </div>

                  {/* Phone Number Input Field */}
                  <div className="space-y-1.5 text-left">
                    <label
                      htmlFor="phone"
                      className="block text-xs font-semibold uppercase tracking-wider text-slate-700"
                    >
                      Phone Number
                    </label>
                    <div className="relative rounded-xl shadow-sm">
                      <div className="pointer-events-none absolute inset-y-0 left-0 flex items-center pl-3.5 text-slate-400">
                        <Phone className="h-4 w-4" />
                      </div>
                      <input
                        id="phone"
                        name="phone"
                        type="tel"
                        autoComplete="tel"
                        disabled={isSubmitting}
                        value={formData.phone}
                        onChange={handleInputChange}
                        placeholder="+91 98765 43210"
                        className={`block w-full rounded-xl border py-2.5 pl-10 pr-3 text-sm text-slate-900 placeholder:text-slate-400 transition-all focus:outline-none focus:ring-4 disabled:bg-slate-50 disabled:text-slate-500 ${
                          fieldErrors.phone
                            ? 'border-red-400 focus:border-red-500 focus:ring-red-100'
                            : 'border-slate-300 focus:border-blue-600 focus:ring-blue-100'
                        }`}
                      />
                    </div>
                    {fieldErrors.phone && (
                      <p className="text-xs font-medium text-red-600">{fieldErrors.phone}</p>
                    )}
                  </div>

                  {/* Password Input Field */}
                  <div className="space-y-1.5 text-left">
                    <div className="flex items-center justify-between">
                      <label
                        htmlFor="password"
                        className="block text-xs font-semibold uppercase tracking-wider text-slate-700"
                      >
                        Password
                      </label>
                      <span className="text-[11px] text-slate-400">Min. 8 characters</span>
                    </div>
                    <div className="relative rounded-xl shadow-sm">
                      <div className="pointer-events-none absolute inset-y-0 left-0 flex items-center pl-3.5 text-slate-400">
                        <Lock className="h-4 w-4" />
                      </div>
                      <input
                        id="password"
                        name="password"
                        type={showPassword ? 'text' : 'password'}
                        autoComplete="new-password"
                        disabled={isSubmitting}
                        value={formData.password}
                        onChange={handleInputChange}
                        placeholder="Create a strong password"
                        className={`block w-full rounded-xl border py-2.5 pl-10 pr-10 text-sm text-slate-900 placeholder:text-slate-400 transition-all focus:outline-none focus:ring-4 disabled:bg-slate-50 disabled:text-slate-500 ${
                          fieldErrors.password
                            ? 'border-red-400 focus:border-red-500 focus:ring-red-100'
                            : 'border-slate-300 focus:border-blue-600 focus:ring-blue-100'
                        }`}
                      />
                      {/* Show/Hide Password Toggle Button */}
                      <button
                        type="button"
                        disabled={isSubmitting}
                        onClick={() => setShowPassword((prev) => !prev)}
                        className="absolute inset-y-0 right-0 flex items-center pr-3.5 text-slate-400 transition-colors hover:text-slate-600 focus:outline-none disabled:cursor-not-allowed"
                        aria-label={showPassword ? 'Hide password' : 'Show password'}
                      >
                        {showPassword ? (
                          <EyeOff className="h-4 w-4" />
                        ) : (
                          <Eye className="h-4 w-4" />
                        )}
                      </button>
                    </div>
                    {fieldErrors.password && (
                      <p className="text-xs font-medium text-red-600">{fieldErrors.password}</p>
                    )}
                  </div>

                  {/* Submit Button */}
                  <button
                    type="submit"
                    disabled={isSubmitting}
                    className="mt-2 flex w-full items-center justify-center gap-2 rounded-xl bg-blue-600 px-4 py-3 text-sm font-semibold text-white shadow-md shadow-blue-500/25 transition-all hover:bg-blue-700 active:bg-blue-800 focus:outline-none focus:ring-4 focus:ring-blue-100 disabled:cursor-not-allowed disabled:opacity-60"
                  >
                    {isSubmitting ? (
                      <>
                        <Loader2 className="h-4 w-4 animate-spin" />
                        <span>Creating account...</span>
                      </>
                    ) : (
                      <>
                        <span>Create Account</span>
                        <ArrowRight className="h-4 w-4" />
                      </>
                    )}
                  </button>
                </form>

                {/* Login Navigation Link */}
                <div className="mt-8 border-t border-slate-100 pt-6 text-center">
                  <p className="text-xs text-slate-600">
                    Already have an account?{' '}
                    <Link
                      to="/login"
                      className="font-semibold text-blue-600 transition-colors hover:text-blue-700 hover:underline"
                    >
                      Sign In
                    </Link>
                  </p>
                </div>
              </>
            )}
          </div>

          {/* Bottom Copyright Footer */}
          <footer className="mt-8 text-center text-xs text-slate-400">
            &copy; {new Date().getFullYear()} MotorSure Insurance Platform. All rights reserved.
          </footer>
        </div>
      </div>
    </div>
  );
}

export default RegisterPage;

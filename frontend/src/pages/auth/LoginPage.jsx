import { useState } from 'react';
import { Link, useNavigate, useLocation } from 'react-router-dom';
import {
  ShieldCheck,
  Mail,
  Lock,
  Eye,
  EyeOff,
  AlertCircle,
  Loader2,
  ArrowRight,
  Zap,
  Cpu,
  CheckCircle2,
  Sparkles,
} from 'lucide-react';
import { useAuth } from '../../hooks/useAuth';
import { USER_ROLES } from '../../utils/constants';

/**
 * Resolves the destination route based on the authenticated user's role.
 *
 * @param {string} role - USER_ROLES value
 * @returns {string} Target path
 */
function getRoleDefaultPath(role) {
  switch (role) {
    case USER_ROLES.POLICYHOLDER:
      return '/policyholder';
    case USER_ROLES.ADJUSTER:
      return '/adjuster';
    case USER_ROLES.ADMIN:
      return '/admin';
    default:
      return '/';
  }
}

/**
 * Premium MotorSure Login Page.
 *
 * Features:
 * - Responsive split-screen layout (Navy blue showcase on desktop, clean form on right).
 * - Real-time client-side field validation.
 * - Show/hide password toggle.
 * - Role-based post-login redirection with preservation of intended destination.
 * - Loading indicator and submission deduplication.
 * - Backend error alert presentation.
 */
export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();

  // Form input state
  const [formData, setFormData] = useState({
    email: location.state?.registeredEmail || '',
    password: '',
  });

  // UI state
  const [showPassword, setShowPassword] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState({});
  const [errorMessage, setErrorMessage] = useState('');

  /**
   * Handles input changes and clears field-specific validation errors on edit.
   */
  const handleInputChange = (e) => {
    const { name, value } = e.target;
    setFormData((prev) => ({ ...prev, [name]: value }));

    // Clear error for the current field as the user types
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
   * @returns {boolean} true if valid, false otherwise
   */
  const validateForm = () => {
    const errors = {};
    const emailTrimmed = formData.email.trim();

    if (!emailTrimmed) {
      errors.email = 'Email address is required';
    } else if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(emailTrimmed)) {
      errors.email = 'Please enter a valid email address';
    }

    if (!formData.password) {
      errors.password = 'Password is required';
    }

    setFieldErrors(errors);
    return Object.keys(errors).length === 0;
  };

  /**
   * Handles user sign-in submission.
   */
  const handleSubmit = async (e) => {
    e.preventDefault();

    // Guard against duplicate concurrent submissions
    if (isSubmitting) {
      return;
    }

    setErrorMessage('');

    if (!validateForm()) {
      return;
    }

    setIsSubmitting(true);

    try {
      // Authenticate against Spring Boot POST /api/auth/login
      const authData = await login(formData.email.trim(), formData.password);

      // Determine the destination: either the protected route the user originally tried to access,
      // or the role's default dashboard.
      const userRole = authData?.role;
      const defaultPath = getRoleDefaultPath(userRole);
      const redirectPath =
        location.state?.from?.pathname || location.state?.from || defaultPath;

      navigate(redirectPath, { replace: true });
    } catch (err) {
      console.error('Authentication error:', err);
      // userMessage was formatted by axiosClient response interceptor
      const message =
        err.userMessage ||
        err.response?.data?.message ||
        err.message ||
        'Invalid email or password. Please try again.';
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
        {/* Subtle decorative background glow */}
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
              ENTERPRISE
            </span>
          </div>
        </div>

        {/* Middle Showcase Content */}
        <div className="relative z-10 my-auto max-w-lg space-y-8 py-8">
          <div className="space-y-4">
            <div className="inline-flex items-center gap-2 rounded-full bg-blue-500/10 px-3 py-1 text-xs font-medium text-blue-300 ring-1 ring-blue-500/20">
              <Sparkles className="h-3.5 w-3.5 text-blue-400" />
              <span>Next-Gen Insurance Automation</span>
            </div>
            <h1 className="text-3xl font-extrabold tracking-tight text-white xl:text-4xl">
              Smarter Motor Insurance.{' '}
              <span className="block bg-gradient-to-r from-blue-400 via-sky-300 to-indigo-300 bg-clip-text text-transparent">
                Simpler Claims.
              </span>
            </h1>
            <p className="text-sm leading-relaxed text-slate-300 xl:text-base">
              An enterprise claims platform uniting automated policy administration,
              computer-vision damage assessment, and real-time adjuster workflows.
            </p>
          </div>

          {/* Feature Highlights */}
          <div className="space-y-3.5">
            <div className="flex items-start gap-3.5 rounded-xl border border-slate-800 bg-slate-900/60 p-3.5 backdrop-blur-sm">
              <div className="mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-blue-500/20 text-blue-400">
                <Zap className="h-4 w-4" />
              </div>
              <div>
                <h3 className="text-sm font-semibold text-white">Instant FNOL Processing</h3>
                <p className="text-xs text-slate-400">
                  Register First Notice of Loss with automated vehicle coverage verification.
                </p>
              </div>
            </div>

            <div className="flex items-start gap-3.5 rounded-xl border border-slate-800 bg-slate-900/60 p-3.5 backdrop-blur-sm">
              <div className="mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-indigo-500/20 text-indigo-400">
                <Cpu className="h-4 w-4" />
              </div>
              <div>
                <h3 className="text-sm font-semibold text-white">Vision AI Damage Assessment</h3>
                <p className="text-xs text-slate-400">
                  Automated vehicle component detection, bounding boxes, and severity ratings.
                </p>
              </div>
            </div>

            <div className="flex items-start gap-3.5 rounded-xl border border-slate-800 bg-slate-900/60 p-3.5 backdrop-blur-sm">
              <div className="mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-lg bg-emerald-500/20 text-emerald-400">
                <CheckCircle2 className="h-4 w-4" />
              </div>
              <div>
                <h3 className="text-sm font-semibold text-white">Role-Based Adjuster Dispatch</h3>
                <p className="text-xs text-slate-400">
                  Strictly isolated queues for Policyholders, Adjusters, and System Admins.
                </p>
              </div>
            </div>
          </div>
        </div>

        {/* Bottom Trust Note */}
        <div className="relative z-10 flex items-center justify-between border-t border-slate-800/80 pt-6 text-xs text-slate-400">
          <div className="flex items-center gap-2">
            <Lock className="h-3.5 w-3.5 text-blue-400" />
            <span>Secure JWT-Authenticated Session</span>
          </div>
          <span>v1.0.0</span>
        </div>
      </div>

      {/* ======================================================== */}
      {/* RIGHT SIDE: Login Card                                   */}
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
            {/* Card Header */}
            <div className="mb-6 space-y-1 text-left">
              <h2 className="text-2xl font-bold text-slate-900">Welcome back</h2>
              <p className="text-sm text-slate-500">
                Enter your credentials to access your insurance portal.
              </p>
            </div>

            {/* Registration Success Banner */}
            {location.state?.registrationSuccess && !errorMessage && (
              <div
                role="status"
                className="mb-6 flex items-start gap-3 rounded-xl border border-emerald-200 bg-emerald-50 p-4 text-sm text-emerald-800"
              >
                <CheckCircle2 className="mt-0.5 h-5 w-5 shrink-0 text-emerald-600" />
                <div className="flex-1 font-medium leading-relaxed">
                  Account created successfully! Please sign in with your credentials.
                </div>
              </div>
            )}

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

            {/* Login Form */}
            <form onSubmit={handleSubmit} noValidate className="space-y-5">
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
                    placeholder="name@motorinsurance.com"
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

              {/* Password Input Field */}
              <div className="space-y-1.5 text-left">
                <div className="flex items-center justify-between">
                  <label
                    htmlFor="password"
                    className="block text-xs font-semibold uppercase tracking-wider text-slate-700"
                  >
                    Password
                  </label>
                </div>
                <div className="relative rounded-xl shadow-sm">
                  <div className="pointer-events-none absolute inset-y-0 left-0 flex items-center pl-3.5 text-slate-400">
                    <Lock className="h-4 w-4" />
                  </div>
                  <input
                    id="password"
                    name="password"
                    type={showPassword ? 'text' : 'password'}
                    autoComplete="current-password"
                    disabled={isSubmitting}
                    value={formData.password}
                    onChange={handleInputChange}
                    placeholder="Enter your password"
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
                    <span>Signing in...</span>
                  </>
                ) : (
                  <>
                    <span>Sign In</span>
                    <ArrowRight className="h-4 w-4" />
                  </>
                )}
              </button>
            </form>

            {/* Registration Navigation Link */}
            <div className="mt-8 border-t border-slate-100 pt-6 text-center">
              <p className="text-xs text-slate-600">
                Don&apos;t have an account?{' '}
                <Link
                  to="/register"
                  className="font-semibold text-blue-600 transition-colors hover:text-blue-700 hover:underline"
                >
                  Register as Policyholder
                </Link>
              </p>
            </div>
          </div>

          {/* Bottom Security / Copyright Footer */}
          <footer className="mt-8 text-center text-xs text-slate-400">
            &copy; {new Date().getFullYear()} MotorSure Insurance Platform. All rights reserved.
          </footer>
        </div>
      </div>
    </div>
  );
}

export default LoginPage;

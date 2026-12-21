import { useState, useEffect, useCallback } from 'react';
import { Loader2, AlertCircle, RotateCw } from 'lucide-react';
import { adminApi } from '../api/adminApi';

/**
 * Reusable dropdown component for selecting an active certified adjuster.
 *
 * Requirements:
 * - Fetches active adjusters dynamically from GET /api/admin/adjusters.
 * - Displays ONLY the adjuster's full name.
 * - Never exposes or displays numeric user IDs, emails, or database keys.
 * - Stores and emits the selected numeric ID internally to the parent form.
 * - Handles loading, error (with retry), and empty states cleanly.
 *
 * @param {Object} props
 * @param {number|string|null} props.value - Currently selected adjuster ID
 * @param {function(number, Object): void} props.onChange - Callback invoked with (adjusterId, adjusterObj)
 * @param {boolean} [props.disabled=false] - Whether the select input is disabled
 * @param {string} [props.id='adjuster-select'] - HTML id attribute
 * @param {string} [props.label='Select Adjuster'] - Label text
 * @param {function(boolean): void} [props.onLoadingChange] - Optional callback notifying loading state
 * @param {function(Array): void} [props.onAdjustersLoaded] - Optional callback with list of loaded adjusters
 */
export function AdjusterSelect({
  value,
  onChange,
  disabled = false,
  id = 'adjuster-select',
  label = 'Select Adjuster',
  onLoadingChange,
  onAdjustersLoaded,
}) {
  const [adjusters, setAdjusters] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const fetchAdjusters = useCallback(async () => {
    setLoading(true);
    setError('');
    if (onLoadingChange) onLoadingChange(true);

    try {
      const data = await adminApi.getActiveAdjusters();
      const list = Array.isArray(data) ? data : [];
      setAdjusters(list);
      if (onAdjustersLoaded) onAdjustersLoaded(list);
    } catch (err) {
      console.error('Failed to load active adjusters:', err);
      const message =
        err.response?.data?.message ||
        err.userMessage ||
        'Unable to load available adjusters. Please try again.';
      setError(message);
    } finally {
      setLoading(false);
      if (onLoadingChange) onLoadingChange(false);
    }
  }, [onLoadingChange, onAdjustersLoaded]);

  useEffect(() => {
    let isMounted = true;

    async function loadInitialAdjusters() {
      try {
        const data = await adminApi.getActiveAdjusters();
        if (!isMounted) return;
        const list = Array.isArray(data) ? data : [];
        setAdjusters(list);
        if (onAdjustersLoaded) onAdjustersLoaded(list);
      } catch (err) {
        if (!isMounted) return;
        console.error('Failed to load active adjusters:', err);
        const message =
          err.response?.data?.message ||
          err.userMessage ||
          'Unable to load available adjusters. Please try again.';
        setError(message);
      } finally {
        if (isMounted) {
          setLoading(false);
          if (onLoadingChange) onLoadingChange(false);
        }
      }
    }

    loadInitialAdjusters();

    return () => {
      isMounted = false;
    };
  }, [onAdjustersLoaded, onLoadingChange]);

  const handleChange = (e) => {
    const selectedId = Number(e.target.value);
    const selectedObj = adjusters.find((a) => a.id === selectedId) || null;
    onChange(selectedId, selectedObj);
  };

  return (
    <div className="space-y-2">
      {label && (
        <label htmlFor={id} className="block text-xs font-bold text-slate-700">
          {label} <span className="text-red-500">*</span>
        </label>
      )}

      {loading && (
        <div className="flex items-center gap-2 rounded-xl border border-slate-200 bg-slate-50 px-3.5 py-2.5 text-xs text-slate-500">
          <Loader2 className="h-4 w-4 animate-spin text-blue-600" />
          <span>Loading available adjusters...</span>
        </div>
      )}

      {!loading && error && (
        <div
          role="alert"
          className="flex items-start justify-between gap-2.5 rounded-xl border border-red-200 bg-red-50 p-3 text-xs text-red-900"
        >
          <div className="flex items-start gap-2">
            <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-red-600" />
            <div>
              <p className="font-semibold">Failed to load adjusters</p>
              <p className="mt-0.5 text-red-700">{error}</p>
            </div>
          </div>
          <button
            type="button"
            onClick={fetchAdjusters}
            className="inline-flex items-center gap-1 rounded-lg border border-red-300 bg-white px-2.5 py-1 text-[11px] font-semibold text-red-700 shadow-sm hover:bg-red-50 transition"
          >
            <RotateCw className="h-3 w-3" />
            Retry
          </button>
        </div>
      )}

      {!loading && !error && adjusters.length === 0 && (
        <div className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-xs text-amber-900">
          <p className="font-semibold">No active adjusters available.</p>
          <p className="mt-0.5 text-amber-700">
            There are currently no active certified adjusters configured in the system.
          </p>
        </div>
      )}

      {!loading && !error && adjusters.length > 0 && (
        <select
          id={id}
          value={value || ''}
          onChange={handleChange}
          disabled={disabled}
          className="w-full rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-xs font-medium text-slate-900 shadow-sm focus:border-blue-600 focus:outline-none focus:ring-2 focus:ring-blue-100 disabled:bg-slate-100 disabled:text-slate-400"
        >
          <option value="" disabled>
            Choose an adjuster
          </option>
          {adjusters.map((adj) => (
            <option key={adj.id} value={adj.id}>
              {adj.fullName}
            </option>
          ))}
        </select>
      )}
    </div>
  );
}

export default AdjusterSelect;

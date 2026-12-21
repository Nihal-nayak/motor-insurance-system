import { Link } from 'react-router-dom';
import { FileQuestion, ArrowLeft } from 'lucide-react';

/**
 * HTTP 404 Not Found Page.
 */
export function NotFoundPage() {
  return (
    <div className="flex min-h-[70vh] flex-col items-center justify-center text-center">
      <div className="mb-4 flex h-16 w-16 items-center justify-center rounded-2xl bg-slate-100 text-slate-500">
        <FileQuestion className="h-9 w-9" />
      </div>

      <h1 className="text-2xl font-bold text-slate-900 sm:text-3xl">Page Not Found</h1>
      <p className="mt-2 text-sm text-slate-600">
        The requested page does not exist or has been moved.
      </p>

      <div className="mt-6">
        <Link
          to="/"
          className="inline-flex items-center gap-2 rounded-lg bg-blue-600 px-4 py-2 text-sm font-semibold text-white shadow-sm transition hover:bg-blue-700 focus:outline-none"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Return Home</span>
        </Link>
      </div>
    </div>
  );
}
export default NotFoundPage;

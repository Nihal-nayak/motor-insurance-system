import { BrowserRouter } from 'react-router-dom';
import { AuthProvider } from './context/AuthProvider';
import { AppRoutes } from './routes/AppRoutes';

/**
 * Root Application Component.
 *
 * Provides:
 * 1. BrowserRouter for client-side routing.
 * 2. AuthProvider for global authentication state.
 * 3. AppRoutes declaring the role-protected application structure.
 */
function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </BrowserRouter>
  );
}

export default App;

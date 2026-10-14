import { Link, Navigate, Outlet } from 'react-router-dom';
import { homePathForRole, type UserRole } from '../api/auth';
import { useAuth } from '../auth/authContext';
import { logApiError } from '../api/errors';

export default function ProtectedRoute({ roles }: { roles?: readonly UserRole[] }) {
  const { status, user, verifySession, logout } = useAuth();
  if (status === 'loading') {
    return <div role="status" className="min-h-screen bg-lt-bg flex items-center justify-center text-lt-muted">Verifying session...</div>;
  }
  if (status === 'error') {
    return <div className="min-h-screen bg-lt-bg flex flex-col items-center justify-center gap-4 text-lt-muted">
      <p role="alert">Your session could not be verified. Please try again.</p>
      <button onClick={() => { void verifySession(); }}>Retry</button>
      <Link to="/login" onClick={() => { void logout().catch(error => logApiError('Logout request failed', error)); }}>Sign in again</Link>
    </div>;
  }
  if (status !== 'authenticated' || !user) return <Navigate to="/login" replace />;
  if (roles && !roles.includes(user.role)) {
    return <div className="min-h-screen bg-lt-bg flex flex-col items-center justify-center gap-4 text-lt-muted">
      <p role="alert">You do not have permission to access this page.</p>
      <Link to={homePathForRole(user.role)}>Back to your workspace</Link>
    </div>;
  }
  return <Outlet />;
}

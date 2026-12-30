import { Navigate, useLocation } from 'react-router-dom';
import { homeFor } from '../App.jsx';
import { useAuth } from '../context/AuthContext.jsx';

/**
 * Renders its children only for a logged-in user with the required role.
 * This is for user experience only: the real protection is on the server,
 * which rejects the API calls whatever the browser shows.
 */
export default function ProtectedRoute({ role, children }) {
  const { user, loading } = useAuth();
  const location = useLocation();

  if (loading) {
    return <div className="page-loading" data-testid="page-loading">Loading…</div>;
  }
  if (!user) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }
  if (role && user.role !== role) {
    return <Navigate to={homeFor(user)} replace />;
  }
  return children;
}

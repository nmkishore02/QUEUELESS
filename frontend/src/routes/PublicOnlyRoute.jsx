import { Navigate } from 'react-router-dom';
import { homeFor } from '../App.jsx';
import { useAuth } from '../context/AuthContext.jsx';

/** Login and register pages: someone already logged in is sent to their dashboard. */
export default function PublicOnlyRoute({ children }) {
  const { user, loading } = useAuth();

  if (loading) {
    return <div className="page-loading" data-testid="page-loading">Loading…</div>;
  }
  return user ? <Navigate to={homeFor(user)} replace /> : children;
}

import { useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext.jsx';
import { useToast } from '../context/ToastContext.jsx';

export default function AppHeader() {
  const { user, logout } = useAuth();
  const toast = useToast();
  const navigate = useNavigate();

  function handleLogout() {
    logout();
    toast.info('You have been logged out');
    navigate('/login', { replace: true });
  }

  return (
    <header className="app-header">
      <div className="app-header-inner">
        <div className="brand">
          <div className="brand-mark">Q</div>
          <span>QUEUELESS</span>
        </div>
        <div className="header-user">
          <div className="header-user-text">
            <span className="header-user-name" data-testid="user-name">{user.fullName}</span>
            <span className="header-user-role" data-testid="user-role">{user.role === 'ADMIN' ? 'Administrator' : 'Customer'}</span>
          </div>
          <button type="button" className="btn btn-ghost" data-testid="logout-btn" onClick={handleLogout}>
            Log out
          </button>
        </div>
      </div>
    </header>
  );
}

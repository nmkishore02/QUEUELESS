import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import * as authApi from '../api/auth.js';
import { setUnauthorizedHandler, tokenStore } from '../api/client.js';
import { useToast } from './ToastContext.jsx';

const AuthContext = createContext(null);

/**
 * Holds who is logged in. Any component can call useAuth() instead of the
 * user being passed down through every level as props.
 */
export function AuthProvider({ children }) {
  const toast = useToast();
  const [user, setUser] = useState(null);
  // True until we know whether a stored token is still valid, so protected
  // pages do not flash the login screen on refresh.
  const [loading, setLoading] = useState(Boolean(tokenStore.get()));

  const logout = useCallback(() => {
    tokenStore.clear();
    setUser(null);
  }, []);

  // On first load: if a token was stored, ask the server who it belongs to.
  useEffect(() => {
    if (!tokenStore.get()) {
      return;
    }
    authApi.me()
      .then(setUser)
      .catch(() => tokenStore.clear())
      .finally(() => setLoading(false));
  }, []);

  // Any 401 from the API later on (expired token) ends the session.
  useEffect(() => {
    setUnauthorizedHandler(() => {
      if (tokenStore.get()) {
        logout();
        toast.error('Your session has expired. Please log in again.');
      }
    });
    return () => setUnauthorizedHandler(null);
  }, [logout, toast]);

  const login = useCallback(async (email, password) => {
    const response = await authApi.login(email, password);
    tokenStore.set(response.token);
    setUser(response.user);
    return response.user;
  }, []);

  const value = useMemo(() => ({ user, loading, login, logout }), [user, loading, login, logout]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  return useContext(AuthContext);
}

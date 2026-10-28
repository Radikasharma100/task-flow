import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { authApi } from '../api/authApi';
import { setUnauthorizedHandler } from '../api/client';
import type { User } from '../api/types';
import { getTokenExpiry, isTokenExpired } from './jwt';
import { tokenStorage } from './tokenStorage';

interface AuthContextValue {
  token: string | null;
  user: User | null;
  isAuthenticated: boolean;
  /** Message shown on the login page after a forced logout (e.g. expired session). */
  notice: string | null;
  login: (email: string, password: string) => Promise<void>;
  register: (name: string, email: string, password: string) => Promise<void>;
  logout: (notice?: string) => void;
  clearNotice: () => void;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

const EXPIRED_MESSAGE = 'Your session has expired. Please log in again.';

/** Reads the stored session once at start-up, discarding a token that has already expired. */
function readInitialSession(): { token: string | null; expired: boolean } {
  const stored = tokenStorage.get();
  if (stored && isTokenExpired(stored)) {
    return { token: null, expired: true };
  }
  return { token: stored, expired: false };
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [initial] = useState(readInitialSession);
  const [token, setToken] = useState<string | null>(initial.token);
  const [user, setUser] = useState<User | null>(() => (initial.token ? tokenStorage.getUser<User>() : null));
  const [notice, setNotice] = useState<string | null>(initial.expired ? EXPIRED_MESSAGE : null);

  const logout = useCallback(
    (message?: string) => {
      tokenStorage.clear();
      setToken(null);
      setUser(null);
      setNotice(message ?? null);
      queryClient.clear();
    },
    [queryClient],
  );

  // Drop an already-expired token found at start-up (kept out of the state initialiser so it stays pure).
  useEffect(() => {
    if (initial.expired) tokenStorage.clear();
  }, [initial.expired]);

  // Backend said 401 → drop the session; ProtectedRoute then redirects to /login.
  useEffect(() => {
    setUnauthorizedHandler((message) => logout(message));
    return () => setUnauthorizedHandler(null);
  }, [logout]);

  // Log out automatically the moment the token expires.
  useEffect(() => {
    if (!token) return undefined;
    const expiry = getTokenExpiry(token);
    if (expiry === null) return undefined;
    const delay = expiry - Date.now();
    if (delay <= 0) {
      logout(EXPIRED_MESSAGE);
      return undefined;
    }
    const timer = window.setTimeout(() => logout(EXPIRED_MESSAGE), Math.min(delay, 2_147_483_647));
    return () => window.clearTimeout(timer);
  }, [token, logout]);

  const login = useCallback(async (email: string, password: string) => {
    const response = await authApi.login({ email, password });
    tokenStorage.set(response.token);
    tokenStorage.setUser(response.user);
    setNotice(null);
    setUser(response.user);
    setToken(response.token);
  }, []);

  const register = useCallback(
    async (name: string, email: string, password: string) => {
      await authApi.register({ name, email, password });
      await login(email, password);
    },
    [login],
  );

  const value = useMemo<AuthContextValue>(
    () => ({
      token,
      user,
      isAuthenticated: token !== null,
      notice,
      login,
      register,
      logout,
      clearNotice: () => setNotice(null),
    }),
    [token, user, notice, login, register, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) throw new Error('useAuth must be used inside <AuthProvider>');
  return context;
}

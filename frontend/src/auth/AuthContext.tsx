import { createContext, ReactNode, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, tokenStore } from '../api/client';

export interface Session {
  token: string;
  username: string;
  roles: string[];
  exp: number; // seconds since epoch
}

export function parseJwt(token: string): Session | null {
  try {
    const payload = token.split('.')[1];
    const json = JSON.parse(atob(payload.replace(/-/g, '+').replace(/_/g, '/')));
    if (!json.sub || !json.exp) return null;
    return { token, username: json.sub, roles: json.roles ?? [], exp: json.exp };
  } catch {
    return null;
  }
}

function loadSession(): Session | null {
  const token = tokenStore.get();
  if (!token) return null;
  const session = parseJwt(token);
  if (!session || session.exp * 1000 <= Date.now()) {
    tokenStore.clear();
    return null;
  }
  return session;
}

interface AuthContextValue {
  session: Session | null;
  isCustomer: boolean;
  isAdmin: boolean;
  login: (username: string, password: string) => Promise<void>;
  logout: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [session, setSession] = useState<Session | null>(loadSession);

  const logout = useCallback(() => {
    tokenStore.clear();
    setSession(null);
  }, []);

  const login = useCallback(async (username: string, password: string) => {
    const res = await api.login(username, password);
    const parsed = parseJwt(res.accessToken);
    if (!parsed) throw new Error('Received an invalid token from the server');
    tokenStore.set(res.accessToken);
    setSession(parsed);
  }, []);

  // log out when any API call reports an expired/invalid token, and when the token expires
  useEffect(() => {
    window.addEventListener('zbank:unauthorized', logout);
    return () => window.removeEventListener('zbank:unauthorized', logout);
  }, [logout]);

  useEffect(() => {
    if (!session) return;
    const ms = session.exp * 1000 - Date.now();
    const timer = window.setTimeout(logout, Math.max(ms, 0));
    return () => window.clearTimeout(timer);
  }, [session, logout]);

  const value = useMemo<AuthContextValue>(
    () => ({
      session,
      isCustomer: !!session?.roles.includes('ROLE_CUSTOMER'),
      isAdmin: !!session?.roles.includes('ROLE_ADMIN'),
      login,
      logout,
    }),
    [session, login, logout],
  );
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}

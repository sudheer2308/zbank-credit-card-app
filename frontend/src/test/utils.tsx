import { ReactElement } from 'react';
import { render } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AuthProvider } from '../auth/AuthContext';
import { tokenStore } from '../api/client';

/** Builds an unsigned JWT-shaped string; the UI only reads the payload. */
export function fakeToken(sub: string, roles: string[], expiresInSeconds = 600): string {
  const b64 = (o: object) => btoa(JSON.stringify(o)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_');
  return `${b64({ alg: 'HS256' })}.${b64({ sub, roles, exp: Math.floor(Date.now() / 1000) + expiresInSeconds })}.sig`;
}

export function signIn(sub: string, role: 'ROLE_CUSTOMER' | 'ROLE_ADMIN', expiresInSeconds = 600) {
  tokenStore.set(fakeToken(sub, [role], expiresInSeconds));
}

export function renderApp(ui: ReactElement, route = '/') {
  return render(<MemoryRouter initialEntries={[route]}><AuthProvider>{ui}</AuthProvider></MemoryRouter>);
}

import type {
  ApplicationEditData, ApplicationResponse, ApplicationSummary, ApplyPayload, CardResponse, ChangePinPayload, ChangePinResponse, TokenResponse,
} from './types';

const TOKEN_KEY = 'zbank.token';

export const tokenStore = {
  get: () => sessionStorage.getItem(TOKEN_KEY),
  set: (token: string) => sessionStorage.setItem(TOKEN_KEY, token),
  clear: () => sessionStorage.removeItem(TOKEN_KEY),
};

export class ApiError extends Error {
  constructor(public status: number, message: string, public details: string[] = []) {
    super(message);
    this.name = 'ApiError';
  }
}

async function request<T>(path: string, method: 'GET' | 'POST' | 'PUT' | 'DELETE' = 'GET', body?: unknown): Promise<T> {
  const headers: Record<string, string> = { Accept: 'application/json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  const token = tokenStore.get();
  if (token) headers.Authorization = `Bearer ${token}`;

  let res: Response;
  try {
    res = await fetch(path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  } catch {
    throw new ApiError(0, 'Cannot reach the server. Are the backend services running?');
  }

  if (res.status === 204) return undefined as T;
  if (res.ok) return (await res.json()) as T;

  let message = res.statusText || 'Request failed';
  let details: string[] = [];
  try {
    const data = await res.json();
    message = data.message ?? message;
    details = data.details ?? [];
  } catch {
    /* response had no JSON body (e.g. Spring Security 401/403) */
  }
  if (res.status === 401 && !path.startsWith('/api/auth/')) {
    message = 'Your session has expired. Please sign in again.';
    window.dispatchEvent(new Event('zbank:unauthorized'));
  }
  if (res.status === 403 && message === res.statusText) message = 'You are not allowed to do that.';
  throw new ApiError(res.status, message, details);
}

export const api = {
  login: (username: string, password: string) =>
    request<TokenResponse>('/api/auth/token', 'POST', { username, password }),
  apply: (payload: ApplyPayload, customerId?: string) =>
    request<ApplicationResponse>(`/api/applications${customerId ? `?customerId=${encodeURIComponent(customerId)}` : ''}`, 'POST', payload),
  listApplications: () => request<ApplicationSummary[]>('/api/applications'),
  getEditableApplication: (id: string) => request<ApplicationEditData>(`/api/applications/${encodeURIComponent(id)}/edit`),
  updateApplication: (id: string, payload: ApplyPayload) => request<ApplicationResponse>(`/api/applications/${encodeURIComponent(id)}`, 'PUT', payload),
  deleteApplication: (id: string) => request<void>(`/api/applications/${encodeURIComponent(id)}`, 'DELETE'),
  rejectApplication: (id: string, message: string) => request<void>(`/api/applications/${encodeURIComponent(id)}/reject`, 'POST', { message }),
  getApplication: (id: string) => request<ApplicationResponse>(`/api/applications/${encodeURIComponent(id)}`),
  getCardByApplication: (id: string) => request<CardResponse>(`/api/cards/application/${encodeURIComponent(id)}`),
  changePin: (payload: ChangePinPayload) => request<ChangePinResponse>('/api/cards/change-pin', 'POST', payload),
};

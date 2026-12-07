import type {
  ApplicationEditData, ApplicationResponse, ApplicationSummary, ApplyPayload, AuthorizeTransactionPayload, CardBalance,
  CardPayment, CardResponse, CardTransaction, ChangePinPayload, ChangePinResponse, FraudReport,
  ServiceRequest, TokenResponse, TransactionControl,
} from './types';

const TOKEN_KEY = 'zbank.token';

export const tokenStore = {
  get: () => window.sessionStorage.getItem(TOKEN_KEY),
  set: (token: string) => window.sessionStorage.setItem(TOKEN_KEY, token),
  clear: () => window.sessionStorage.removeItem(TOKEN_KEY),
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
  chatAssistant: (messages: { role: 'user' | 'assistant'; content: string }[]) =>
    request<{ reply: string; action: 'NONE' | 'START_APPLICATION' | 'REPORT_FRAUD' | 'REQUEST_CALLBACK'; sources: { title: string; section: string }[] }>('/api/assistant/chat', 'POST', { messages }),
  requestSupportCallback: (phone: string, preferredTime: string, topic: string) =>
    request<{ id: number; status: string }>('/api/support/callbacks', 'POST', { phone, preferredTime, topic }),
  getSupportCallbacks: () => request<import('./types').SupportCallback[]>('/api/support/callbacks'),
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
  getCardControls: (id: string) => request<TransactionControl[]>(`/api/cards/${encodeURIComponent(id)}/controls`),
  updateCardControls: (id: string, controls: TransactionControl[]) =>
    request<TransactionControl[]>(`/api/cards/${encodeURIComponent(id)}/controls`, 'PUT', { controls }),
  getCardBalance: (id: string) => request<CardBalance>(`/api/cards/${encodeURIComponent(id)}/balance`),
  getCardTransactions: (id: string) => request<CardTransaction[]>(`/api/cards/${encodeURIComponent(id)}/transactions`),
  authorizeCardTransaction: (id: string, payload: AuthorizeTransactionPayload) =>
    request<CardTransaction>(`/api/cards/${encodeURIComponent(id)}/transactions`, 'POST', payload),
  payCardBalance: (id: string, amount: number) =>
    request<CardPayment>(`/api/cards/${encodeURIComponent(id)}/payments`, 'POST', { amount }),
  getCardPayments: (id: string) => request<CardPayment[]>(`/api/cards/${encodeURIComponent(id)}/payments`),
  reportCardFraud: (id: string, transactionId: number, reason: string) =>
    request<FraudReport>(`/api/cards/${encodeURIComponent(id)}/transactions/${transactionId}/fraud-report`, 'POST', { reason }),
  getFraudReports: () => request<FraudReport[]>('/api/cards/fraud-reports'),
  resolveFraudReport: (id: number, resolution: string) =>
    request<FraudReport>(`/api/cards/admin/fraud-reports/${id}/resolve`, 'POST', { resolution }),
  reportLostCard: (id: string, replacementRequested: boolean, message: string) =>
    request<ServiceRequest>(`/api/cards/${encodeURIComponent(id)}/lost-card`, 'POST', { replacementRequested, message }),
  requestCreditLimitIncrease: (id: string, requestedLimit: number, annualSalary: number, message: string) =>
    request<ServiceRequest>(`/api/cards/${encodeURIComponent(id)}/credit-limit-increase`, 'POST', { requestedLimit, annualSalary, message }),
  getCardServiceRequests: () => request<ServiceRequest[]>('/api/cards/service-requests'),
  decideCardServiceRequest: (id: number, decision: 'APPROVE' | 'REJECT', message: string) =>
    request<ServiceRequest>(`/api/cards/admin/service-requests/${id}/decision`, 'POST', { decision, message }),
  downloadStatement: async (id: string, format: 'pdf' | 'xlsx') => {
    const path = `/api/cards/${encodeURIComponent(id)}/statement.${format}`;
    const headers: Record<string, string> = { Accept: format === 'pdf' ? 'application/pdf' : 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet' };
    const token = tokenStore.get();
    if (token) headers.Authorization = `Bearer ${token}`;
    const res = await fetch(path, { headers });
    if (!res.ok) {
      let message = res.statusText || 'Statement download failed';
      try { const data = await res.json(); message = data.message ?? message; } catch { /* non-JSON response */ }
      throw new ApiError(res.status, message);
    }
    const blob = await res.blob();
    const url = URL.createObjectURL(blob);
    const anchor = document.createElement('a');
    anchor.href = url;
    anchor.download = `zbank-statement-${id}.${format}`;
    document.body.appendChild(anchor);
    anchor.click();
    anchor.remove();
    window.setTimeout(() => URL.revokeObjectURL(url), 1000);
  },
};

import { screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, describe, expect, it, vi } from 'vitest';
import App from './App';
import { renderApp, signIn, fakeToken } from './test/utils';

type Handler = (url: string, init?: RequestInit) => { status: number; body?: unknown };

function mockBackend(handler: Handler) {
  const fn = vi.fn(async (url: string, init?: RequestInit) => {
    const { status, body } = handler(url, init);
    return { ok: status < 300, status, statusText: 'x', json: async () => body } as Response;
  });
  vi.stubGlobal('fetch', fn);
  return fn;
}

afterEach(() => vi.unstubAllGlobals());

describe('routing and login', () => {
  it('redirects anonymous users to the login page', () => {
    renderApp(<App />, '/apply');
    expect(screen.getByRole('heading', { name: 'Sign in' })).toBeInTheDocument();
  });

  it('signs in and shows the customer home page', async () => {
    mockBackend(() => ({ status: 200, body: { accessToken: fakeToken('customer1', ['ROLE_CUSTOMER']), tokenType: 'Bearer', expiresInSeconds: 600 } }));
    renderApp(<App />, '/login');

    await userEvent.type(screen.getByLabelText('Username'), 'customer1');
    await userEvent.type(screen.getByLabelText('Password'), 'customer1-pass');
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByRole('heading', { name: 'Welcome, customer1' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Apply for a credit card' })).toBeInTheDocument();
  });

  it('shows the server message when credentials are wrong', async () => {
    mockBackend(() => ({ status: 401, body: { message: 'Invalid username or password' } }));
    renderApp(<App />, '/login');

    await userEvent.type(screen.getByLabelText('Username'), 'customer1');
    await userEvent.type(screen.getByLabelText('Password'), 'bad');
    await userEvent.click(screen.getByRole('button', { name: 'Sign in' }));

    expect(await screen.findByText('Invalid username or password')).toBeInTheDocument();
  });

  it('allows admins to create customer applications', () => {
    signIn('admin', 'ROLE_ADMIN');
    renderApp(<App />, '/apply');
    expect(screen.getByRole('heading', { name: 'Create a customer application' })).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Apply' })).toBeInTheDocument();
  });

  it('ignores an expired token', () => {
    signIn('customer1', 'ROLE_CUSTOMER', -10);
    renderApp(<App />, '/');
    expect(screen.getByRole('heading', { name: 'Sign in' })).toBeInTheDocument();
  });
});

describe('apply flow', () => {
  it('shows validation errors and does not call the API', async () => {
    signIn('customer1', 'ROLE_CUSTOMER');
    const fetchMock = mockBackend(() => ({ status: 500 }));
    renderApp(<App />, '/apply');

    await userEvent.click(screen.getByRole('button', { name: 'Submit application' }));

    expect((await screen.findAllByRole('alert')).length).toBeGreaterThanOrEqual(8);
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('submits a valid form and lands on the status page', async () => {
    signIn('customer1', 'ROLE_CUSTOMER');
    const fetchMock = mockBackend((url, init) => {
      if (url === '/api/applications' && init?.method === 'POST') {
        return { status: 202, body: { applicationId: 'APP-1', status: 'SUBMITTED', creditScore: null } };
      }
      if (url === '/api/applications/APP-1') {
        return { status: 200, body: { applicationId: 'APP-1', status: 'SUBMITTED', creditScore: null } };
      }
      return { status: 404, body: { message: 'nope' } };
    });
    renderApp(<App />, '/apply');

    const type = (label: string, text: string) => userEvent.type(screen.getByLabelText(label), text);
    await type('First name', 'John');
    await type('Last name', 'Doe');
    await type('Date of birth', '1990-05-10');
    await type('Email', 'john@example.com');
    await type('Phone', '+911234567890');
    await type('Employer name', 'Acme');
    await type('Annual salary ($)', '250000');
    await type('Document number', 'P1234567');
    await userEvent.click(screen.getByRole('button', { name: 'Submit application' }));

    expect(await screen.findByRole('heading', { name: 'Application status' })).toBeInTheDocument();
    const post = fetchMock.mock.calls.find(([, init]) => init?.method === 'POST')!;
    expect(JSON.parse(post[1]!.body as string)).toMatchObject({ firstName: 'John', annualSalary: 250000, documentNumber: 'P1234567' });
    expect(screen.getByTestId('status-text')).toHaveTextContent('Processing');
  });

  it('displays field errors returned by the server', async () => {
    signIn('customer1', 'ROLE_CUSTOMER');
    mockBackend(() => ({ status: 409, body: { message: 'An active application already exists for this identity document' } }));
    renderApp(<App />, '/apply');

    const type = (label: string, text: string) => userEvent.type(screen.getByLabelText(label), text);
    await type('First name', 'John'); await type('Last name', 'Doe'); await type('Date of birth', '1990-05-10');
    await type('Email', 'john@example.com'); await type('Phone', '+911234567890'); await type('Employer name', 'Acme');
    await type('Annual salary ($)', '1000'); await type('Document number', 'P1234567');
    await userEvent.click(screen.getByRole('button', { name: 'Submit application' }));

    expect(await screen.findByText(/active application already exists/)).toBeInTheDocument();
  });
});

describe('status page', () => {
  it('shows the approved card details and a PIN link', async () => {
    signIn('customer1', 'ROLE_CUSTOMER');
    mockBackend((url) => {
      if (url.startsWith('/api/cards/')) {
        return { status: 200, body: { applicationId: 'APP-1', cardNumberMasked: '**** **** **** 3893', cardType: 'PLATINUM', creditLimit: 40000, status: 'ACTIVE', pinChanged: false } };
      }
      return { status: 200, body: { applicationId: 'APP-1', status: 'APPROVED', creditScore: 500, cardType: 'PLATINUM', creditLimit: 40000, cardNumberMasked: '**** **** **** 3893', remarks: 'Card approved' } };
    });
    renderApp(<App />, '/applications/APP-1');

    expect(await screen.findByTestId('status-text')).toHaveTextContent('Approved');
    expect(screen.getByText('PLATINUM')).toBeInTheDocument();
    expect(screen.getByText('$40,000')).toBeInTheDocument();
    expect(screen.getByText('**** **** **** 3893')).toBeInTheDocument();
    expect(await screen.findByText(/Default PIN/)).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Change my PIN' })).toBeInTheDocument();
  });

  it('explains when more documents are required', async () => {
    signIn('customer1', 'ROLE_CUSTOMER');
    mockBackend(() => ({ status: 200, body: { applicationId: 'APP-2', status: 'ADDITIONAL_DOCUMENTS_REQUIRED', creditScore: 50, remarks: 'Credit score too low' } }));
    renderApp(<App />, '/applications/APP-2');

    expect(await screen.findByTestId('status-text')).toHaveTextContent('Additional documents required');
    expect(screen.queryByRole('link', { name: 'Change my PIN' })).not.toBeInTheDocument();
  });

  it('shows a not-found message for someone else\'s application', async () => {
    signIn('customer2', 'ROLE_CUSTOMER');
    mockBackend(() => ({ status: 404, body: { message: 'Application not found: APP-1' } }));
    renderApp(<App />, '/applications/APP-1');
    expect(await screen.findByText('Application not found: APP-1')).toBeInTheDocument();
  });
});

describe('change PIN flow', () => {
  async function fill(values: Record<string, string>) {
    for (const [label, text] of Object.entries(values)) await userEvent.type(screen.getByLabelText(label), text);
  }

  it('blocks weak or mismatching PINs client-side', async () => {
    signIn('customer1', 'ROLE_CUSTOMER');
    const fetchMock = mockBackend(() => ({ status: 200, body: {} }));
    renderApp(<App />, '/change-pin');

    await fill({ 'Card number': '5300001234567893', 'First-time PIN': '4821', 'Document ID': 'P1234567', 'New PIN': '1234', 'Confirm new PIN': '1235' });
    await userEvent.click(screen.getByRole('button', { name: 'Update PIN' }));

    expect(await screen.findByText(/Too easy to guess/)).toBeInTheDocument();
    expect(screen.getByText('PINs do not match')).toBeInTheDocument();
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it('changes the PIN and shows the audit event', async () => {
    signIn('customer1', 'ROLE_CUSTOMER');
    const fetchMock = mockBackend(() => ({ status: 200, body: { cardNumberMasked: '**** **** **** 7893', auditEvent: 'PIN GENERATED', message: 'PIN updated successfully' } }));
    renderApp(<App />, '/change-pin');

    await fill({ 'Card number': '5300 0012 3456 7893', 'First-time PIN': '4821', 'Document ID': 'P1234567', 'New PIN': '7391', 'Confirm new PIN': '7391' });
    await userEvent.click(screen.getByRole('button', { name: 'Update PIN' }));

    expect(await screen.findByText('PIN updated successfully')).toBeInTheDocument();
    expect(screen.getByText('PIN GENERATED')).toBeInTheDocument();
    const body = JSON.parse(fetchMock.mock.calls[0][1]!.body as string);
    expect(body.cardNumber).toBe('5300001234567893');
  });

  it('shows the server error when the details are wrong', async () => {
    signIn('customer1', 'ROLE_CUSTOMER');
    mockBackend(() => ({ status: 403, body: { message: 'Invalid card details' } }));
    renderApp(<App />, '/change-pin');

    await fill({ 'Card number': '5300001234567893', 'First-time PIN': '4821', 'Document ID': 'P1234567', 'New PIN': '7391', 'Confirm new PIN': '7391' });
    await userEvent.click(screen.getByRole('button', { name: 'Update PIN' }));

    await waitFor(() => expect(screen.getByText('Invalid card details')).toBeInTheDocument());
  });
});

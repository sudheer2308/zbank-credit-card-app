import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { api, ApiError, tokenStore } from './client';

function mockFetch(status: number, body?: unknown) {
  const fn = vi.fn().mockResolvedValue({
    ok: status >= 200 && status < 300,
    status,
    statusText: 'Status text',
    json: async () => { if (body === undefined) throw new Error('no body'); return body; },
  });
  vi.stubGlobal('fetch', fn);
  return fn;
}

async function failure(promise: Promise<unknown>): Promise<ApiError> {
  try {
    await promise;
  } catch (e) {
    return e as ApiError;
  }
  throw new Error('expected the call to fail');
}

describe('api client', () => {
  beforeEach(() => tokenStore.clear());
  afterEach(() => vi.unstubAllGlobals());

  it('sends the bearer token and JSON body', async () => {
    tokenStore.set('abc.def.ghi');
    const fetchMock = mockFetch(200, { applicationId: 'A1' });

    await api.apply({} as never);

    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe('/api/applications');
    expect(init.method).toBe('POST');
    expect(init.headers.Authorization).toBe('Bearer abc.def.ghi');
    expect(init.headers['Content-Type']).toBe('application/json');
  });

  it('does not send an Authorization header when signed out', async () => {
    const fetchMock = mockFetch(200, { accessToken: 't', tokenType: 'Bearer', expiresInSeconds: 1 });
    await api.login('customer1', 'pw');
    expect(fetchMock.mock.calls[0][1].headers.Authorization).toBeUndefined();
  });

  it('turns validation errors into ApiError with details', async () => {
    mockFetch(400, { message: 'Validation failed', details: ['phone: must be 10-15 digits'] });
    await expect(api.apply({} as never)).rejects.toMatchObject({ status: 400, message: 'Validation failed', details: ['phone: must be 10-15 digits'] });
  });

  it('handles error responses without a JSON body', async () => {
    mockFetch(403);
    const err = await failure(api.getApplication('A1'));
    expect(err.status).toBe(403);
    expect(err.message).toMatch(/not allowed/);
  });

  it('announces expired sessions on 401 for protected calls only', async () => {
    const listener = vi.fn();
    window.addEventListener('zbank:unauthorized', listener);
    mockFetch(401);
    await failure(api.getApplication('A1'));
    expect(listener).toHaveBeenCalledTimes(1);

    mockFetch(401, { message: 'Invalid username or password' });
    const err = await failure(api.login('x', 'y'));
    expect(listener).toHaveBeenCalledTimes(1);
    expect(err.message).toBe('Invalid username or password');
    window.removeEventListener('zbank:unauthorized', listener);
  });

  it('reports an unreachable backend', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')));
    await expect(api.getApplication('A1')).rejects.toMatchObject({ status: 0, message: expect.stringMatching(/Cannot reach/) });
  });

  it('url-encodes ids', async () => {
    const fetchMock = mockFetch(200, {});
    await api.getCardByApplication('a/b');
    expect(fetchMock.mock.calls[0][0]).toBe('/api/cards/application/a%2Fb');
  });
});

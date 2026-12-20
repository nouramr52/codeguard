import { afterEach, describe, expect, it, vi } from 'vitest';
import { analyzeCode, fetchHealth } from '../services/analysisApi';

function respond(status, body) {
  return Promise.resolve({
    ok: status >= 200 && status < 300,
    status,
    json: () => (body === undefined ? Promise.reject(new Error('no body')) : Promise.resolve(body)),
  });
}

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('TC-FE-04 API client', () => {
  it('sends the file name, code and settings as JSON and returns the result', async () => {
    const fetchMock = vi.fn(() => respond(200, { status: 'completed' }));
    vi.stubGlobal('fetch', fetchMock);
    const result = await analyzeCode('Main.java', 'class Main {}', { maxNestingDepth: 3 });
    expect(result).toEqual({ status: 'completed' });
    const [url, options] = fetchMock.mock.calls[0];
    expect(url).toBe('/api/analyze');
    expect(options.method).toBe('POST');
    expect(JSON.parse(options.body)).toEqual({ filename: 'Main.java', sourceCode: 'class Main {}', settings: { maxNestingDepth: 3 } });
  });

  it('shows the message of the server when the request is rejected', async () => {
    vi.stubGlobal('fetch', vi.fn(() => respond(400, { error: 'VALIDATION_ERROR', message: 'sourceCode must not be empty.' })));
    await expect(analyzeCode('Main.java', '', {})).rejects.toThrow('sourceCode must not be empty.');
  });

  it('explains a failure without a JSON body, naming the status', async () => {
    vi.stubGlobal('fetch', vi.fn(() => respond(502)));
    await expect(fetchHealth()).rejects.toThrow('status 502');
  });

  it('explains that the backend cannot be reached when the network request fails', async () => {
    vi.stubGlobal('fetch', vi.fn(() => Promise.reject(new TypeError('Failed to fetch'))));
    await expect(analyzeCode('Main.java', 'x', {})).rejects.toThrow('Cannot reach the CodeGuard backend');
  });
});

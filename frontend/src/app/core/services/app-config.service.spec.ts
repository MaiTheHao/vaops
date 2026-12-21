import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { AppConfigService } from './app-config.service';

function jsonResponse(body: unknown, ok = true, status = 200): Response {
  return {
    ok,
    status,
    json: vi.fn().mockResolvedValue(body),
  } as unknown as Response;
}

function invalidJsonResponse(ok = true, status = 200): Response {
  return {
    ok,
    status,
    json: vi.fn().mockRejectedValue(new SyntaxError('Unexpected token')),
  } as unknown as Response;
}

function stubFetch(
  defaultResult: Response | Promise<Response>,
  overrideResult: Response | Promise<Response> = jsonResponse({}, false, 404),
): ReturnType<typeof vi.fn> {
  const fetchMock = vi.fn((url: string) =>
    Promise.resolve(url.includes('default') ? defaultResult : overrideResult),
  );
  vi.stubGlobal('fetch', fetchMock);
  return fetchMock;
}

describe('AppConfigService', () => {
  afterEach(() => {
    vi.unstubAllGlobals();
    vi.restoreAllMocks();
  });

  it('loads default and override configs in parallel and merges them', async () => {
    const fetchMock = stubFetch(
      jsonResponse({
        apiUrl: '/api',
        appTitle: 'Default',
        featureFlags: { users: true, roles: false },
      }),
      jsonResponse({
        apiUrl: '/override-api',
        featureFlags: { roles: true },
      }),
    );

    const service = TestBed.inject(AppConfigService);
    await service.loadConfig();

    expect(fetchMock).toHaveBeenCalledTimes(2);
    expect(service.apiUrl()).toBe('/override-api');
    expect(service.config().appTitle).toBe('Default');
    expect(service.config().featureFlags).toEqual({ users: true, roles: true });
  });

  it('uses the default config when override returns 404', async () => {
    stubFetch(jsonResponse({ apiUrl: '/api' }), jsonResponse({}, false, 404));

    const service = TestBed.inject(AppConfigService);
    await service.loadConfig();

    expect(service.apiUrl()).toBe('/api');
  });

  it('allows the override to provide the required apiUrl', async () => {
    stubFetch(jsonResponse({ appTitle: 'Default' }), jsonResponse({ apiUrl: '/api' }));

    const service = TestBed.inject(AppConfigService);
    await service.loadConfig();

    expect(service.apiUrl()).toBe('/api');
    expect(service.config().appTitle).toBe('Default');
  });

  it('fails when config.default.json cannot be loaded', async () => {
    stubFetch(jsonResponse({}, false, 500), jsonResponse({}, false, 404));

    const service = TestBed.inject(AppConfigService);
    await expect(service.loadConfig()).rejects.toThrow('Failed to load config.default.json');
  });

  it('fails when config.default.json is not valid JSON', async () => {
    stubFetch(invalidJsonResponse(), jsonResponse({}, false, 404));

    const service = TestBed.inject(AppConfigService);
    await expect(service.loadConfig()).rejects.toThrow('Failed to parse config.default.json');
  });

  it('fails when apiUrl is missing from both config files', async () => {
    stubFetch(jsonResponse({ appTitle: 'Default' }), jsonResponse({}, false, 404));

    const service = TestBed.inject(AppConfigService);
    await expect(service.loadConfig()).rejects.toThrow('Missing required configuration');
  });

  it.each([
    ['null', null],
    ['array', []],
    ['non-string apiUrl', { apiUrl: 123 }],
    ['empty apiUrl', { apiUrl: '   ' }],
    ['non-string appTitle', { apiUrl: '/api', appTitle: 42 }],
    ['array featureFlags', { apiUrl: '/api', featureFlags: [] }],
    ['non-boolean feature flag', { apiUrl: '/api', featureFlags: { users: 'yes' } }],
  ])('fails when config.default.json has invalid shape: %s', async (_label, body) => {
    stubFetch(jsonResponse(body), jsonResponse({}, false, 404));

    const service = TestBed.inject(AppConfigService);
    await expect(service.loadConfig()).rejects.toThrow(
      'Invalid config.default.json',
    );
  });

  it('fails when config.override.json cannot be loaded', async () => {
    stubFetch(jsonResponse({ apiUrl: '/api' }), jsonResponse({}, false, 500));

    const service = TestBed.inject(AppConfigService);
    await expect(service.loadConfig()).rejects.toThrow('Failed to load config.override.json');
  });

  it('fails when fetching config.override.json rejects', async () => {
    stubFetch(jsonResponse({ apiUrl: '/api' }), Promise.reject(new Error('network down')));

    const service = TestBed.inject(AppConfigService);
    await expect(service.loadConfig()).rejects.toThrow('Failed to load config.override.json');
  });

  it('fails when config.override.json is not valid JSON', async () => {
    stubFetch(jsonResponse({ apiUrl: '/api' }), invalidJsonResponse());

    const service = TestBed.inject(AppConfigService);
    await expect(service.loadConfig()).rejects.toThrow('Failed to parse config.override.json');
  });

  it.each([
    ['null', null],
    ['array', []],
    ['non-string apiUrl', { apiUrl: 123 }],
    ['empty apiUrl', { apiUrl: '' }],
    ['non-string appTitle', { appTitle: 42 }],
    ['null featureFlags', { featureFlags: null }],
    ['non-boolean feature flag', { featureFlags: { users: 1 } }],
  ])('fails when config.override.json has invalid shape: %s', async (_label, body) => {
    stubFetch(jsonResponse({ apiUrl: '/api' }), jsonResponse(body));

    const service = TestBed.inject(AppConfigService);
    await expect(service.loadConfig()).rejects.toThrow(
      'Invalid config.override.json',
    );
  });
});

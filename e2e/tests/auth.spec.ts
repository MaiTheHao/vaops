import { expect, test, type APIRequestContext, type Page } from '@playwright/test';

const PASSWORD = 'P@ssw0rd123';
const DISPLAY_NAME = 'E2E User';

function uniqueAccount(prefix = 'e2e'): string {
  return `${prefix}_${crypto.randomUUID()}`;
}

async function registerViaApi(
  request: APIRequestContext,
  accountName: string,
  password = PASSWORD,
): Promise<void> {
  const response = await request.post('/api/v1/iam/auth/register', {
    data: { accountName, password, displayName: DISPLAY_NAME },
  });
  expect(response.status(), `register API failed: ${await response.text()}`).toBe(201);
}

async function deleteAccountViaApi(
  request: APIRequestContext,
  accountName: string,
  password = PASSWORD,
): Promise<void> {
  const login = await request.post('/api/v1/iam/auth/login', {
    data: { accountName, password },
  });
  if (!login.ok()) return;
  await request.delete('/api/v1/iam/profile');
}

async function switchToRegisterMode(page: Page): Promise<void> {
  await page.getByTestId('toggle-mode-btn').click();
  await expect(page.locator('#displayName')).toBeVisible();
  await expect(page.locator('#confirmPassword')).toBeVisible();
}

async function fillRegisterForm(
  page: Page,
  accountName: string,
  options: { password?: string; confirmPassword?: string } = {},
): Promise<void> {
  const password = options.password ?? PASSWORD;
  await page.locator('#accountName').fill(accountName);
  await page.locator('#displayName').fill(DISPLAY_NAME);
  await page.locator('#password').fill(password);
  await page.locator('#confirmPassword').fill(options.confirmPassword ?? password);
}

async function fillLoginForm(page: Page, accountName: string, password = PASSWORD): Promise<void> {
  await page.locator('#accountName').fill(accountName);
  await page.locator('#password').fill(password);
}

async function login(page: Page, accountName: string, password = PASSWORD): Promise<void> {
  await fillLoginForm(page, accountName, password);
  await page.locator('form button[type="submit"]').click();
}

function submitButton(page: Page) {
  return page.locator('form button[type="submit"]');
}

function errorDialog(page: Page) {
  return page.locator('app-generic-dialog');
}

async function closeErrorDialog(page: Page): Promise<void> {
  await errorDialog(page).getByTestId('dialog-close-btn').click();
  await expect(errorDialog(page)).toHaveCount(0);
}

function trackApiRequests(page: Page, pathFragment: string): string[] {
  const urls: string[] = [];
  page.on('request', (request) => {
    if (request.url().includes(pathFragment)) {
      urls.push(request.url());
    }
  });
  return urls;
}

test.describe('Authentication flow', () => {
  test('default redirect and login form render', async ({ page }) => {
    await page.goto('/');

    await expect(page).toHaveURL(/\/auth$/);
    await expect(page.locator('#accountName')).toBeVisible();
    await expect(page.locator('#password')).toBeVisible();
    await expect(submitButton(page)).toBeVisible();
  });

  test('language switching on auth page persists across reload', async ({ page }) => {
    await page.goto('/auth');
    await expect(submitButton(page)).toHaveText('Đăng nhập hệ thống');

    await page.getByTestId('lang-en').click();
    await expect(submitButton(page)).toHaveText('Log in');

    await page.reload();
    await expect(page).toHaveURL(/\/auth$/);
    await expect(submitButton(page)).toHaveText('Log in');

    await page.getByTestId('lang-vi').click();
    await expect(submitButton(page)).toHaveText('Đăng nhập hệ thống');
  });

  test('registers a new account successfully', async ({ page, request }) => {
    const account = uniqueAccount();

    try {
      await page.goto('/auth');
      await switchToRegisterMode(page);
      await fillRegisterForm(page, account);
      await submitButton(page).click();

      await expect(page.locator('#displayName')).toHaveCount(0);
      await expect(submitButton(page)).toBeVisible();
      await expect(page.locator('#password')).toHaveValue('');
    } finally {
      await deleteAccountViaApi(request, account);
    }
  });

  test('rejects registration for a duplicate account', async ({ page, request }) => {
    const account = uniqueAccount('dup');

    try {
      await registerViaApi(request, account);

      await page.goto('/auth');
      await switchToRegisterMode(page);
      await fillRegisterForm(page, account);
      await submitButton(page).click();

      await expect(errorDialog(page)).toBeVisible();
      await expect(page.locator('#displayName')).toBeVisible();
      await expect(page).toHaveURL(/\/auth$/);
    } finally {
      await deleteAccountViaApi(request, account);
    }
  });

  test.describe('registration form validation', () => {
    test('empty required fields show validation error', async ({ page }) => {
      const registerRequests = trackApiRequests(page, '/api/v1/iam/auth/register');
      await page.goto('/auth');
      await switchToRegisterMode(page);

      await expect(page.locator('#accountName')).toHaveAttribute('required', '');
      await expect(page.locator('#displayName')).toHaveAttribute('required', '');
      await expect(page.locator('#password')).toHaveAttribute('required', '');
      await expect(page.locator('#confirmPassword')).toHaveAttribute('required', '');

      await submitButton(page).click();

      await expect(errorDialog(page)).toBeVisible();
      await expect(page).toHaveURL(/\/auth$/);
      await expect(page.locator('#displayName')).toBeVisible();
      expect(registerRequests).toHaveLength(0);

      await closeErrorDialog(page);
      await expect(page.locator('#displayName')).toBeVisible();
    });

    test('mismatched passwords show validation error', async ({ page }) => {
      const registerRequests = trackApiRequests(page, '/api/v1/iam/auth/register');
      await page.goto('/auth');
      await switchToRegisterMode(page);
      await fillRegisterForm(page, uniqueAccount('mismatch'), {
        password: PASSWORD,
        confirmPassword: `${PASSWORD}-different`,
      });

      await submitButton(page).click();

      await expect(errorDialog(page)).toBeVisible();
      await expect(page.locator('#displayName')).toBeVisible();
      await expect(page).toHaveURL(/\/auth$/);
      expect(registerRequests).toHaveLength(0);
    });

    test('weak password shows validation error', async ({ page }) => {
      const registerRequests = trackApiRequests(page, '/api/v1/iam/auth/register');
      await page.goto('/auth');
      await switchToRegisterMode(page);
      await fillRegisterForm(page, uniqueAccount('weak'), {
        password: '123',
        confirmPassword: '123',
      });

      await submitButton(page).click();

      await expect(errorDialog(page)).toBeVisible();
      await expect(page.locator('#displayName')).toBeVisible();
      await expect(page).toHaveURL(/\/auth$/);
      expect(registerRequests).toHaveLength(0);
    });
  });

  test('login persists session across reload and logout clears it', async ({ page, request }) => {
    const account = uniqueAccount('session');

    try {
      await registerViaApi(request, account);

      await page.goto('/auth');
      await login(page, account);

      await expect(page).toHaveURL(/\/home$/);
      await expect(page.getByTestId('user-menu-btn')).toContainText(DISPLAY_NAME);

      await page.getByTestId('user-menu-btn').click();
      await expect(page.getByRole('menu').getByText(`@${account}`)).toBeVisible();
      await expect(page.getByTestId('logout-btn')).toBeVisible();

      await page.reload();
      await expect(page).toHaveURL(/\/home$/);
      await expect(page.getByTestId('user-menu-btn')).toContainText(DISPLAY_NAME);

      await page.getByTestId('user-menu-btn').click();
      await expect(page.getByRole('menu').getByText(`@${account}`)).toBeVisible();

      await page.getByTestId('logout-btn').click();
      await expect(page).toHaveURL(/\/auth$/);
      await expect(submitButton(page)).toBeVisible();
      await expect(page.getByText(`@${account}`)).toHaveCount(0);

      await page.goto('/home');
      await expect(page).toHaveURL(/\/auth$/);
      await expect(submitButton(page)).toBeVisible();
    } finally {
      await deleteAccountViaApi(request, account);
    }
  });

  test('guest guard sends a signed-in user away from /auth to /home', async ({ page, request }) => {
    const account = uniqueAccount('guest');

    try {
      await registerViaApi(request, account);
      await page.goto('/auth');
      await login(page, account);
      await expect(page).toHaveURL(/\/home$/);

      await page.goto('/auth');
      await expect(page).toHaveURL(/\/home$/);

      await page.getByTestId('user-menu-btn').click();
      await page.getByTestId('logout-btn').click();
      await expect(page).toHaveURL(/\/auth$/);
    } finally {
      await deleteAccountViaApi(request, account);
    }
  });

  test('shows error dialog on invalid credentials', async ({ page }) => {
    await page.goto('/auth');
    await login(page, uniqueAccount('unknown'), 'wrong-password');

    await expect(errorDialog(page)).toBeVisible();
    await closeErrorDialog(page);
    await expect(page).toHaveURL(/\/auth$/);
  });

  test('empty login form submission shows validation error', async ({ page }) => {
    const loginRequests = trackApiRequests(page, '/api/v1/iam/auth/login');
    await page.goto('/auth');

    await expect(page.locator('#accountName')).toHaveAttribute('required', '');
    await expect(page.locator('#password')).toHaveAttribute('required', '');

    await submitButton(page).click();

    await expect(errorDialog(page)).toBeVisible();
    await expect(page).toHaveURL(/\/auth$/);
    expect(loginRequests).toHaveLength(0);

    await closeErrorDialog(page);
    await expect(submitButton(page)).toBeVisible();
  });

  test('protected routes redirect unauthenticated users to auth', async ({ page }) => {
    for (const route of ['/profile', '/home']) {
      await page.goto(route);
      await expect(page).toHaveURL(/\/auth$/);
      await expect(submitButton(page)).toBeVisible();
    }
  });

  test('handles server error gracefully during login', async ({ page }) => {
    await page.route('**/api/v1/iam/auth/login', async (route) => {
      await route.fulfill({
        status: 500,
        contentType: 'application/json',
        body: JSON.stringify({
          timestamp: new Date().toISOString(),
          status: 500,
          code: 'INTERNAL_ERROR',
          message: 'Internal server error',
          path: '/api/v1/iam/auth/login',
          requestId: 'mock-request-id',
        }),
      });
    });

    await page.goto('/auth');
    const account = uniqueAccount('mock');
    await fillLoginForm(page, account);
    await submitButton(page).click();

    await expect(errorDialog(page)).toBeVisible();
    await closeErrorDialog(page);

    await expect(page.locator('#accountName')).toBeEnabled();
    await expect(page.locator('#password')).toBeEnabled();
    await expect(submitButton(page)).toBeEnabled();
    await expect(page).toHaveURL(/\/auth$/);
  });
});

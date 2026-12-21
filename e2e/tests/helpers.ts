import { expect, type APIRequestContext, type Page } from '@playwright/test';

export const PASSWORD = 'P@ssw0rd123';
export const NEW_PASSWORD = 'NewPass@1234';
export const ADMIN_ACCOUNT = 'admin';
export const ADMIN_PASSWORD = 'Admin@123';

export function uniqueAccount(prefix = 'e2e'): string {
  return `${prefix}_${crypto.randomUUID()}`;
}

export function uniqueRoleCode(prefix = 'E2E_ROLE'): string {
  return `${prefix}_${crypto.randomUUID().replace(/-/g, '').toUpperCase()}`;
}

export function uniquePermissionResource(prefix = 'E2E_RES'): string {
  return `${prefix}${crypto.randomUUID().replace(/-/g, '').toUpperCase()}`;
}

export async function registerViaApi(
  request: APIRequestContext,
  accountName: string,
  options: { password?: string; displayName?: string; avatarUrl?: string } = {},
): Promise<void> {
  const response = await request.post('/api/v1/iam/auth/register', {
    data: {
      accountName,
      password: options.password ?? PASSWORD,
      displayName: options.displayName ?? 'E2E User',
      ...(options.avatarUrl !== undefined ? { avatarUrl: options.avatarUrl } : {}),
    },
  });
  expect(
    response.status(),
    `register ${accountName} failed: ${await response.text()}`,
  ).toBe(201);
}

export async function deleteOwnAccountViaApi(
  request: APIRequestContext,
  accountName: string,
  passwords: readonly string[] = [PASSWORD, NEW_PASSWORD],
): Promise<void> {
  for (const password of passwords) {
    const login = await request.post('/api/v1/iam/auth/login', {
      data: { accountName, password },
    });
    if (!login.ok()) continue;
    const deletion = await request.delete('/api/v1/iam/profile');
    if (deletion.ok() || deletion.status() === 404) return;
  }
}

export async function submitLoginForm(
  page: Page,
  accountName: string,
  password: string,
): Promise<void> {
  await page.locator('#accountName').fill(accountName);
  await page.locator('#password').fill(password);
  await page.locator('form button[type="submit"]').click();
}

export async function loginViaUi(
  page: Page,
  accountName: string,
  password = PASSWORD,
): Promise<void> {
  await page.goto('/auth');
  await expect(page.locator('#accountName')).toBeVisible();
  await submitLoginForm(page, accountName, password);
  await expect(page).toHaveURL(/\/home$/);
}

export async function logoutViaUi(page: Page): Promise<void> {
  await page.getByTestId('user-menu-btn').click();
  await expect(page.getByTestId('logout-btn')).toBeVisible();
  await page.getByTestId('logout-btn').click();
  await expect(page).toHaveURL(/\/auth$/);
}

export function modalDialog(page: Page, testId: string) {
  return page.locator(`app-modal[data-testid="${testId}"] [role="dialog"]`);
}

export function confirmationDialog(page: Page) {
  return page.locator('app-generic-dialog');
}

export async function expectMessage(page: Page, message: string): Promise<void> {
  await expect(page.getByText(message).first()).toBeVisible();
}

export async function expectNoHorizontalOverflow(page: Page, label: string): Promise<void> {
  await expect
    .poll(
      async () =>
        page.evaluate(
          () =>
            Math.max(document.documentElement.scrollWidth, document.body.scrollWidth) -
            document.documentElement.clientWidth,
        ),
      { message: `${label} should not overflow horizontally` },
    )
    .toBeLessThanOrEqual(0);
}

async function adminApiLogin(request: APIRequestContext): Promise<void> {
  const login = await request.post('/api/v1/iam/auth/login', {
    data: { accountName: ADMIN_ACCOUNT, password: ADMIN_PASSWORD },
  });
  if (!login.ok()) {
    throw new Error(`admin API login failed: ${login.status()} ${await login.text()}`);
  }
}

async function tryAdminApiLogin(request: APIRequestContext): Promise<boolean> {
  try {
    const login = await request.post('/api/v1/iam/auth/login', {
      data: { accountName: ADMIN_ACCOUNT, password: ADMIN_PASSWORD },
    });
    return login.ok();
  } catch {
    return false;
  }
}

export async function createUserViaAdminApi(
  request: APIRequestContext,
  accountName: string,
  displayName: string,
  options: { password?: string; avatarUrl?: string } = {},
): Promise<{ id: string; accountName: string; displayName: string }> {
  await adminApiLogin(request);
  const response = await request.post('/api/v1/iam/users', {
    data: {
      accountName,
      password: options.password ?? PASSWORD,
      displayName,
      ...(options.avatarUrl !== undefined ? { avatarUrl: options.avatarUrl } : {}),
      active: true,
    },
  });
  expect(
    response.status(),
    `create user ${accountName} failed: ${await response.text()}`,
  ).toBe(201);
  return (await response.json()) as { id: string; accountName: string; displayName: string };
}

export async function deleteUserByAccountNameViaAdminApi(
  request: APIRequestContext,
  accountName: string,
): Promise<void> {
  if (!(await tryAdminApiLogin(request))) return;
  const usersRes = await request.get(
    `/api/v1/iam/users?keyword=${encodeURIComponent(accountName)}&page=0&size=50`,
  );
  if (!usersRes.ok()) return;
  const body = (await usersRes.json()) as {
    content?: Array<{ id: string; accountName: string }>;
  };
  for (const user of body.content ?? []) {
    if (user.accountName === accountName) {
      await request.delete(`/api/v1/iam/users/${user.id}`);
    }
  }
}

export async function createRoleViaAdminApi(
  request: APIRequestContext,
  code: string,
  description: string,
): Promise<{ id: string; code: string }> {
  await adminApiLogin(request);
  const response = await request.post('/api/v1/iam/roles', {
    data: { code, description },
  });
  expect(response.status(), `create role ${code} failed: ${await response.text()}`).toBe(201);
  return (await response.json()) as { id: string; code: string };
}

export async function deleteRoleByCodeViaAdminApi(
  request: APIRequestContext,
  code: string,
): Promise<void> {
  if (!(await tryAdminApiLogin(request))) return;
  const rolesRes = await request.get(
    `/api/v1/iam/roles?keyword=${encodeURIComponent(code)}&page=0&size=50`,
  );
  if (!rolesRes.ok()) return;
  const body = (await rolesRes.json()) as {
    content?: Array<{ id: string; code: string }>;
  };
  for (const role of body.content ?? []) {
    if (role.code === code) {
      await request.delete(`/api/v1/iam/roles/${role.id}`);
    }
  }
}

export async function createPermissionViaAdminApi(
  request: APIRequestContext,
  resource: string,
  action: string,
  description: string,
): Promise<{ id: string; code: string; resource: string; action: string }> {
  await adminApiLogin(request);
  const response = await request.post('/api/v1/iam/permissions', {
    data: { resource, action, description },
  });
  expect(
    response.status(),
    `create permission ${resource}:${action} failed: ${await response.text()}`,
  ).toBe(201);
  return (await response.json()) as {
    id: string;
    code: string;
    resource: string;
    action: string;
  };
}

export async function deletePermissionByResourceViaAdminApi(
  request: APIRequestContext,
  resource: string,
): Promise<void> {
  if (!(await tryAdminApiLogin(request))) return;
  const permsRes = await request.get(
    `/api/v1/iam/permissions?resource=${encodeURIComponent(resource)}&page=0&size=50`,
  );
  if (!permsRes.ok()) return;
  const body = (await permsRes.json()) as {
    content?: Array<{ id: string; resource: string }>;
  };
  for (const permission of body.content ?? []) {
    if (permission.resource === resource) {
      await request.delete(`/api/v1/iam/permissions/${permission.id}`);
    }
  }
}

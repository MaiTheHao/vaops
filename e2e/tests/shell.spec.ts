import { expect, test } from '@playwright/test';
import {
  ADMIN_ACCOUNT,
  ADMIN_PASSWORD,
  PASSWORD,
  deleteOwnAccountViaApi,
  expectMessage,
  loginViaUi,
  registerViaApi,
  submitLoginForm,
  uniqueAccount,
} from './helpers';

test.describe('Authenticated app shell and home page', () => {
  test('Signed-in USER lands on "/home" with USER-only navigation', async ({
    page,
    request,
  }) => {
    const account = uniqueAccount('shell');
    const displayName = `E2E Shell ${account.slice(-8)}`;

    try {
      await registerViaApi(request, account, { displayName });
      await page.goto('/auth');
      await submitLoginForm(page, account, PASSWORD);

      await expect(page).toHaveURL(/\/home$/);
      await expect(page.locator('header').first()).toBeVisible();
      const sidebar = page.locator('aside').first();
      await expect(sidebar).toBeVisible();
      await expect(page.getByTestId('user-menu-btn')).toBeVisible();

      // Dashboard renders live summary data for the signed-in USER.
      await expect(page.getByTestId('home-page')).toBeVisible();
      await expect(page.getByTestId('kpi-users-total')).not.toHaveText('');
      await expect(page.getByTestId('kpi-users-total')).not.toHaveText('0');
      await expect(page.getByTestId('role-distribution')).toBeVisible();
      await expect(page.getByTestId('role-bar').first()).toBeVisible();
      await expect(page.getByTestId('recent-users')).toBeVisible();
      await expect(page.getByTestId('recent-logins')).toBeVisible();
      await expect(page.getByTestId('quick-actions')).toBeVisible();
      await expect(page.getByTestId('quick-action-profile')).toBeVisible();
      await expect(page.getByTestId('quick-action-users')).toHaveCount(0);

      await expect(sidebar.getByRole('link', { name: 'Tổng quan' })).toBeVisible();
      await expect(sidebar.getByRole('link', { name: 'Hồ sơ cá nhân' })).toBeVisible();
      await expect(sidebar.getByRole('link', { name: 'Người dùng' })).toHaveCount(0);
      await expect(sidebar.getByRole('link', { name: 'Vai trò' })).toHaveCount(0);
      await expect(sidebar.getByRole('link', { name: 'Quyền' })).toHaveCount(0);

      await page.reload();
      await expect(page).toHaveURL(/\/home$/);
    } finally {
      await deleteOwnAccountViaApi(request, account);
    }
  });

  test('USER is redirected away from admin routes by the route guard', async ({
    page,
    request,
  }) => {
    const account = uniqueAccount('shell');

    try {
      await registerViaApi(request, account);
      await loginViaUi(page, account);

      await page.goto('/users');
      await expect(page).toHaveURL(/\/home$/);
      await expectMessage(page, 'Bạn không có quyền truy cập chức năng này.');
    } finally {
      await deleteOwnAccountViaApi(request, account);
    }
  });

  test('Language switching from the topbar updates shell navigation labels', async ({
    page,
    request,
  }) => {
    const account = uniqueAccount('shell');

    try {
      await registerViaApi(request, account);
      await loginViaUi(page, account);
      await page.goto('/home');

      const sidebar = page.locator('aside').first();
      await expect(sidebar.getByRole('link', { name: 'Tổng quan' })).toBeVisible();
      await expect(sidebar.getByRole('link', { name: 'Hồ sơ cá nhân' })).toBeVisible();

      await page.getByTestId('topbar-lang-en').click();
      await expect(sidebar.getByRole('link', { name: 'Overview' })).toBeVisible();
      await expect(sidebar.getByRole('link', { name: 'My profile' })).toBeVisible();

      await page.getByTestId('topbar-lang-vi').click();
      await expect(sidebar.getByRole('link', { name: 'Tổng quan' })).toBeVisible();
      await expect(sidebar.getByRole('link', { name: 'Hồ sơ cá nhân' })).toBeVisible();
    } finally {
      await deleteOwnAccountViaApi(request, account);
    }
  });

  test('ADMIN sees admin navigation links in the sidebar', async ({ page }) => {
    await loginViaUi(page, ADMIN_ACCOUNT, ADMIN_PASSWORD);
    await page.goto('/home');

    await expect(page.getByTestId('home-page')).toBeVisible();
    await expect(page.getByTestId('quick-action-users')).toBeVisible();
    await expect(page.getByTestId('quick-action-roles')).toBeVisible();
    await expect(page.getByTestId('quick-action-permissions')).toBeVisible();

    const sidebar = page.locator('aside').first();
    await expect(sidebar.getByRole('link', { name: 'Người dùng' })).toBeVisible();
    await expect(sidebar.getByRole('link', { name: 'Vai trò' })).toBeVisible();
    await expect(sidebar.getByRole('link', { name: 'Quyền' })).toBeVisible();
  });
});

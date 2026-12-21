import { expect, test } from '@playwright/test';
import {
  ADMIN_ACCOUNT,
  ADMIN_PASSWORD,
  expectNoHorizontalOverflow,
  loginViaUi,
} from './helpers';

test.describe('Mobile navigation and responsive layout', () => {
  test.beforeEach(async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await loginViaUi(page, ADMIN_ACCOUNT, ADMIN_PASSWORD);
  });

  test('Mobile drawer navigation works on a narrow viewport', async ({ page }) => {
    await page.goto('/home');

    await expect(page.locator('header').first()).toBeVisible();
    await expect(page.locator('aside').first()).toBeHidden();
    await expectNoHorizontalOverflow(page, 'mobile /home');

    await page.getByRole('button', { name: 'Mở thanh điều hướng' }).click();
    const drawer = page.locator('aside').last();
    await expect(drawer).toBeVisible();

    await drawer.getByRole('link', { name: 'Hồ sơ cá nhân' }).click();
    await expect(page).toHaveURL(/\/profile$/);
    await expect(page.getByTestId('profile-summary')).toBeVisible();
    await expectNoHorizontalOverflow(page, 'mobile /profile');
  });

  for (const { route, table } of [
    { route: '/users', table: 'users-table' },
    { route: '/roles', table: 'roles-table' },
    { route: '/permissions', table: 'permissions-table' },
  ] as const) {
    test(`Admin management table ${table} does not overflow horizontally on mobile`, async ({
      page,
    }) => {
      await page.goto(route);

      await expect(page.getByTestId(table)).toBeVisible();
      await expectNoHorizontalOverflow(page, `mobile ${route}`);
    });
  }

  test('User can log out from the mobile user menu', async ({ page }) => {
    await page.goto('/home');

    await page.getByTestId('user-menu-btn').click();
    await expect(page.getByTestId('logout-btn')).toBeVisible();
    await page.getByTestId('logout-btn').click();

    await expect(page).toHaveURL(/\/auth$/);
    await page.reload();
    await expect(page).toHaveURL(/\/auth$/);
    await expect(page.locator('#accountName')).toBeVisible();
  });
});

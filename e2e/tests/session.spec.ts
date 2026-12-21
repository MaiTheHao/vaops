import { expect, test } from '@playwright/test';
import {
  PASSWORD,
  deleteOwnAccountViaApi,
  expectMessage,
  loginViaUi,
  registerViaApi,
  submitLoginForm,
  uniqueAccount,
} from './helpers';

test.describe('Session expiry handling', () => {
  test('Expired session redirects to "/auth" with notice and returns to the intended page after login', async ({
    page,
    request,
  }) => {
    const account = uniqueAccount('session');
    const displayName = `E2E Session ${account.slice(-8)}`;

    try {
      await registerViaApi(request, account, { displayName });
      await loginViaUi(page, account);
      await page.goto('/profile');
      await expect(page.getByTestId('profile-summary')).toBeVisible();

      await page.context().clearCookies();
      await page.getByTestId('profile-display-name-input').fill('E2E Session Edited');
      await page.getByTestId('profile-save-btn').click();

      await expect(page).toHaveURL(/\/auth\?returnUrl=%2Fprofile$/);
      await expectMessage(page, 'Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.');
      await expect(page.locator('#accountName')).toBeVisible();

      await submitLoginForm(page, account, PASSWORD);
      await expect(page).toHaveURL(/\/profile$/);
      await expect(page.getByTestId('profile-summary')).toBeVisible();

      await page.reload();
      await expect(page).toHaveURL(/\/profile$/);
      await expect(page.getByTestId('profile-summary')).toBeVisible();
    } finally {
      await deleteOwnAccountViaApi(request, account);
    }
  });
});

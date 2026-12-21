import { expect, test } from '@playwright/test';
import {
  NEW_PASSWORD,
  PASSWORD,
  confirmationDialog,
  deleteOwnAccountViaApi,
  expectMessage,
  loginViaUi,
  logoutViaUi,
  registerViaApi,
  submitLoginForm,
  uniqueAccount,
} from './helpers';

test.describe('Profile management for signed-in user', () => {
  test('Profile overview renders and inline validation resets the form', async ({
    page,
    request,
  }) => {
    const account = uniqueAccount('profile');
    const displayName = `E2E Profile ${account.slice(-8)}`;

    try {
      await registerViaApi(request, account, { displayName });
      await loginViaUi(page, account);

      await page.goto('/profile');
      await expect(page.getByTestId('profile-summary')).toBeVisible();
      await expect(page.getByTestId('profile-security')).toBeVisible();

      const displayNameInput = page.getByTestId('profile-display-name-input');
      await expect(displayNameInput).toHaveValue(displayName);

      await displayNameInput.fill('');
      await page.getByTestId('profile-save-btn').click();
      await expectMessage(page, 'Vui lòng nhập tên hiển thị.');

      await page.getByTestId('profile-reset-btn').click();
      await expect(displayNameInput).toHaveValue(displayName);
    } finally {
      await deleteOwnAccountViaApi(request, account);
    }
  });

  test('Editing the profile updates the shell identity and persists across reload', async ({
    page,
    request,
  }) => {
    const account = uniqueAccount('profile');
    const initialDisplayName = `E2E Profile ${account.slice(-8)}`;
    const updatedDisplayName = 'E2E Profile Updated';

    try {
      await registerViaApi(request, account, { displayName: initialDisplayName });
      await loginViaUi(page, account);
      await page.goto('/profile');

      const displayNameInput = page.getByTestId('profile-display-name-input');
      await expect(displayNameInput).toHaveValue(initialDisplayName);
      await displayNameInput.fill(updatedDisplayName);
      await page.getByTestId('profile-avatar-url-input').fill('https://example.com/e2e-avatar.png');
      await expect(page.getByTestId('profile-edit-card')).toContainText(updatedDisplayName);

      await page.getByTestId('profile-save-btn').click();
      await expectMessage(page, 'Cập nhật hồ sơ thành công.');
      await expect(page.getByTestId('user-menu-btn')).toContainText(updatedDisplayName);

      await page.reload();
      await expect(page.getByTestId('profile-display-name-input')).toHaveValue(updatedDisplayName);
    } finally {
      await deleteOwnAccountViaApi(request, account);
    }
  });

  test('Clearing the avatar URL persists an empty value', async ({ page, request }) => {
    const account = uniqueAccount('profile');
    const displayName = `E2E Profile ${account.slice(-8)}`;

    try {
      await registerViaApi(request, account, {
        displayName,
        avatarUrl: 'https://example.com/e2e-avatar.png',
      });
      await loginViaUi(page, account);
      await page.goto('/profile');

      const avatarInput = page.getByTestId('profile-avatar-url-input');
      await expect(avatarInput).toHaveValue('https://example.com/e2e-avatar.png');
      await avatarInput.fill('');
      await page.getByTestId('profile-save-btn').click();

      await expectMessage(page, 'Cập nhật hồ sơ thành công.');
      await expect(avatarInput).toHaveValue('');
      await page.reload();
      await expect(page.getByTestId('profile-avatar-url-input')).toHaveValue('');
    } finally {
      await deleteOwnAccountViaApi(request, account);
    }
  });

  test('Password change validates confirmation, succeeds and works on next login', async ({
    page,
    request,
  }) => {
    const account = uniqueAccount('profile');
    const displayName = `E2E Profile ${account.slice(-8)}`;

    try {
      await registerViaApi(request, account, { password: PASSWORD, displayName });
      await loginViaUi(page, account);
      await page.goto('/profile');
      await expect(page.getByTestId('profile-summary')).toBeVisible();

      await page.getByTestId('profile-old-password').fill(PASSWORD);
      await page.getByTestId('profile-new-password').fill(NEW_PASSWORD);
      await page.getByTestId('profile-confirm-password').fill('Mismatch@123');
      await page.getByTestId('profile-password-submit').click();
      await expectMessage(page, 'Mật khẩu xác nhận không khớp.');

      await page.getByTestId('profile-confirm-password').fill(NEW_PASSWORD);
      await page.getByTestId('profile-password-submit').click();
      await expectMessage(page, 'Đổi mật khẩu thành công.');
      await expect(page.getByTestId('profile-old-password')).toHaveValue('');

      await logoutViaUi(page);
      await page.goto('/auth');
      await submitLoginForm(page, account, NEW_PASSWORD);
      await expect(page).toHaveURL(/\/home$/);
      await expect(page.getByTestId('user-menu-btn')).toContainText(displayName);
    } finally {
      await deleteOwnAccountViaApi(request, account);
    }
  });

  test('Deleting the account requires confirmation and signs the user out', async ({
    page,
    request,
  }) => {
    const account = uniqueAccount('profile');
    const displayName = `E2E Profile ${account.slice(-8)}`;

    try {
      await registerViaApi(request, account, { displayName });
      await loginViaUi(page, account);
      await page.goto('/profile');

      await page.getByTestId('profile-delete-btn').click();
      const dialog = confirmationDialog(page);
      await expect(dialog).toBeVisible();
      await dialog.getByTestId('dialog-confirm-btn').click();

      await expect(page).toHaveURL(/\/auth$/);
      await expect(page.locator('#accountName')).toBeVisible();

      await page.reload();
      await expect(page).toHaveURL(/\/auth$/);
      await expect(page.locator('#accountName')).toBeVisible();
    } finally {
      await deleteOwnAccountViaApi(request, account);
    }
  });
});

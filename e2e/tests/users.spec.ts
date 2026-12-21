import { expect, test } from '@playwright/test';
import {
  ADMIN_ACCOUNT,
  ADMIN_PASSWORD,
  PASSWORD,
  confirmationDialog,
  createUserViaAdminApi,
  deleteUserByAccountNameViaAdminApi,
  expectMessage,
  loginViaUi,
  modalDialog,
  uniqueAccount,
} from './helpers';

test.describe('User administration (ADMIN+)', () => {
  test.beforeEach(async ({ page }) => {
    await loginViaUi(page, ADMIN_ACCOUNT, ADMIN_PASSWORD);
    await page.goto('/users');
    await expect(page.getByTestId('user-row').first()).toBeVisible();
  });

  test('ADMIN creates a new user and finds it by search', async ({ page, request }) => {
    const account = uniqueAccount('managed');
    const displayName = `E2E Managed ${account.slice(-8)}`;

    try {
      await page.getByTestId('users-create-btn').click();
      const form = modalDialog(page, 'user-form-modal');
      await expect(form).toBeVisible();

      await form.getByTestId('user-account-name-input').fill(account);
      await form.getByTestId('user-password-input').fill(PASSWORD);
      await form.getByTestId('user-display-name-input').fill(displayName);
      await page.getByTestId('user-submit-btn').click();

      await expectMessage(page, `Đã tạo người dùng ${displayName}.`);

      await page.getByTestId('users-search').fill(account);
      await expect(page.getByTestId('user-row')).toHaveCount(1);
      const row = page.getByTestId('user-row').first();
      await expect(row).toContainText(displayName);
      await expect(row).toContainText(`@${account}`);
    } finally {
      await deleteUserByAccountNameViaAdminApi(request, account);
    }
  });

  test('ADMIN edits a user display name', async ({ page, request }) => {
    const account = uniqueAccount('managed');
    const displayName = `E2E Managed ${account.slice(-8)}`;
    const updatedDisplayName = `E2E Managed Updated ${account.slice(-8)}`;

    try {
      await createUserViaAdminApi(request, account, displayName);
      await page.getByTestId('users-search').fill(account);
      await expect(page.getByTestId('user-row')).toHaveCount(1);
      const row = page.getByTestId('user-row').first();

      await row.getByTestId('user-edit-btn').click();
      const form = modalDialog(page, 'user-form-modal');
      await expect(form).toBeVisible();
      await form.getByTestId('user-display-name-input').fill(updatedDisplayName);
      await page.getByTestId('user-submit-btn').click();

      await expectMessage(page, `Đã cập nhật người dùng ${updatedDisplayName}.`);
      await expect(row).toContainText(updatedDisplayName);
    } finally {
      await deleteUserByAccountNameViaAdminApi(request, account);
    }
  });

  test('ADMIN assigns roles to a user via the dedicated modal', async ({ page, request }) => {
    const account = uniqueAccount('managed');
    const displayName = `E2E Managed ${account.slice(-8)}`;

    try {
      await createUserViaAdminApi(request, account, displayName);
      await page.getByTestId('users-search').fill(account);
      await expect(page.getByTestId('user-row')).toHaveCount(1);
      const row = page.getByTestId('user-row').first();
      await expect(row).toContainText('USER');

      await row.getByTestId('user-roles-btn').click();
      const modal = modalDialog(page, 'user-roles-modal');
      await expect(modal).toBeVisible();

      await modal.getByRole('checkbox', { name: 'ADMIN', exact: true }).check();
      await expect(page.getByTestId('user-roles-save-btn')).toBeEnabled();
      await page.getByTestId('user-roles-save-btn').click();

      await expectMessage(page, `Đã cập nhật vai trò cho ${displayName}.`);
      await expect(row).toContainText('ADMIN');
      await expect(row).toContainText('USER');
    } finally {
      await deleteUserByAccountNameViaAdminApi(request, account);
    }
  });

  test('ADMIN deactivates a user with confirmation', async ({ page, request }) => {
    const account = uniqueAccount('managed');
    const displayName = `E2E Managed ${account.slice(-8)}`;

    try {
      await createUserViaAdminApi(request, account, displayName);
      await page.getByTestId('users-search').fill(account);
      await expect(page.getByTestId('user-row')).toHaveCount(1);
      const row = page.getByTestId('user-row').first();

      await row.getByTestId('user-toggle-btn').click();
      const dialog = confirmationDialog(page);
      await expect(dialog).toBeVisible();
      await dialog.getByTestId('dialog-confirm-btn').click();

      await expectMessage(page, `Đã vô hiệu hóa ${displayName}.`);
      await expect(row).toContainText('Vô hiệu');
    } finally {
      await deleteUserByAccountNameViaAdminApi(request, account);
    }
  });

  test('ADMIN views user details in a modal and closes it', async ({ page, request }) => {
    const account = uniqueAccount('managed');
    const displayName = `E2E Managed ${account.slice(-8)}`;

    try {
      await createUserViaAdminApi(request, account, displayName);
      await page.getByTestId('users-search').fill(account);
      await expect(page.getByTestId('user-row')).toHaveCount(1);
      const row = page.getByTestId('user-row').first();

      await row.getByTestId('user-view-btn').click();
      const modal = modalDialog(page, 'user-detail-modal');
      await expect(modal).toBeVisible();
      await expect(modal).toContainText(`@${account}`);

      await page.getByTestId('user-detail-close').click();
      await expect(modal).toHaveCount(0);
    } finally {
      await deleteUserByAccountNameViaAdminApi(request, account);
    }
  });

  test('ADMIN soft deletes a user with confirmation', async ({ page, request }) => {
    const account = uniqueAccount('managed');
    const displayName = `E2E Managed ${account.slice(-8)}`;

    try {
      await createUserViaAdminApi(request, account, displayName);
      await page.getByTestId('users-search').fill(account);
      await expect(page.getByTestId('user-row')).toHaveCount(1);
      const row = page.getByTestId('user-row').first();

      await row.getByTestId('user-delete-btn').click();
      const dialog = confirmationDialog(page);
      await expect(dialog).toBeVisible();
      await dialog.getByTestId('dialog-confirm-btn').click();

      await expectMessage(page, `Đã xóa người dùng ${displayName}.`);
      await expect(page.getByTestId('user-row')).toHaveCount(0);
    } finally {
      await deleteUserByAccountNameViaAdminApi(request, account);
    }
  });
});

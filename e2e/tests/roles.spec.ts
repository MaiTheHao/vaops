import { expect, test } from '@playwright/test';
import {
  ADMIN_ACCOUNT,
  ADMIN_PASSWORD,
  confirmationDialog,
  createRoleViaAdminApi,
  deleteRoleByCodeViaAdminApi,
  expectMessage,
  loginViaUi,
  modalDialog,
  uniqueRoleCode,
} from './helpers';

test.describe('Role administration (ADMIN+)', () => {
  test.beforeEach(async ({ page }) => {
    await loginViaUi(page, ADMIN_ACCOUNT, ADMIN_PASSWORD);
    await page.goto('/roles');
    await expect(page.getByTestId('role-row').first()).toBeVisible();
  });

  test('ADMIN creates a role and finds it by search', async ({ page, request }) => {
    const roleCode = uniqueRoleCode('E2E_ROLE');
    const description = 'E2E role created by test';

    try {
      await page.getByTestId('roles-create-btn').click();
      const form = modalDialog(page, 'role-form-modal');
      await expect(form).toBeVisible();

      await form.getByTestId('role-code-input').fill(roleCode.toLowerCase());
      await form.getByTestId('role-description-input').fill(description);
      await page.getByTestId('role-submit-btn').click();

      await expectMessage(page, `Đã tạo vai trò ${roleCode}.`);

      await page.getByTestId('roles-search').fill(roleCode);
      await expect(page.getByTestId('role-row')).toHaveCount(1);
      await expect(page.getByTestId('role-row').first()).toContainText(roleCode);
    } finally {
      await deleteRoleByCodeViaAdminApi(request, roleCode);
    }
  });

  test('ADMIN assigns permissions through the permission matrix', async ({ page, request }) => {
    const roleCode = uniqueRoleCode('E2E_ROLE');

    try {
      await createRoleViaAdminApi(request, roleCode, 'E2E role for permission matrix');
      await page.getByTestId('roles-search').fill(roleCode);
      await expect(page.getByTestId('role-row')).toHaveCount(1);
      const row = page.getByTestId('role-row').first();
      await expect(row).toContainText(roleCode);

      await row.getByTestId('role-permissions-btn').click();
      const modal = modalDialog(page, 'role-permissions-modal');
      await expect(modal).toBeVisible();
      await expect(page.getByTestId('role-permissions-save-btn')).toBeDisabled();

      await modal.getByRole('checkbox', { name: 'USER:READ', exact: true }).check();
      await expect(page.getByTestId('role-permissions-save-btn')).toBeEnabled();
      await page.getByTestId('role-permissions-save-btn').click();

      await expectMessage(page, `Đã cập nhật quyền cho vai trò ${roleCode}.`);
      await expect(row).toContainText('1 quyền');
    } finally {
      await deleteRoleByCodeViaAdminApi(request, roleCode);
    }
  });

  test('ADMIN edits a role description', async ({ page, request }) => {
    const roleCode = uniqueRoleCode('E2E_ROLE');
    const updatedDescription = 'E2E role updated by test';

    try {
      await createRoleViaAdminApi(request, roleCode, 'E2E role to edit');
      await page.getByTestId('roles-search').fill(roleCode);
      await expect(page.getByTestId('role-row')).toHaveCount(1);
      const row = page.getByTestId('role-row').first();

      await row.getByTestId('role-edit-btn').click();
      const form = modalDialog(page, 'role-form-modal');
      await expect(form).toBeVisible();
      await form.getByTestId('role-description-input').fill(updatedDescription);
      await page.getByTestId('role-submit-btn').click();

      await expectMessage(page, `Đã cập nhật vai trò ${roleCode}.`);
      await expect(row).toContainText(updatedDescription);
    } finally {
      await deleteRoleByCodeViaAdminApi(request, roleCode);
    }
  });

  test('ADMIN deletes a role with confirmation', async ({ page, request }) => {
    const roleCode = uniqueRoleCode('E2E_ROLE');

    try {
      await createRoleViaAdminApi(request, roleCode, 'E2E role to delete');
      await page.getByTestId('roles-search').fill(roleCode);
      await expect(page.getByTestId('role-row')).toHaveCount(1);
      const row = page.getByTestId('role-row').first();

      await row.getByTestId('role-delete-btn').click();
      const dialog = confirmationDialog(page);
      await expect(dialog).toBeVisible();
      await dialog.getByTestId('dialog-confirm-btn').click();

      await expectMessage(page, `Đã xóa vai trò ${roleCode}.`);
      await expect(page.getByTestId('role-row')).toHaveCount(0);
    } finally {
      await deleteRoleByCodeViaAdminApi(request, roleCode);
    }
  });
});

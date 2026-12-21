import { expect, test } from '@playwright/test';
import {
  ADMIN_ACCOUNT,
  ADMIN_PASSWORD,
  confirmationDialog,
  createPermissionViaAdminApi,
  deletePermissionByResourceViaAdminApi,
  expectMessage,
  loginViaUi,
  modalDialog,
  uniquePermissionResource,
} from './helpers';

test.describe('Permission administration (ADMIN+)', () => {
  test.beforeEach(async ({ page }) => {
    await loginViaUi(page, ADMIN_ACCOUNT, ADMIN_PASSWORD);
    await page.goto('/permissions');
    await expect(page.getByTestId('permission-row').first()).toBeVisible();
  });

  test('ADMIN creates a permission with live label preview and finds it by search', async ({
    page,
    request,
  }) => {
    const resource = uniquePermissionResource('E2E_PERM');
    const code = `${resource}:READ`;
    const description = 'E2E permission created by test';

    try {
      await page.getByTestId('permissions-create-btn').click();
      const form = modalDialog(page, 'permission-form-modal');
      await expect(form).toBeVisible();

      await form.getByTestId('permission-resource-input').fill(resource);
      await form.getByTestId('permission-action-input').fill('read');
      await form.getByTestId('permission-description-input').fill(description);
      await expect(form).toContainText(code);

      await page.getByTestId('permission-submit-btn').click();
      await expectMessage(page, `Đã tạo quyền ${code}.`);

      await page.getByTestId('permissions-search').fill(resource);
      await expect(page.getByTestId('permission-row')).toHaveCount(1);
      await expect(page.getByTestId('permission-row').first()).toContainText(code);
    } finally {
      await deletePermissionByResourceViaAdminApi(request, resource);
    }
  });

  test('ADMIN edits a permission description', async ({ page, request }) => {
    const resource = uniquePermissionResource('E2E_PERM');
    const code = `${resource}:READ`;
    const updatedDescription = 'E2E permission updated by test';

    try {
      await createPermissionViaAdminApi(request, resource, 'READ', 'E2E permission seed');

      await page.getByTestId('permissions-search').fill(resource);
      await expect(page.getByTestId('permission-row')).toHaveCount(1);
      const row = page.getByTestId('permission-row').first();
      await expect(row).toContainText(code);

      await row.getByTestId('permission-edit-btn').click();
      const form = modalDialog(page, 'permission-form-modal');
      await expect(form).toBeVisible();
      await form.getByTestId('permission-description-input').fill(updatedDescription);
      await page.getByTestId('permission-submit-btn').click();

      await expectMessage(page, `Đã cập nhật quyền ${code}.`);
      await expect(row).toContainText(updatedDescription);
    } finally {
      await deletePermissionByResourceViaAdminApi(request, resource);
    }
  });

  test('ADMIN deletes a permission with confirmation', async ({ page, request }) => {
    const resource = uniquePermissionResource('E2E_PERM');
    const code = `${resource}:READ`;

    try {
      await createPermissionViaAdminApi(request, resource, 'READ', 'E2E permission to delete');

      await page.getByTestId('permissions-search').fill(resource);
      await expect(page.getByTestId('permission-row')).toHaveCount(1);
      const row = page.getByTestId('permission-row').first();
      await expect(row).toContainText(code);

      await row.getByTestId('permission-delete-btn').click();
      const dialog = confirmationDialog(page);
      await expect(dialog).toBeVisible();
      await dialog.getByTestId('dialog-confirm-btn').click();

      await expectMessage(page, `Đã xóa quyền ${code}.`);
      await expect(page.getByTestId('permission-row')).toHaveCount(0);
    } finally {
      await deletePermissionByResourceViaAdminApi(request, resource);
    }
  });

  test('ADMIN filters permissions by resource', async ({ page }) => {
    const resourceFilter = page.getByTestId('permissions-resource-filter');
    await expect(resourceFilter.locator('option[value="USER"]')).toHaveCount(1);

    await page.getByTestId('permissions-search').fill('');
    await resourceFilter.selectOption('USER');

    await expect(page.getByTestId('permission-row').first()).toContainText('USER');
  });
});

import { PermissionDto } from '../../shared/models/role.model';
import {
  PERMISSION_TOKEN_PATTERN,
  mergeCatalogOptions,
  permissionCode,
  validatePermissionForm,
} from './permission-form.util';

function makePermission(resource: string, action: string): PermissionDto {
  return {
    id: `${resource}:${action}`,
    code: `${resource}:${action}`,
    resource,
    action,
    description: null,
    active: true,
    createdAt: '2026-01-01T00:00:00Z',
    updatedAt: '2026-01-01T00:00:00Z',
  };
}

describe('permission-form.util', () => {
  describe('PERMISSION_TOKEN_PATTERN', () => {
    it('matches tokens of 2 to 64 uppercase alphanumeric/underscore characters', () => {
      expect(PERMISSION_TOKEN_PATTERN.test('AB')).toBe(true);
      expect(PERMISSION_TOKEN_PATTERN.test('USER_READ_2')).toBe(true);
      expect(PERMISSION_TOKEN_PATTERN.test('A'.repeat(64))).toBe(true);
    });

    it('rejects 1 char, 65 chars, hyphens and lowercase input', () => {
      expect(PERMISSION_TOKEN_PATTERN.test('A')).toBe(false);
      expect(PERMISSION_TOKEN_PATTERN.test('A'.repeat(65))).toBe(false);
      expect(PERMISSION_TOKEN_PATTERN.test('USER-READ')).toBe(false);
      expect(PERMISSION_TOKEN_PATTERN.test('user')).toBe(false);
      expect(PERMISSION_TOKEN_PATTERN.test('')).toBe(false);
    });
  });

  describe('validatePermissionForm', () => {
    it('accepts valid values and returns no errors', () => {
      expect(
        validatePermissionForm({ resource: 'USER', action: 'READ', description: 'View user' }),
      ).toEqual({});
    });

    it('returns required keys for blank or whitespace-only tokens', () => {
      expect(validatePermissionForm({ resource: '   ', action: '', description: '' })).toEqual({
        resource: 'permissions.form.resourceRequired',
        action: 'permissions.form.actionRequired',
      });
    });

    it('returns invalid keys for malformed tokens', () => {
      expect(
        validatePermissionForm({ resource: 'user-read', action: 'A', description: '' }),
      ).toEqual({
        resource: 'permissions.form.resourceInvalid',
        action: 'permissions.form.actionInvalid',
      });
      expect(
        validatePermissionForm({ resource: 'A'.repeat(65), action: 'B'.repeat(65), description: '' }),
      ).toEqual({
        resource: 'permissions.form.resourceInvalid',
        action: 'permissions.form.actionInvalid',
      });
    });

    it('normalizes trim and uppercase before validating', () => {
      expect(
        validatePermissionForm({
          resource: '  user_profile  ',
          action: ' read_all ',
          description: '  ok  ',
        }),
      ).toEqual({});
    });

    it('accepts 2 and 64 character tokens and rejects 1 and 65 characters', () => {
      expect(validatePermissionForm({ resource: 'AB', action: 'CD', description: '' })).toEqual({});
      expect(
        validatePermissionForm({
          resource: 'R'.repeat(64),
          action: 'A'.repeat(64),
          description: '',
        }),
      ).toEqual({});
      expect(validatePermissionForm({ resource: 'R', action: 'A', description: '' })).toEqual({
        resource: 'permissions.form.resourceInvalid',
        action: 'permissions.form.actionInvalid',
      });
      expect(
        validatePermissionForm({
          resource: 'R'.repeat(65),
          action: 'A'.repeat(65),
          description: '',
        }),
      ).toEqual({
        resource: 'permissions.form.resourceInvalid',
        action: 'permissions.form.actionInvalid',
      });
    });

    it('allows descriptions up to 1024 chars and rejects 1025 chars after trimming', () => {
      expect(
        validatePermissionForm({
          resource: 'USER',
          action: 'READ',
          description: 'd'.repeat(1024),
        }),
      ).toEqual({});
      expect(
        validatePermissionForm({
          resource: 'USER',
          action: 'READ',
          description: `  ${'d'.repeat(1024)}  `,
        }),
      ).toEqual({});
      expect(
        validatePermissionForm({
          resource: 'USER',
          action: 'READ',
          description: 'd'.repeat(1025),
        }),
      ).toEqual({ description: 'permissions.form.descriptionTooLong' });
    });

    it('reports all errors together', () => {
      expect(
        validatePermissionForm({
          resource: 'bad-token',
          action: '',
          description: 'd'.repeat(1025),
        }),
      ).toEqual({
        resource: 'permissions.form.resourceInvalid',
        action: 'permissions.form.actionRequired',
        description: 'permissions.form.descriptionTooLong',
      });
    });
  });

  describe('permissionCode', () => {
    it('joins normalized resource and action with a colon', () => {
      expect(permissionCode(' user ', ' read ')).toBe('USER:READ');
      expect(permissionCode('user_profile', 'manage_all')).toBe('USER_PROFILE:MANAGE_ALL');
    });

    it('returns an empty string when either side is empty', () => {
      expect(permissionCode('', 'READ')).toBe('');
      expect(permissionCode('USER', '   ')).toBe('');
      expect(permissionCode('', '')).toBe('');
    });
  });

  describe('mergeCatalogOptions', () => {
    it('returns sorted fallback actions when catalog is empty', () => {
      expect(mergeCatalogOptions([])).toEqual({
        resources: [],
        actions: ['CREATE', 'DELETE', 'MANAGE_PERMISSION', 'MANAGE_ROLE', 'READ', 'UPDATE'],
      });
    });

    it('returns unique sorted resources and merges actions with fallbacks', () => {
      const catalog = [
        makePermission('user', 'READ'),
        makePermission('USER', 'EXPORT'),
        makePermission('ROLE', 'UPDATE'),
        makePermission('billing', 'DELETE'),
      ];

      expect(mergeCatalogOptions(catalog)).toEqual({
        resources: ['BILLING', 'ROLE', 'USER'],
        actions: [
          'CREATE',
          'DELETE',
          'EXPORT',
          'MANAGE_PERMISSION',
          'MANAGE_ROLE',
          'READ',
          'UPDATE',
        ],
      });
    });

    it('ignores blank tokens and trims values', () => {
      const catalog = [
        makePermission('  ', 'CUSTOM '),
        makePermission(' audit ', '  '),
      ];

      expect(mergeCatalogOptions(catalog)).toEqual({
        resources: ['AUDIT'],
        actions: [
          'CREATE',
          'CUSTOM',
          'DELETE',
          'MANAGE_PERMISSION',
          'MANAGE_ROLE',
          'READ',
          'UPDATE',
        ],
      });
    });
  });
});

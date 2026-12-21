import { PermissionDto } from '../../shared/models/role.model';
import {
  diffPermissionSelection,
  groupPermissions,
  ROLE_CODE_PATTERN,
  validateRoleForm,
} from './role-form.util';

function makePermission(
  overrides: Pick<PermissionDto, 'id' | 'code' | 'resource' | 'action'> &
    Partial<PermissionDto>,
): PermissionDto {
  return {
    description: null,
    active: true,
    createdAt: '2026-01-01T00:00:00Z',
    updatedAt: '2026-01-01T00:00:00Z',
    ...overrides,
  };
}

describe('validateRoleForm', () => {
  it('requires a non-empty code', () => {
    expect(validateRoleForm({ code: '', description: '' })).toEqual({
      code: 'roles.form.codeRequired',
    });
    expect(validateRoleForm({ code: '   ', description: '' })).toEqual({
      code: 'roles.form.codeRequired',
    });
  });

  it('rejects codes that do not match the pattern', () => {
    expect(validateRoleForm({ code: 'a', description: '' })).toEqual({
      code: 'roles.form.codeInvalid',
    });
    expect(validateRoleForm({ code: 'AB', description: '' })).toEqual({});
    expect(validateRoleForm({ code: 'lowercase', description: '' })).toEqual({
      code: 'roles.form.codeInvalid',
    });
    expect(validateRoleForm({ code: 'HAS SPACE', description: '' })).toEqual({
      code: 'roles.form.codeInvalid',
    });
    expect(validateRoleForm({ code: 'A'.repeat(65), description: '' })).toEqual({
      code: 'roles.form.codeInvalid',
    });
    expect(ROLE_CODE_PATTERN.test('OPERATIONS_2')).toBe(true);
  });

  it('accepts valid codes and descriptions', () => {
    expect(
      validateRoleForm({ code: 'OPERATIONS', description: 'Daily operations' }),
    ).toEqual({});
    expect(
      validateRoleForm({ code: 'A'.repeat(64), description: 'x'.repeat(1024) }),
    ).toEqual({});
  });

  it('rejects descriptions longer than 1024 characters', () => {
    expect(
      validateRoleForm({ code: 'ADMIN', description: 'x'.repeat(1025) }),
    ).toEqual({
      description: 'roles.form.descriptionTooLong',
    });
  });

  it('reports both field errors together', () => {
    expect(validateRoleForm({ code: 'bad code', description: 'x'.repeat(1025) })).toEqual({
      code: 'roles.form.codeInvalid',
      description: 'roles.form.descriptionTooLong',
    });
  });
});

describe('diffPermissionSelection', () => {
  it('returns empty lists when nothing changed', () => {
    expect(diffPermissionSelection(['a', 'b'], ['b', 'a'])).toEqual({
      toAdd: [],
      toRemove: [],
    });
  });

  it('computes additions and removals', () => {
    expect(diffPermissionSelection(['a', 'b'], ['b', 'c'])).toEqual({
      toAdd: ['c'],
      toRemove: ['a'],
    });
  });

  it('handles empty originals and empty selections', () => {
    expect(diffPermissionSelection([], ['a', 'b'])).toEqual({
      toAdd: ['a', 'b'],
      toRemove: [],
    });
    expect(diffPermissionSelection(['a', 'b'], [])).toEqual({
      toAdd: [],
      toRemove: ['a', 'b'],
    });
  });

  it('ignores duplicates in either list', () => {
    expect(diffPermissionSelection(['a', 'a'], ['a', 'b', 'b'])).toEqual({
      toAdd: ['b'],
      toRemove: [],
    });
  });
});

describe('groupPermissions', () => {
  const permissions: PermissionDto[] = [
    makePermission({
      id: 'p4',
      code: 'USER:DELETE',
      resource: 'USER',
      action: 'DELETE',
      description: 'Remove users',
    }),
    makePermission({
      id: 'p1',
      code: 'ROLE:CREATE',
      resource: 'ROLE',
      action: 'CREATE',
      description: 'Create roles',
    }),
    makePermission({
      id: 'p3',
      code: 'USER:CREATE',
      resource: 'USER',
      action: 'CREATE',
      description: null,
    }),
    makePermission({
      id: 'p2',
      code: 'ROLE:UPDATE',
      resource: 'ROLE',
      action: 'UPDATE',
      description: 'Update roles',
    }),
  ];

  it('groups by resource in ascending order and sorts actions ascending', () => {
    const groups = groupPermissions(permissions, '');
    expect(groups.map((group) => group.resource)).toEqual(['ROLE', 'USER']);
    expect(groups[0].permissions.map((permission) => permission.action)).toEqual([
      'CREATE',
      'UPDATE',
    ]);
    expect(groups[1].permissions.map((permission) => permission.action)).toEqual([
      'CREATE',
      'DELETE',
    ]);
  });

  it('filters case-insensitively across code, resource, action and description', () => {
    const byDescription = groupPermissions(permissions, 'REMOVE');
    expect(byDescription).toHaveLength(1);
    expect(byDescription[0].resource).toBe('USER');
    expect(byDescription[0].permissions.map((permission) => permission.id)).toEqual(['p4']);

    const byResource = groupPermissions(permissions, 'role');
    expect(byResource.map((group) => group.resource)).toEqual(['ROLE']);
    expect(byResource[0].permissions).toHaveLength(2);

    const byAction = groupPermissions(permissions, 'update');
    expect(byAction).toHaveLength(1);
    expect(byAction[0].permissions.map((permission) => permission.id)).toEqual(['p2']);

    const byCode = groupPermissions(permissions, 'user:create');
    expect(byCode).toHaveLength(1);
    expect(byCode[0].permissions.map((permission) => permission.id)).toEqual(['p3']);
  });

  it('trims the search term and returns no groups when nothing matches', () => {
    expect(groupPermissions(permissions, '  role  ').map((group) => group.resource)).toEqual([
      'ROLE',
    ]);
    expect(groupPermissions(permissions, 'missing')).toEqual([]);
    expect(groupPermissions([], '')).toEqual([]);
  });

  it('does not mutate the input list', () => {
    const originalIds = permissions.map((permission) => permission.id);
    groupPermissions(permissions, '');
    expect(permissions.map((permission) => permission.id)).toEqual(originalIds);
  });
});

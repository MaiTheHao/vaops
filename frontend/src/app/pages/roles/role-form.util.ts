import { PermissionDto } from '../../shared/models/role.model';

// Frontend product convention is intentionally stricter than the backend's
// non-blank <=256 token validation: role codes are uppercase alphanumeric
// tokens (2..64 chars) and are uppercased before submit.
export const ROLE_CODE_PATTERN = /^[A-Z0-9_]{2,64}$/;
export const ROLE_DESCRIPTION_MAX_LENGTH = 1024;

export type RoleFormValues = {
  code: string;
  description: string;
};

export type RoleFormErrors = Partial<Record<'code' | 'description', string>>;

export type PermissionGroup = {
  resource: string;
  permissions: PermissionDto[];
};

export type PermissionSelectionDiff = {
  toAdd: string[];
  toRemove: string[];
};

export function validateRoleForm(values: RoleFormValues): RoleFormErrors {
  const errors: RoleFormErrors = {};

  if (values.code.trim().length === 0) {
    errors.code = 'roles.form.codeRequired';
  } else if (!ROLE_CODE_PATTERN.test(values.code)) {
    errors.code = 'roles.form.codeInvalid';
  }

  if (values.description.length > ROLE_DESCRIPTION_MAX_LENGTH) {
    errors.description = 'roles.form.descriptionTooLong';
  }

  return errors;
}

export function diffPermissionSelection(
  originalIds: string[],
  selectedIds: string[],
): PermissionSelectionDiff {
  const original = new Set(originalIds);
  const selected = new Set(selectedIds);

  const toAdd: string[] = [];
  for (const id of selected) {
    if (!original.has(id)) {
      toAdd.push(id);
    }
  }

  const toRemove: string[] = [];
  for (const id of original) {
    if (!selected.has(id)) {
      toRemove.push(id);
    }
  }

  return { toAdd, toRemove };
}

export function groupPermissions(permissions: PermissionDto[], search: string): PermissionGroup[] {
  const term = search.trim().toLowerCase();

  const filtered = term
    ? permissions.filter((permission) => {
        const fields = [
          permission.code,
          permission.resource,
          permission.action,
          permission.description ?? '',
        ];
        return fields.some((field) => field.toLowerCase().includes(term));
      })
    : permissions;

  const grouped = new Map<string, PermissionDto[]>();
  for (const permission of filtered) {
    const existing = grouped.get(permission.resource);
    if (existing) {
      existing.push(permission);
    } else {
      grouped.set(permission.resource, [permission]);
    }
  }

  return Array.from(grouped.entries())
    .sort(([a], [b]) => a.localeCompare(b))
    .map(([resource, items]) => ({
      resource,
      permissions: [...items].sort(
        (a, b) => a.action.localeCompare(b.action) || a.code.localeCompare(b.code),
      ),
    }));
}

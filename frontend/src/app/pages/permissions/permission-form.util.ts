import { PermissionDto } from '../../shared/models/role.model';

// Frontend product convention is intentionally stricter than the backend's
// non-blank <=256 token validation: resources/actions are uppercase
// alphanumeric tokens (2..64 chars), normalized to uppercase before submit.
export const PERMISSION_TOKEN_PATTERN = /^[A-Z0-9_]{2,64}$/;

export const PERMISSION_DESCRIPTION_MAX_LENGTH = 1024;

export const FALLBACK_PERMISSION_ACTIONS: readonly string[] = [
  'READ',
  'CREATE',
  'UPDATE',
  'DELETE',
  'MANAGE_ROLE',
  'MANAGE_PERMISSION',
];

export interface PermissionFormValues {
  resource: string;
  action: string;
  description: string;
}

export type PermissionFormErrors = Partial<Record<'resource' | 'action' | 'description', string>>;

export function validatePermissionForm(values: PermissionFormValues): PermissionFormErrors {
  const errors: PermissionFormErrors = {};
  const resource = values.resource.trim().toUpperCase();
  const action = values.action.trim().toUpperCase();
  const description = values.description.trim();

  if (!resource) {
    errors.resource = 'permissions.form.resourceRequired';
  } else if (!PERMISSION_TOKEN_PATTERN.test(resource)) {
    errors.resource = 'permissions.form.resourceInvalid';
  }

  if (!action) {
    errors.action = 'permissions.form.actionRequired';
  } else if (!PERMISSION_TOKEN_PATTERN.test(action)) {
    errors.action = 'permissions.form.actionInvalid';
  }

  if (description.length > PERMISSION_DESCRIPTION_MAX_LENGTH) {
    errors.description = 'permissions.form.descriptionTooLong';
  }

  return errors;
}

export function permissionCode(resource: string, action: string): string {
  const normalizedResource = resource.trim().toUpperCase();
  const normalizedAction = action.trim().toUpperCase();
  if (!normalizedResource || !normalizedAction) return '';
  return `${normalizedResource}:${normalizedAction}`;
}

export function mergeCatalogOptions(catalog: PermissionDto[]): {
  resources: string[];
  actions: string[];
} {
  const resources = new Set<string>();
  const actions = new Set<string>(FALLBACK_PERMISSION_ACTIONS);

  for (const permission of catalog) {
    const resource = permission.resource.trim().toUpperCase();
    const action = permission.action.trim().toUpperCase();
    if (resource) resources.add(resource);
    if (action) actions.add(action);
  }

  return {
    resources: Array.from(resources).sort(),
    actions: Array.from(actions).sort(),
  };
}

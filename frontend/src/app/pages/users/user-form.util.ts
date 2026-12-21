export type UserFormMode = 'create' | 'edit';

export type UserFormField = 'accountName' | 'password' | 'displayName' | 'avatarUrl';

export interface UserFormValues {
  accountName: string;
  password: string;
  displayName: string;
  avatarUrl: string;
}

export type UserFormErrors = Partial<Record<UserFormField, string>>;

export interface RoleSelectionDiff {
  toAdd: string[];
  toRemove: string[];
}

export const ACCOUNT_NAME_PATTERN = /^[A-Za-z0-9._-]{3,64}$/;
export const PASSWORD_MIN_LENGTH = 8;
export const PASSWORD_MAX_LENGTH = 256;
// Must match backend user DTOs / users.display_name VARCHAR(256).
export const DISPLAY_NAME_MAX_LENGTH = 256;
export const AVATAR_URL_MAX_LENGTH = 1024;

function hasAllowedAvatarPrefix(url: string): boolean {
  return url.startsWith('http://') || url.startsWith('https://') || url.startsWith('/');
}

/**
 * Validates the create/edit user form. Returns a map of translation keys keyed by field name.
 * Empty map means the form is valid.
 */
export function validateUserForm(mode: UserFormMode, values: UserFormValues): UserFormErrors {
  const errors: UserFormErrors = {};
  const isCreate = mode === 'create';

  if (isCreate) {
    const accountName = values.accountName.trim();
    if (accountName.length === 0) {
      errors.accountName = 'users.create.accountNameRequired';
    } else if (!ACCOUNT_NAME_PATTERN.test(accountName)) {
      errors.accountName = 'users.create.accountNameInvalid';
    }

    if (values.password.length === 0) {
      errors.password = 'users.create.passwordRequired';
    } else if (values.password.length < PASSWORD_MIN_LENGTH) {
      errors.password = 'users.create.passwordTooShort';
    } else if (values.password.length > PASSWORD_MAX_LENGTH) {
      errors.password = 'users.create.passwordTooLong';
    }
  }

  const displayName = values.displayName.trim();
  if (displayName.length === 0) {
    errors.displayName = isCreate
      ? 'users.create.displayNameRequired'
      : 'users.edit.displayNameRequired';
  } else if (displayName.length > DISPLAY_NAME_MAX_LENGTH) {
    errors.displayName = isCreate
      ? 'users.create.displayNameTooLong'
      : 'users.edit.displayNameTooLong';
  }

  const avatarUrl = values.avatarUrl.trim();
  if (avatarUrl.length > 0) {
    // No dedicated "too long" key exists for avatarUrl; reuse the invalid-URL key.
    if (avatarUrl.length > AVATAR_URL_MAX_LENGTH || !hasAllowedAvatarPrefix(avatarUrl)) {
      errors.avatarUrl = isCreate ? 'users.create.avatarUrlInvalid' : 'users.edit.avatarUrlInvalid';
    }
  }

  return errors;
}

/** Computes the role ids to assign and revoke between two role id lists. */
export function diffRoleSelection(
  originalIds: readonly string[],
  selectedIds: readonly string[],
): RoleSelectionDiff {
  const original = new Set(originalIds);
  const selected = new Set(selectedIds);
  const toAdd: string[] = [];
  const toRemove: string[] = [];

  const added = new Set<string>();
  for (const id of selectedIds) {
    if (!original.has(id) && !added.has(id)) {
      added.add(id);
      toAdd.push(id);
    }
  }

  const removed = new Set<string>();
  for (const id of originalIds) {
    if (!selected.has(id) && !removed.has(id)) {
      removed.add(id);
      toRemove.push(id);
    }
  }

  return { toAdd, toRemove };
}

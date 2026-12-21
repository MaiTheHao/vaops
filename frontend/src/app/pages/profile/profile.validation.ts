export interface ProfileFormValues {
  displayName: string;
  avatarUrl: string;
}

export interface PasswordFormValues {
  oldPassword: string;
  newPassword: string;
  confirmPassword: string;
}

export type PasswordStrength = 0 | 1 | 2 | 3 | 4;

// Must match backend PutUpdateProfileWebRequest / RegisterWebRequestDto (@Size(max = 256)).
const DISPLAY_NAME_MAX_LENGTH = 256;
const AVATAR_URL_MAX_LENGTH = 1024;
const PASSWORD_MIN_LENGTH = 8;
const PASSWORD_MAX_LENGTH = 256;
const URL_PREFIX_PATTERN = /^(https?:\/\/|\/)/;

/**
 * Validates the profile form and returns translation keys for every error.
 * An empty array means the form is valid.
 */
export function validateProfileForm(values: ProfileFormValues): string[] {
  const errors: string[] = [];
  const displayName = values.displayName.trim();
  const avatarUrl = values.avatarUrl.trim();

  if (!displayName) {
    errors.push('profile.edit.displayNameRequired');
  } else if (displayName.length > DISPLAY_NAME_MAX_LENGTH) {
    errors.push('profile.edit.displayNameTooLong');
  }

  if (avatarUrl.length > AVATAR_URL_MAX_LENGTH) {
    errors.push('profile.edit.avatarUrlTooLong');
  } else if (avatarUrl && !URL_PREFIX_PATTERN.test(avatarUrl)) {
    errors.push('profile.edit.avatarUrlInvalid');
  }

  return errors;
}

/**
 * Validates the change-password form and returns translation keys for every
 * error. An empty array means the form is valid.
 */
export function validatePasswordForm(values: PasswordFormValues): string[] {
  const errors: string[] = [];
  const oldPassword = values.oldPassword;
  const newPassword = values.newPassword;
  const confirmPassword = values.confirmPassword;

  const hasOld = oldPassword.trim().length > 0;
  const hasNew = newPassword.trim().length > 0;
  const hasConfirm = confirmPassword.trim().length > 0;

  if (!hasOld) {
    errors.push('profile.password.oldRequired');
  }

  if (!hasNew) {
    errors.push('profile.password.newRequired');
  } else {
    if (newPassword.length < PASSWORD_MIN_LENGTH) {
      errors.push('profile.password.newTooShort');
    }
    if (newPassword.length > PASSWORD_MAX_LENGTH) {
      errors.push('profile.password.newTooLong');
    }
    if (hasOld && newPassword === oldPassword) {
      errors.push('profile.password.newSameAsOld');
    }
  }

  if (!hasConfirm) {
    errors.push('profile.password.confirmRequired');
  } else if (confirmPassword !== newPassword) {
    errors.push('profile.password.confirmMismatch');
  }

  return errors;
}

/**
 * Scores a password from 0 (empty / weak) to 4 (all criteria met).
 * Passwords shorter than 8 characters are capped at 1 (weak).
 */
export function passwordStrength(password: string): PasswordStrength {
  if (!password) {
    return 0;
  }

  let score = 0;
  if (password.length >= PASSWORD_MIN_LENGTH) score += 1;
  if (/[a-z]/.test(password) && /[A-Z]/.test(password)) score += 1;
  if (/\d/.test(password)) score += 1;
  if (/[^A-Za-z0-9]/.test(password)) score += 1;

  if (password.length < PASSWORD_MIN_LENGTH) {
    return score > 0 ? 1 : 0;
  }

  switch (score) {
    case 1:
      return 1;
    case 2:
      return 2;
    case 3:
      return 3;
    default:
      return 4;
  }
}

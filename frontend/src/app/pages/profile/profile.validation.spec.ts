import { passwordStrength, validatePasswordForm, validateProfileForm } from './profile.validation';

describe('validateProfileForm', () => {
  it('returns no errors for a valid profile form', () => {
    expect(
      validateProfileForm({
        displayName: 'Nguyen Van A',
        avatarUrl: 'https://example.com/avatar.png',
      }),
    ).toEqual([]);
  });

  it('accepts an empty avatar URL (initials fallback)', () => {
    expect(validateProfileForm({ displayName: 'Alice', avatarUrl: '' })).toEqual([]);
    expect(validateProfileForm({ displayName: 'Alice', avatarUrl: '   ' })).toEqual([]);
  });

  it('accepts http, https and root-relative avatar URLs', () => {
    expect(
      validateProfileForm({ displayName: 'Alice', avatarUrl: 'http://cdn.local/a.png' }),
    ).toEqual([]);
    expect(
      validateProfileForm({ displayName: 'Alice', avatarUrl: 'https://cdn.local/a.png' }),
    ).toEqual([]);
    expect(
      validateProfileForm({ displayName: 'Alice', avatarUrl: '/assets/avatars/a.png' }),
    ).toEqual([]);
  });

  it('requires displayName (empty and whitespace only)', () => {
    expect(validateProfileForm({ displayName: '', avatarUrl: '' })).toEqual([
      'profile.edit.displayNameRequired',
    ]);
    expect(validateProfileForm({ displayName: '   ', avatarUrl: '' })).toEqual([
      'profile.edit.displayNameRequired',
    ]);
  });

  it('allows displayName up to 256 characters and rejects 257', () => {
    expect(validateProfileForm({ displayName: 'a'.repeat(256), avatarUrl: '' })).toEqual([]);
    expect(validateProfileForm({ displayName: 'a'.repeat(257), avatarUrl: '' })).toEqual([
      'profile.edit.displayNameTooLong',
    ]);
  });

  it('trims displayName before measuring length', () => {
    expect(validateProfileForm({ displayName: `  ${'a'.repeat(256)}  `, avatarUrl: '' })).toEqual(
      [],
    );
  });

  it('rejects avatarUrl without http://, https:// or / prefix', () => {
    expect(
      validateProfileForm({ displayName: 'Alice', avatarUrl: 'ftp://cdn.local/a.png' }),
    ).toEqual(['profile.edit.avatarUrlInvalid']);
    expect(validateProfileForm({ displayName: 'Alice', avatarUrl: 'example.com/a.png' })).toEqual([
      'profile.edit.avatarUrlInvalid',
    ]);
    expect(validateProfileForm({ displayName: 'Alice', avatarUrl: 'javascript:alert(1)' })).toEqual(
      ['profile.edit.avatarUrlInvalid'],
    );
  });

  it('allows avatarUrl up to 1024 characters and rejects 1025', () => {
    const valid = `https://example.com/${'a'.repeat(1024 - 'https://example.com/'.length)}`;
    expect(valid.length).toBe(1024);
    expect(validateProfileForm({ displayName: 'Alice', avatarUrl: valid })).toEqual([]);
    expect(validateProfileForm({ displayName: 'Alice', avatarUrl: `${valid}a` })).toEqual([
      'profile.edit.avatarUrlTooLong',
    ]);
  });

  it('reports multiple errors together', () => {
    expect(validateProfileForm({ displayName: 'a'.repeat(257), avatarUrl: 'ftp://bad' })).toEqual([
      'profile.edit.displayNameTooLong',
      'profile.edit.avatarUrlInvalid',
    ]);
  });
});

describe('validatePasswordForm', () => {
  const valid = {
    oldPassword: 'OldPass1!',
    newPassword: 'NewPass2@',
    confirmPassword: 'NewPass2@',
  };

  it('returns no errors for a valid password form', () => {
    expect(validatePasswordForm(valid)).toEqual([]);
  });

  it('requires oldPassword', () => {
    expect(validatePasswordForm({ ...valid, oldPassword: '' })).toEqual([
      'profile.password.oldRequired',
    ]);
    expect(validatePasswordForm({ ...valid, oldPassword: '   ' })).toEqual([
      'profile.password.oldRequired',
    ]);
  });

  it('requires newPassword', () => {
    expect(validatePasswordForm({ ...valid, newPassword: '', confirmPassword: '' })).toEqual([
      'profile.password.newRequired',
      'profile.password.confirmRequired',
    ]);
  });

  it('enforces newPassword minimum length boundary (8 valid, 7 invalid)', () => {
    expect(
      validatePasswordForm({
        oldPassword: 'OldPass1!',
        newPassword: 'Abcdef1!',
        confirmPassword: 'Abcdef1!',
      }),
    ).toEqual([]);
    expect(
      validatePasswordForm({
        oldPassword: 'OldPass1!',
        newPassword: 'Abcdef1',
        confirmPassword: 'Abcdef1',
      }),
    ).toEqual(['profile.password.newTooShort']);
  });

  it('enforces newPassword maximum length boundary (256 valid, 257 invalid)', () => {
    const max = 'a'.repeat(256);
    expect(
      validatePasswordForm({ oldPassword: 'OldPass1!', newPassword: max, confirmPassword: max }),
    ).toEqual([]);
    const over = 'a'.repeat(257);
    expect(
      validatePasswordForm({ oldPassword: 'OldPass1!', newPassword: over, confirmPassword: over }),
    ).toEqual(['profile.password.newTooLong']);
  });

  it('rejects newPassword identical to oldPassword', () => {
    expect(
      validatePasswordForm({
        oldPassword: 'SamePass1!',
        newPassword: 'SamePass1!',
        confirmPassword: 'SamePass1!',
      }),
    ).toEqual(['profile.password.newSameAsOld']);
  });

  it('requires confirmPassword', () => {
    expect(validatePasswordForm({ ...valid, confirmPassword: '' })).toEqual([
      'profile.password.confirmRequired',
    ]);
  });

  it('rejects a mismatched confirmPassword', () => {
    expect(validatePasswordForm({ ...valid, confirmPassword: 'Different1!' })).toEqual([
      'profile.password.confirmMismatch',
    ]);
  });

  it('reports several password errors at once', () => {
    expect(
      validatePasswordForm({ oldPassword: '', newPassword: 'short', confirmPassword: 'other' }),
    ).toEqual([
      'profile.password.oldRequired',
      'profile.password.newTooShort',
      'profile.password.confirmMismatch',
    ]);
  });
});

describe('passwordStrength', () => {
  it('returns 0 for an empty password', () => {
    expect(passwordStrength('')).toBe(0);
  });

  it('returns 0 for a non-empty password meeting no criteria', () => {
    expect(passwordStrength('abcdefg')).toBe(0);
  });

  it('caps passwords shorter than 8 characters at 1', () => {
    expect(passwordStrength('Abc1!')).toBe(1);
    expect(passwordStrength('Abcdefg')).toBe(1);
  });

  it('scores 1 for length only', () => {
    expect(passwordStrength('abcdefgh')).toBe(1);
  });

  it('scores 2 for length plus one criterion', () => {
    expect(passwordStrength('Abcdefgh')).toBe(2);
    expect(passwordStrength('abcdefg1')).toBe(2);
    expect(passwordStrength('abcdefg!')).toBe(2);
  });

  it('scores 3 for length plus two criteria', () => {
    expect(passwordStrength('Abcdefg1')).toBe(3);
    expect(passwordStrength('Abcdefg!')).toBe(3);
    expect(passwordStrength('abcdef1!')).toBe(3);
  });

  it('scores 4 when length, mixed case, digit and symbol are all present', () => {
    expect(passwordStrength('Abcdef1!')).toBe(4);
    expect(passwordStrength('Str0ng@Passw0rd')).toBe(4);
  });
});

import {
  ACCOUNT_NAME_PATTERN,
  AVATAR_URL_MAX_LENGTH,
  DISPLAY_NAME_MAX_LENGTH,
  PASSWORD_MAX_LENGTH,
  PASSWORD_MIN_LENGTH,
  UserFormValues,
  diffRoleSelection,
  validateUserForm,
} from './user-form.util';

function validCreateValues(overrides: Partial<UserFormValues> = {}): UserFormValues {
  return {
    accountName: 'nguyen.van.a',
    password: 'password123',
    displayName: 'Nguyễn Văn A',
    avatarUrl: '',
    ...overrides,
  };
}

function validEditValues(overrides: Partial<UserFormValues> = {}): UserFormValues {
  return {
    accountName: '',
    password: '',
    displayName: 'Nguyễn Văn A',
    avatarUrl: '',
    ...overrides,
  };
}

describe('validateUserForm - create mode', () => {
  it('returns no errors for valid values', () => {
    expect(validateUserForm('create', validCreateValues())).toEqual({});
  });

  it('requires accountName', () => {
    expect(validateUserForm('create', validCreateValues({ accountName: '' }))).toEqual({
      accountName: 'users.create.accountNameRequired',
    });
    expect(validateUserForm('create', validCreateValues({ accountName: '   ' }))).toEqual({
      accountName: 'users.create.accountNameRequired',
    });
  });

  it('enforces accountName pattern and 3..64 length boundaries', () => {
    expect(ACCOUNT_NAME_PATTERN.test('abc')).toBe(true);
    expect(ACCOUNT_NAME_PATTERN.test('a'.repeat(64))).toBe(true);
    expect(ACCOUNT_NAME_PATTERN.test('A.b_c-1')).toBe(true);

    expect(validateUserForm('create', validCreateValues({ accountName: 'ab' }))).toEqual({
      accountName: 'users.create.accountNameInvalid',
    });
    expect(validateUserForm('create', validCreateValues({ accountName: 'a'.repeat(65) }))).toEqual({
      accountName: 'users.create.accountNameInvalid',
    });
    expect(validateUserForm('create', validCreateValues({ accountName: 'bad name' }))).toEqual({
      accountName: 'users.create.accountNameInvalid',
    });
    expect(validateUserForm('create', validCreateValues({ accountName: 'bad@name' }))).toEqual({
      accountName: 'users.create.accountNameInvalid',
    });
    // trims whitespace before testing the pattern
    expect(
      validateUserForm('create', validCreateValues({ accountName: '  valid.name  ' })),
    ).toEqual({});
  });

  it('requires password', () => {
    expect(validateUserForm('create', validCreateValues({ password: '' }))).toEqual({
      password: 'users.create.passwordRequired',
    });
  });

  it('enforces password length boundaries 8..256', () => {
    expect(PASSWORD_MIN_LENGTH).toBe(8);
    expect(PASSWORD_MAX_LENGTH).toBe(256);

    expect(validateUserForm('create', validCreateValues({ password: 'a'.repeat(7) }))).toEqual({
      password: 'users.create.passwordTooShort',
    });
    expect(validateUserForm('create', validCreateValues({ password: 'a'.repeat(8) }))).toEqual({});
    expect(validateUserForm('create', validCreateValues({ password: 'a'.repeat(256) }))).toEqual(
      {},
    );
    expect(validateUserForm('create', validCreateValues({ password: 'a'.repeat(257) }))).toEqual({
      password: 'users.create.passwordTooLong',
    });
  });

  it('requires displayName and enforces max length 256', () => {
    expect(DISPLAY_NAME_MAX_LENGTH).toBe(256);
    expect(validateUserForm('create', validCreateValues({ displayName: '   ' }))).toEqual({
      displayName: 'users.create.displayNameRequired',
    });
    expect(validateUserForm('create', validCreateValues({ displayName: 'a'.repeat(256) }))).toEqual(
      {},
    );
    expect(validateUserForm('create', validCreateValues({ displayName: 'a'.repeat(257) }))).toEqual(
      { displayName: 'users.create.displayNameTooLong' },
    );
  });

  it('accepts empty avatarUrl and valid avatar prefixes', () => {
    expect(validateUserForm('create', validCreateValues({ avatarUrl: '' }))).toEqual({});
    expect(validateUserForm('create', validCreateValues({ avatarUrl: '   ' }))).toEqual({});
    expect(
      validateUserForm('create', validCreateValues({ avatarUrl: 'http://example.com/a.png' })),
    ).toEqual({});
    expect(
      validateUserForm('create', validCreateValues({ avatarUrl: 'https://example.com/a.png' })),
    ).toEqual({});
    expect(validateUserForm('create', validCreateValues({ avatarUrl: '/avatars/a.png' }))).toEqual(
      {},
    );
  });

  it('rejects invalid avatarUrl prefixes', () => {
    for (const avatarUrl of ['ftp://example.com/a.png', 'example.com/a.png', 'http:/x.png']) {
      expect(validateUserForm('create', validCreateValues({ avatarUrl }))).toEqual({
        avatarUrl: 'users.create.avatarUrlInvalid',
      });
    }
  });

  it('enforces avatarUrl max length 1024', () => {
    expect(AVATAR_URL_MAX_LENGTH).toBe(1024);
    const atLimit = `https://${'a'.repeat(AVATAR_URL_MAX_LENGTH - 'https://'.length)}`;
    const overLimit = `https://${'a'.repeat(AVATAR_URL_MAX_LENGTH - 'https://'.length + 1)}`;
    expect(atLimit.length).toBe(1024);
    expect(overLimit.length).toBe(1025);
    expect(validateUserForm('create', validCreateValues({ avatarUrl: atLimit }))).toEqual({});
    expect(validateUserForm('create', validCreateValues({ avatarUrl: overLimit }))).toEqual({
      avatarUrl: 'users.create.avatarUrlInvalid',
    });
  });

  it('reports multiple errors at once', () => {
    expect(
      validateUserForm('create', {
        accountName: '',
        password: '123',
        displayName: '',
        avatarUrl: 'ftp://x',
      }),
    ).toEqual({
      accountName: 'users.create.accountNameRequired',
      password: 'users.create.passwordTooShort',
      displayName: 'users.create.displayNameRequired',
      avatarUrl: 'users.create.avatarUrlInvalid',
    });
  });
});

describe('validateUserForm - edit mode', () => {
  it('returns no errors for valid values and ignores accountName/password', () => {
    expect(validateUserForm('edit', validEditValues())).toEqual({});
    expect(validateUserForm('edit', validEditValues({ displayName: '  New Name  ' }))).toEqual({});
  });

  it('uses edit-specific displayName keys', () => {
    expect(validateUserForm('edit', validEditValues({ displayName: '  ' }))).toEqual({
      displayName: 'users.edit.displayNameRequired',
    });
    expect(validateUserForm('edit', validEditValues({ displayName: 'a'.repeat(256) }))).toEqual({});
    expect(validateUserForm('edit', validEditValues({ displayName: 'a'.repeat(257) }))).toEqual({
      displayName: 'users.edit.displayNameTooLong',
    });
  });

  it('uses edit-specific avatarUrl key and allows clearing it', () => {
    expect(validateUserForm('edit', validEditValues({ avatarUrl: '' }))).toEqual({});
    expect(
      validateUserForm('edit', validEditValues({ avatarUrl: 'https://example.com/a.png' })),
    ).toEqual({});
    expect(validateUserForm('edit', validEditValues({ avatarUrl: 'not-a-url' }))).toEqual({
      avatarUrl: 'users.edit.avatarUrlInvalid',
    });
    expect(
      validateUserForm('edit', validEditValues({ avatarUrl: `https://${'a'.repeat(1020)}` })),
    ).toEqual({ avatarUrl: 'users.edit.avatarUrlInvalid' });
  });
});

describe('diffRoleSelection', () => {
  it('returns empty diff for identical selections regardless of order', () => {
    expect(diffRoleSelection(['a', 'b'], ['b', 'a'])).toEqual({ toAdd: [], toRemove: [] });
    expect(diffRoleSelection([], [])).toEqual({ toAdd: [], toRemove: [] });
  });

  it('computes added and removed role ids', () => {
    expect(diffRoleSelection(['a', 'b'], ['b', 'c', 'd'])).toEqual({
      toAdd: ['c', 'd'],
      toRemove: ['a'],
    });
  });

  it('handles adding to an empty original set', () => {
    expect(diffRoleSelection([], ['r1', 'r2'])).toEqual({
      toAdd: ['r1', 'r2'],
      toRemove: [],
    });
  });

  it('handles clearing all roles', () => {
    expect(diffRoleSelection(['r1', 'r2'], [])).toEqual({
      toAdd: [],
      toRemove: ['r1', 'r2'],
    });
  });

  it('deduplicates ids', () => {
    expect(diffRoleSelection(['a', 'a'], ['a', 'b', 'b'])).toEqual({
      toAdd: ['b'],
      toRemove: [],
    });
    expect(diffRoleSelection(['a', 'b', 'a'], [])).toEqual({
      toAdd: [],
      toRemove: ['a', 'b'],
    });
  });
});

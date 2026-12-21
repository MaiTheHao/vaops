import { normalizePermissionCodes, normalizeRoleSummaries } from './profile.mapper';

describe('profile mapper normalization', () => {
  it('normalizes role summaries from strings and objects, deduplicating by code', () => {
    const result = normalizeRoleSummaries([
      'ADMIN',
      { id: 'r-1', code: 'USER', description: 'Standard user' },
      'admin',
      '  ',
      { id: 'r-2', code: 'OPERATIONS', description: null },
    ]);

    expect(result.map((role) => role.code)).toEqual(['ADMIN', 'USER', 'OPERATIONS']);
    expect(result[0]).toEqual({ id: '', code: 'ADMIN' });
    expect(result[1].id).toBe('r-1');
  });

  it('returns an empty array for missing or invalid role input', () => {
    expect(normalizeRoleSummaries(null)).toEqual([]);
    expect(normalizeRoleSummaries(undefined)).toEqual([]);
  });

  it('normalizes permission codes from strings and objects', () => {
    expect(
      normalizePermissionCodes([
        'USER:READ',
        { code: 'ROLE:READ' },
        { resource: 'PERMISSION', action: 'UPDATE' },
        ' USER:READ ',
        { code: '   ' },
      ]),
    ).toEqual(['USER:READ', 'ROLE:READ', 'PERMISSION:UPDATE']);
  });

  it('returns empty permissions for missing input', () => {
    expect(normalizePermissionCodes(undefined)).toEqual([]);
    expect(normalizePermissionCodes(null)).toEqual([]);
  });
});

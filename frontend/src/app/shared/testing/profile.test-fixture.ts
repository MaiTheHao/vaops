import { UserProfile } from '../models/profile.model';

export const testProfile = (overrides: Partial<UserProfile> = {}): UserProfile => ({
  id: 'u-1',
  accountName: 'admin',
  displayName: 'Admin User',
  avatarUrl: null,
  active: true,
  roles: ['ADMIN'],
  permissions: ['PROFILE:READ', 'PROFILE:UPDATE'],
  lastLoginAt: null,
  createdAt: '2026-01-01T00:00:00Z',
  updatedAt: '2026-01-02T00:00:00Z',
  ...overrides,
});

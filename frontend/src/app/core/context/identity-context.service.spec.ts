import { TestBed } from '@angular/core/testing';
import { testProfile } from '../../shared/testing/profile.test-fixture';
import { IdentityContextService } from './identity-context.service';

describe('IdentityContextService', () => {
  let service: IdentityContextService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    service = TestBed.inject(IdentityContextService);
  });

  it('denies every permission when there is no profile', () => {
    expect(service.isAuthenticated()).toBe(false);
    expect(service.can('USER:READ')).toBe(false);
  });

  it('checks explicit permissions from the profile', () => {
    service.setProfile(testProfile({ permissions: ['PROFILE:READ', 'USER:READ'] }));

    expect(service.can('PROFILE:READ')).toBe(true);
    expect(service.can('user:read')).toBe(true);
    expect(service.can('USER:DELETE')).toBe(false);
    expect(service.can(['USER:DELETE', 'PROFILE:READ'], 'any')).toBe(true);
    expect(service.can(['USER:DELETE', 'PROFILE:READ'], 'all')).toBe(false);
  });

  it('honours resource wildcard and global wildcard grants', () => {
    service.setProfile(testProfile({ permissions: ['USER:*'] }));
    expect(service.can('USER:DELETE')).toBe(true);
    expect(service.can('ROLE:READ')).toBe(false);

    service.setProfile(testProfile({ permissions: ['*'] }));
    expect(service.can('ANYTHING')).toBe(true);
  });

  it('grants everything to SUPER_ADMIN regardless of permission list', () => {
    service.setProfile(testProfile({ roles: ['SUPER_ADMIN'], permissions: [] }));
    expect(service.isSuperAdmin()).toBe(true);
    expect(service.can('USER:DELETE')).toBe(true);
  });

  it('falls back to optimistic visibility only when permissions are absent', () => {
    service.setProfile(testProfile({ permissions: undefined }));
    expect(service.permissions()).toBeNull();
    expect(service.can('USER:READ')).toBe(true);

    service.setProfile(testProfile({ permissions: [] }));
    expect(service.can('USER:READ')).toBe(false);
  });

  it('normalizes profile-derived computed values', () => {
    service.setProfile(
      testProfile({
        displayName: '  Jane Doe  ',
        roles: ['USER', 'ADMIN'],
        permissions: ['ROLE:READ', 'USER:READ'],
      }),
    );

    expect(service.displayName()).toBe('Jane Doe');
    expect(service.accountName()).toBe('admin');
    expect(service.active()).toBe(true);
    expect(service.primaryRole()?.code).toBe('ADMIN');
    expect(service.roleCodes()).toEqual(['USER', 'ADMIN']);
    expect(service.permissions()).toEqual(['ROLE:READ', 'USER:READ']);
  });

  it('falls back to account name when displayName is blank', () => {
    service.setProfile(testProfile({ displayName: '   ' }));
    expect(service.displayName()).toBe('admin');
    expect(service.primaryRole()?.code).toBe('ADMIN');
  });

  it('checks roles case-insensitively', () => {
    service.setProfile(testProfile({ roles: ['ADMIN', 'OPERATIONS'] }));

    expect(service.hasRole('admin')).toBe(true);
    expect(service.hasRole('  Operations ')).toBe(true);
    expect(service.hasRole('SUPER_ADMIN')).toBe(false);
  });

  it('sets and clears the profile state including lastSyncedAt', () => {
    service.setProfile(testProfile({ id: 'u-1' }));

    expect(service.userProfile()?.id).toBe('u-1');
    expect(service.lastSyncedAt()).not.toBeNull();

    service.clearProfile();

    expect(service.userProfile()).toBeNull();
    expect(service.lastSyncedAt()).toBeNull();
  });
});

import { TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { firstValueFrom, of, Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthApiService } from '../api/auth.api.service';
import { ProfileApiService } from '../api/profile.api.service';
import { IdentityContextService } from '../context/identity-context.service';
import { DomainErrorPresenter } from '../error/domain-error-presenter.service';
import { ApiErrorMapper } from '../mappers/api-error.mapper';
import { LanguageService } from './language.service';
import { ToastService } from '../../shared/components/toast/toast.service';
import { testProfile } from '../../shared/testing/profile.test-fixture';
import { ErrorActionType } from '../../shared/models/domain-error.model';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  let service: AuthService;
  let identity: IdentityContextService;
  let authApi: {
    login: ReturnType<typeof vi.fn>;
    register: ReturnType<typeof vi.fn>;
    logout: ReturnType<typeof vi.fn>;
    refresh: ReturnType<typeof vi.fn>;
  };
  let profileApi: { getMyProfile: ReturnType<typeof vi.fn> };
  let router: { navigateByUrl: ReturnType<typeof vi.fn> };
  let toast: { show: ReturnType<typeof vi.fn> };
  let errorPresenter: { present: ReturnType<typeof vi.fn> };
  let language: { translate: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    authApi = {
      login: vi.fn(() => of(void 0)),
      register: vi.fn(() => of(void 0)),
      logout: vi.fn(() => of(void 0)),
      refresh: vi.fn(() => of(void 0)),
    };
    profileApi = { getMyProfile: vi.fn() };
    router = { navigateByUrl: vi.fn(() => Promise.resolve(true)) };
    toast = { show: vi.fn() };
    errorPresenter = { present: vi.fn() };
    language = { translate: vi.fn((key: string) => key) };

    TestBed.configureTestingModule({
      providers: [
        { provide: AuthApiService, useValue: authApi },
        { provide: ProfileApiService, useValue: profileApi },
        { provide: Router, useValue: router },
        { provide: ToastService, useValue: toast },
        { provide: DomainErrorPresenter, useValue: errorPresenter },
        { provide: ApiErrorMapper, useValue: { fromHttpError: vi.fn() } },
        { provide: LanguageService, useValue: language },
      ],
    });

    identity = TestBed.inject(IdentityContextService);
    service = TestBed.inject(AuthService);
  });

  it('restores a session from the profile endpoint', async () => {
    profileApi.getMyProfile.mockReturnValue(of(testProfile({ id: 'restored' })));

    await expect(service.restoreSession()).resolves.toBe(true);
    expect(identity.userProfile()?.id).toBe('restored');
    expect(identity.lastSyncedAt()).not.toBeNull();
    expect(profileApi.getMyProfile).toHaveBeenCalledWith({ silent: true });
  });

  it('clears state when the session cannot be restored', async () => {
    identity.setProfile(testProfile());
    profileApi.getMyProfile.mockReturnValue(throwError(() => new Error('unauthorized')));

    await expect(service.restoreSession()).resolves.toBe(false);
    expect(identity.userProfile()).toBeNull();
    expect(identity.lastSyncedAt()).toBeNull();
  });

  it('fetches the profile once and stores it in the identity context', () => {
    profileApi.getMyProfile.mockReturnValue(of(testProfile({ id: 'synced' })));

    let profileId: string | undefined;
    service
      .fetchProfileOnce({ silent: false })
      .subscribe((profile) => (profileId = profile.id));

    expect(profileApi.getMyProfile).toHaveBeenCalledWith({ silent: false });
    expect(profileId).toBe('synced');
    expect(identity.userProfile()?.id).toBe('synced');
  });

  it('logs out, clears the profile, notifies and navigates to /auth', () => {
    identity.setProfile(testProfile());

    service.logout();

    expect(identity.userProfile()).toBeNull();
    expect(toast.show).toHaveBeenCalledWith('shell.logoutSuccess', { severity: 'info' });
    expect(router.navigateByUrl).toHaveBeenCalledWith('/auth');
  });

  it('supports silent logout without a toast', () => {
    identity.setProfile(testProfile());

    service.logout({ silent: true });

    expect(identity.userProfile()).toBeNull();
    expect(toast.show).not.toHaveBeenCalled();
    expect(router.navigateByUrl).toHaveBeenCalledWith('/auth');
  });

  it('clears the profile even when the logout request fails', () => {
    identity.setProfile(testProfile());
    authApi.logout.mockReturnValue(throwError(() => new Error('network')));

    service.logout();

    expect(identity.userProfile()).toBeNull();
    expect(router.navigateByUrl).toHaveBeenCalledWith('/auth');
  });

  it('logs in, loads the profile, resets the redirect flag and navigates home', () => {
    profileApi.getMyProfile.mockReturnValue(of(testProfile({ id: 'logged-in' })));
    service.markRedirectEmitted();

    service.login('jane', 'P@ssw0rd123');

    expect(authApi.login).toHaveBeenCalledWith({ accountName: 'jane', password: 'P@ssw0rd123' });
    expect(identity.userProfile()?.id).toBe('logged-in');
    expect(service.loading()).toBe(false);
    expect(service.isRedirectEmitted()).toBe(false);
    expect(router.navigateByUrl).toHaveBeenCalledWith('/home');
  });

  it('returns to a safe returnUrl after login and rejects unsafe targets', () => {
    profileApi.getMyProfile.mockReturnValue(of(testProfile()));

    service.login('jane', 'P@ssw0rd123', '/profile');
    expect(router.navigateByUrl).toHaveBeenLastCalledWith('/profile');

    service.login('jane', 'P@ssw0rd123', '//evil.example');
    expect(router.navigateByUrl).toHaveBeenLastCalledWith('/home');

    service.login('jane', 'P@ssw0rd123', '/auth?returnUrl=/profile');
    expect(router.navigateByUrl).toHaveBeenLastCalledWith('/home');
  });

  it('presents an error dialog when login fails', () => {
    authApi.login.mockReturnValue(throwError(() => new Error('invalid')));

    service.login('jane', 'wrong');

    expect(service.loading()).toBe(false);
    expect(errorPresenter.present).toHaveBeenCalledWith(
      expect.objectContaining({
        actionType: ErrorActionType.DIALOG,
        title: 'auth.dialog.loginError',
      }),
    );
    expect(router.navigateByUrl).not.toHaveBeenCalled();
  });

  it('registers an account, toasts and invokes the success callback', () => {
    const onSuccess = vi.fn();

    service.register('jane', 'P@ssw0rd123', 'Jane Doe', '', onSuccess);

    expect(authApi.register).toHaveBeenCalledWith({
      accountName: 'jane',
      password: 'P@ssw0rd123',
      displayName: 'Jane Doe',
      avatarUrl: undefined,
    });
    expect(toast.show).toHaveBeenCalledWith('auth.dialog.registerSuccess', { severity: 'info' });
    expect(onSuccess).toHaveBeenCalled();
    expect(service.loading()).toBe(false);
  });

  it('shares the in-flight token refresh and resets the redirect flag', async () => {
    const refresh$ = new Subject<void>();
    authApi.refresh.mockReturnValue(refresh$);
    service.markRedirectEmitted();

    const first = service.refreshToken();
    const second = service.refreshToken();
    expect(first).toBe(second);
    expect(authApi.refresh).toHaveBeenCalledTimes(1);
    expect(service.isRedirectEmitted()).toBe(true);

    const result = firstValueFrom(first);
    refresh$.next();
    refresh$.complete();
    await expect(result).resolves.toBeUndefined();
    expect(service.isRedirectEmitted()).toBe(false);

    authApi.refresh.mockReturnValue(of(void 0));
    const third = service.refreshToken();
    expect(third).not.toBe(first);
    expect(authApi.refresh).toHaveBeenCalledTimes(2);
  });
});

import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, UrlTree } from '@angular/router';
import { firstValueFrom, Observable, of } from 'rxjs';
import { vi } from 'vitest';
import { IdentityContextService } from '../context/identity-context.service';
import { AuthService } from '../services/auth.service';
import { LanguageService } from '../services/language.service';
import { ToastService } from '../../shared/components/toast/toast.service';
import { authGuard } from './auth.guard';
import { guestGuard } from './guest.guard';
import { permissionGuard } from './permission.guard';

describe('route guards', () => {
  let identity: {
    isAuthenticated: ReturnType<typeof vi.fn>;
    can: ReturnType<typeof vi.fn>;
  };
  let auth: { restoreSession: ReturnType<typeof vi.fn> };
  let toast: { show: ReturnType<typeof vi.fn> };
  let router: Router;

  beforeEach(() => {
    identity = {
      isAuthenticated: vi.fn(() => false),
      can: vi.fn(() => false),
    };
    auth = {
      restoreSession: vi.fn(async () => false),
    };
    toast = { show: vi.fn() };

    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: IdentityContextService, useValue: identity },
        { provide: AuthService, useValue: auth },
        { provide: ToastService, useValue: toast },
        { provide: LanguageService, useValue: { translate: (key: string) => key } },
      ],
    });
    router = TestBed.inject(Router);
  });

  const run = <T>(guard: () => T): T => TestBed.runInInjectionContext(guard);

  it('authGuard allows an authenticated user', () => {
    identity.isAuthenticated.mockReturnValue(true);
    expect(run(() => authGuard({} as never, {} as never))).toBe(true);
  });

  it('authGuard restores a valid session and allows access', async () => {
    auth.restoreSession.mockResolvedValue(true);
    const result = run(() => authGuard({} as never, {} as never));
    await expect(firstValueFrom(result as Observable<boolean | UrlTree>)).resolves.toBe(true);
  });

  it('authGuard redirects unauthenticated users to /auth', async () => {
    const result = run(() => authGuard({} as never, {} as never)) as Observable<boolean | UrlTree>;
    const resolved = await firstValueFrom(result);
    expect(resolved instanceof UrlTree).toBe(true);
    expect(router.serializeUrl(resolved as UrlTree)).toBe('/auth');
  });

  it('guestGuard sends authenticated users to /home', () => {
    identity.isAuthenticated.mockReturnValue(true);
    const result = run(() => guestGuard({} as never, {} as never));
    expect(result instanceof UrlTree).toBe(true);
    expect(router.serializeUrl(result as UrlTree)).toBe('/home');
  });

  it('guestGuard allows guests on /auth', () => {
    expect(run(() => guestGuard({} as never, {} as never))).toBe(true);
  });

  it('permissionGuard allows users with the required permission', () => {
    identity.can.mockReturnValue(true);
    const guard = permissionGuard('USER:READ');
    expect(run(() => guard({} as never, {} as never))).toBe(true);
    expect(identity.can).toHaveBeenCalledWith('USER:READ');
  });

  it('permissionGuard redirects to /home with a toast when denied', () => {
    identity.can.mockReturnValue(false);
    const guard = permissionGuard('USER:READ');
    const result = run(() => guard({} as never, {} as never));
    expect(result instanceof UrlTree).toBe(true);
    expect(router.serializeUrl(result as UrlTree)).toBe('/home');
    expect(toast.show).toHaveBeenCalledWith('common.accessDenied', { severity: 'warning' });
  });

  it('keeps observable-based guards composable', () => {
    auth.restoreSession.mockResolvedValue(false);
    const result = run(() => authGuard({} as never, {} as never));
    expect(typeof (result as Observable<unknown>).subscribe).toBe('function');
    expect(of(true)).toBeTruthy();
  });
});

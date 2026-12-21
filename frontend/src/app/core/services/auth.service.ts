import { inject, Injectable, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, firstValueFrom, tap } from 'rxjs';
import { finalize, shareReplay, switchMap } from 'rxjs/operators';
import { AuthApiService } from '../api/auth.api.service';
import { ProfileApiService } from '../api/profile.api.service';
import { IdentityContextService } from '../context/identity-context.service';
import { LanguageService } from './language.service';
import { DomainErrorPresenter } from '../error/domain-error-presenter.service';
import { ApiErrorMapper } from '../mappers/api-error.mapper';
import { ErrorCode } from '../constants/error-code';
import { TranslateKey } from '../constants/translate-key.const';
import {
  DomainError,
  ErrorActionType,
  ErrorSeverity,
} from '../../shared/models/domain-error.model';
import { UserProfile } from '../../shared/models/profile.model';
import { ToastService } from '../../shared/components/toast/toast.service';

@Injectable({
  providedIn: 'root',
})
export class AuthService {
  readonly loading = signal(false);

  private readonly authApi = inject(AuthApiService);
  private readonly profileApi = inject(ProfileApiService);
  private readonly identityContext = inject(IdentityContextService);
  private readonly router = inject(Router);
  private readonly toast = inject(ToastService);
  private readonly language = inject(LanguageService);
  private readonly errorPresenter = inject(DomainErrorPresenter);
  private readonly apiErrorMapper = inject(ApiErrorMapper);

  private refreshInFlight$: Observable<void> | null = null;
  private redirectEmitted = false;

  refreshToken(): Observable<void> {
    if (!this.refreshInFlight$) {
      this.refreshInFlight$ = this.authApi.refresh().pipe(
        tap(() => this.resetRedirectFlag()),
        shareReplay({ bufferSize: 1, refCount: false }),
        finalize(() => {
          this.refreshInFlight$ = null;
        }),
      );
    }

    return this.refreshInFlight$;
  }

  isRedirectEmitted(): boolean {
    return this.redirectEmitted;
  }

  markRedirectEmitted(): void {
    this.redirectEmitted = true;
  }

  resetRedirectFlag(): void {
    this.redirectEmitted = false;
  }

  async restoreSession(): Promise<boolean> {
    try {
      const profile = await firstValueFrom(this.profileApi.getMyProfile({ silent: true }));
      this.identityContext.setProfile(profile);
      return true;
    } catch {
      this.identityContext.clearProfile();
      return false;
    }
  }

  fetchProfileOnce(options?: { silent?: boolean }): Observable<UserProfile> {
    return this.profileApi
      .getMyProfile(options)
      .pipe(tap((profile) => this.identityContext.setProfile(profile)));
  }

  login(accountName: string, password: string, returnUrl: string | null = null): void {
    this.loading.set(true);
    this.authApi
      .login({ accountName, password })
      .pipe(
        switchMap(() => this.fetchProfileOnce({ silent: true })),
        finalize(() => this.loading.set(false)),
      )
      .subscribe({
        next: () => {
          this.resetRedirectFlag();
          void this.router.navigateByUrl(this.resolvePostLoginUrl(returnUrl));
        },
        error: (error: unknown) => {
          this.presentAuthError(
            error,
            ErrorCode.AUTHENTICATION_FAILED,
            TranslateKey.auth.dialog.loginError,
            TranslateKey.auth.dialog.loginFailedMessage,
          );
        },
      });
  }

  register(
    accountName: string,
    password: string,
    displayName: string,
    avatarUrl?: string,
    onSuccess?: () => void,
  ): void {
    this.loading.set(true);
    this.authApi
      .register({
        accountName,
        password,
        displayName,
        avatarUrl: avatarUrl || undefined,
      })
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: () => {
          this.toast.show(this.language.translate(TranslateKey.auth.dialog.registerSuccess), {
            severity: 'info',
          });
          onSuccess?.();
        },
        error: (error: unknown) => {
          this.presentAuthError(
            error,
            ErrorCode.VALIDATION_FAILED,
            TranslateKey.auth.dialog.registerError,
            TranslateKey.auth.dialog.registerFailedMessage,
          );
        },
      });
  }

  logout(options: { silent?: boolean } = {}): void {
    this.authApi
      .logout()
      .subscribe({
        next: () => undefined,
        error: () => undefined,
      })
      .add(() => {
        this.identityContext.clearProfile();
        if (!options.silent) {
          this.toast.show(this.language.translate(TranslateKey.shell.logoutSuccess), {
            severity: 'info',
          });
        }
        void this.router.navigateByUrl('/auth');
      });
  }

  private resolvePostLoginUrl(returnUrl: string | null): string {
    if (
      returnUrl &&
      returnUrl.startsWith('/') &&
      !returnUrl.startsWith('//') &&
      !returnUrl.startsWith('/auth')
    ) {
      return returnUrl;
    }
    return '/home';
  }

  private presentAuthError(
    error: unknown,
    fallbackCode: ErrorCode,
    titleKey: TranslateKey,
    fallbackMessageKey: TranslateKey,
  ): void {
    const base: DomainError =
      error instanceof HttpErrorResponse
        ? this.apiErrorMapper.fromHttpError(error)
        : {
            code: fallbackCode,
            httpStatus: 0,
            severity: ErrorSeverity.ERROR,
            actionType: ErrorActionType.DIALOG,
            retryable: false,
            requestId: `CLIENT-${Date.now()}`,
            originalError: error instanceof Error ? error : new Error(String(error)),
          };

    this.errorPresenter.present({
      ...base,
      actionType: ErrorActionType.DIALOG,
      severity: ErrorSeverity.ERROR,
      title: this.language.translate(titleKey),
      message: base.message ?? this.language.translate(fallbackMessageKey),
    });
  }
}

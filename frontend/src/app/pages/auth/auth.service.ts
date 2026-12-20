import { inject, Injectable, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { finalize } from 'rxjs/operators';
import { AuthApiService } from '../../core/api/auth.api.service';
import { IdentityContextService } from '../../core/context/identity-context.service';
import { DomainErrorPresenter } from '../../core/error/domain-error-presenter.service';
import { ApiErrorMapper } from '../../core/mappers/api-error.mapper';
import { ErrorCode } from '../../core/constants/error-code';
import {
  DomainError,
  ErrorActionType,
  ErrorSeverity,
} from '../../shared/models/domain-error.model';
import { LanguageService } from '../../core/services/language.service';
import { ToastService } from '../../shared/components/toast/toast.service';
import { TranslateKey, TranslateKeyType } from '../../core/constants/translate-key.const';

@Injectable()
export class AuthService {
  readonly loading = signal(false);
  private readonly authApi = inject(AuthApiService);
  private readonly identityContext = inject(IdentityContextService);
  private readonly errorPresenter = inject(DomainErrorPresenter);
  private readonly apiErrorMapper = inject(ApiErrorMapper);
  private readonly languageService = inject(LanguageService);
  private readonly toastService = inject(ToastService);

  login(accountName: string, password: string): void {
    this.loading.set(true);
    this.authApi
      .login({ accountName, password })
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: () => {
          this.identityContext.fetchProfile();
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
          this.toastService.show(
            this.languageService.translate(TranslateKey.auth.dialog.registerSuccess),
            { severity: 'info' },
          );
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

  logout(): void {
    this.loading.set(true);
    this.authApi
      .logout()
      .pipe(
        finalize(() => {
          this.loading.set(false);
          this.identityContext.clearProfile();
        }),
      )
      .subscribe();
  }

  private presentAuthError(
    error: unknown,
    fallbackCode: ErrorCode,
    titleKey: TranslateKeyType,
    fallbackMessageKey: TranslateKeyType,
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
      title: this.languageService.translate(titleKey),
      message: base.message ?? this.languageService.translate(fallbackMessageKey),
    });
  }
}

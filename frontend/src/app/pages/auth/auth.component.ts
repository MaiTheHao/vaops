import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { LucideUser, LucideIdCard, LucideLink, LucideLock } from '@lucide/angular';

import { IdentityContextService } from '../../core/context/identity-context.service';
import { AuthService } from '../../core/services/auth.service';
import { DomainErrorPresenter } from '../../core/error/domain-error-presenter.service';
import { LanguageService } from '../../core/services/language.service';
import { InputFactoryService } from '../../shared/components/input/input.factory';
import { ButtonFactoryService } from '../../shared/components/submit-button/submit-button.factory';

import { InputComponent } from '../../shared/components/input/input.component';
import { PasswordInputComponent } from '../../shared/components/password-input/password-input.component';
import { SubmitButtonComponent } from '../../shared/components/submit-button/submit-button.component';

import { ErrorCode } from '../../core/constants/error-code';
import { TranslateKey } from '../../core/constants/translate-key.const';
import { ErrorActionType, ErrorSeverity } from '../../shared/models/domain-error.model';

@Component({
  selector: 'app-auth',
  imports: [
    FormsModule,
    TranslatePipe,
    InputComponent,
    PasswordInputComponent,
    SubmitButtonComponent,
  ],
  templateUrl: './auth.component.html',
})
export class AuthComponent {
  readonly authService = inject(AuthService);
  readonly langService = inject(LanguageService);
  readonly inputFactory = inject(InputFactoryService);
  readonly buttonFactory = inject(ButtonFactoryService);
  readonly authContext = inject(IdentityContextService);
  private readonly route = inject(ActivatedRoute);
  private readonly errorPresenter = inject(DomainErrorPresenter);

  readonly mode = signal<'login' | 'register'>('login');
  readonly accountName = signal('');
  readonly password = signal('');
  readonly displayName = signal('');
  readonly avatarUrl = signal('');
  readonly confirmPassword = signal('');
  readonly userProfile = this.authContext.userProfile;

  readonly lastSyncedTime = computed(() => {
    const syncedAt = this.authContext.lastSyncedAt();
    return syncedAt ? syncedAt.toLocaleTimeString() : null;
  });

  readonly accountNameCfg = computed(() => {
    this.langService.currentLang();
    return this.inputFactory.createTextConfig(
      { component: LucideUser, position: 'left', cssClass: 'size-5' },
      {
        label: this.langService.translate(TranslateKey.auth.label.accountName),
        placeholder: this.langService.translate(TranslateKey.auth.placeholder.accountName),
        required: true,
      },
    );
  });

  readonly displayNameCfg = computed(() => {
    this.langService.currentLang();
    return this.inputFactory.createTextConfig(
      { component: LucideIdCard, position: 'left', cssClass: 'size-5' },
      {
        label: this.langService.translate(TranslateKey.auth.label.displayName),
        placeholder: this.langService.translate(TranslateKey.auth.placeholder.displayName),
        required: true,
      },
    );
  });

  readonly passwordCfg = computed(() => {
    this.langService.currentLang();
    return this.inputFactory.createPasswordConfig(
      { component: LucideLock, position: 'left', cssClass: 'size-5' },
      { label: this.langService.translate(TranslateKey.auth.label.password), required: true },
    );
  });

  readonly confirmPasswordCfg = computed(() => {
    this.langService.currentLang();
    return this.inputFactory.createPasswordConfig(
      { component: LucideLock, position: 'left', cssClass: 'size-5' },
      {
        label: this.langService.translate(TranslateKey.auth.label.confirmPassword),
        required: true,
      },
    );
  });

  readonly avatarUrlCfg = computed(() => {
    this.langService.currentLang();
    return this.inputFactory.createUrlConfig(
      { component: LucideLink, position: 'left', cssClass: 'size-5' },
      {
        label: this.langService.translate(TranslateKey.auth.label.avatarUrl),
        placeholder: 'https://example.com/avatar.png',
        css: { container: 'flex flex-col gap-2 col-span-full' },
      },
    );
  });

  readonly submitLabel = computed(() => {
    this.langService.currentLang();
    return this.mode() === 'login'
      ? this.langService.translate(TranslateKey.auth.btn.loginSubmit)
      : this.langService.translate(TranslateKey.auth.btn.registerSubmit);
  });

  toggleMode() {
    this.mode.update((m) => (m === 'login' ? 'register' : 'login'));
    this.password.set('');
    this.confirmPassword.set('');
  }

  onSubmit() {
    const account = this.accountName().trim();
    const pwd = this.password();

    if (this.mode() === 'login') {
      if (!account || !pwd) {
        this.presentValidationError(
          TranslateKey.auth.dialog.loginError,
          TranslateKey.auth.dialog.loginRequiredMessage,
        );
        return;
      }

      this.authService.login(
        account,
        pwd,
        this.route.snapshot.queryParamMap.get('returnUrl'),
      );
      return;
    }

    const displayName = this.displayName().trim();
    const confirmPwd = this.confirmPassword();

    if (!account || !displayName || !pwd || !confirmPwd) {
      this.presentValidationError(
        TranslateKey.auth.dialog.registerError,
        TranslateKey.auth.dialog.registerRequiredMessage,
      );
      return;
    }

    if (pwd.length < 8) {
      this.presentValidationError(
        TranslateKey.auth.dialog.registerError,
        TranslateKey.auth.dialog.passwordTooShort,
      );
      return;
    }

    if (pwd.length > 256) {
      this.presentValidationError(
        TranslateKey.auth.dialog.registerError,
        TranslateKey.auth.dialog.passwordTooLong,
      );
      return;
    }

    if (pwd !== confirmPwd) {
      this.presentValidationError(
        TranslateKey.auth.dialog.registerError,
        TranslateKey.auth.dialog.passwordMismatch,
      );
      return;
    }

    this.authService.register(account, pwd, displayName, this.avatarUrl().trim() || undefined, () =>
      this.handleRegisterSuccess(),
    );
  }

  private presentValidationError(titleKey: TranslateKey, messageKey: TranslateKey): void {
    this.errorPresenter.present({
      code: ErrorCode.VALIDATION_FAILED,
      title: this.langService.translate(titleKey),
      message: this.langService.translate(messageKey),
      httpStatus: 400,
      severity: ErrorSeverity.WARNING,
      actionType: ErrorActionType.DIALOG,
      retryable: false,
      requestId: `CLIENT-${Date.now()}`,
    });
  }

  private handleRegisterSuccess(): void {
    this.mode.set('login');
    this.password.set('');
    this.confirmPassword.set('');
    this.displayName.set('');
    this.avatarUrl.set('');
  }

  logout() {
    this.authService.logout({ silent: true });
    this.accountName.set('');
    this.password.set('');
    this.confirmPassword.set('');
    this.displayName.set('');
    this.avatarUrl.set('');
  }
}

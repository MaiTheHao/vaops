import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize, from } from 'rxjs';
import {
  LucideActivity,
  LucideCheck,
  LucideCircle,
  LucideClock,
  LucideCopy,
  LucideEye,
  LucideEyeOff,
  LucideHistory,
  LucideKeyRound,
  LucideLoaderCircle,
  LucideLock,
  LucideRefreshCw,
  LucideShieldAlert,
  LucideShieldCheck,
  LucideTrash2,
} from '@lucide/angular';
import { ProfileApiService } from '../../core/api/profile.api.service';
import { IdentityContextService } from '../../core/context/identity-context.service';
import { AuthService } from '../../core/services/auth.service';
import { LanguageService } from '../../core/services/language.service';
import { AvatarComponent } from '../../shared/components/ui/avatar.component';
import { PageHeaderComponent } from '../../shared/components/ui/page-header.component';
import { DialogFactoryService } from '../../shared/components/dialogs/dialog-factory.service';
import { ToastService } from '../../shared/components/toast/toast.service';
import { AppDatePipe } from '../../shared/pipes/date-time.pipe';
import {
  roleBadgeClass as sharedRoleBadgeClass,
  statusDotClass as sharedStatusDotClass,
  statusPillClass as sharedStatusPillClass,
} from '../../shared/utils/badge.util';
import {
  passwordStrength as scorePassword,
  validatePasswordForm,
  validateProfileForm,
} from './profile.validation';

interface PasswordChecklistItem {
  key: 'length' | 'case' | 'number' | 'symbol';
  met: boolean;
}

const DISPLAY_NAME_ERROR_PRIORITY = [
  'profile.edit.displayNameRequired',
  'profile.edit.displayNameTooLong',
] as const;

const AVATAR_URL_ERROR_PRIORITY = [
  'profile.edit.avatarUrlTooLong',
  'profile.edit.avatarUrlInvalid',
] as const;

const NEW_PASSWORD_ERROR_PRIORITY = [
  'profile.password.newRequired',
  'profile.password.newTooShort',
  'profile.password.newTooLong',
  'profile.password.newSameAsOld',
] as const;

const CONFIRM_PASSWORD_ERROR_PRIORITY = [
  'profile.password.confirmRequired',
  'profile.password.confirmMismatch',
] as const;

@Component({
  selector: 'app-profile',
  standalone: true,
  imports: [
    FormsModule,
    TranslatePipe,
    AppDatePipe,
    PageHeaderComponent,
    AvatarComponent,
    LucideActivity,
    LucideCheck,
    LucideCircle,
    LucideClock,
    LucideCopy,
    LucideEye,
    LucideEyeOff,
    LucideHistory,
    LucideKeyRound,
    LucideLoaderCircle,
    LucideLock,
    LucideRefreshCw,
    LucideShieldAlert,
    LucideShieldCheck,
    LucideTrash2,
  ],
  templateUrl: './profile.component.html',
})
export class ProfileComponent {
  protected readonly language = inject(LanguageService);
  private readonly identity = inject(IdentityContextService);
  private readonly auth = inject(AuthService);
  private readonly profileApi = inject(ProfileApiService);
  private readonly toast = inject(ToastService);
  private readonly dialogFactory = inject(DialogFactoryService);
  private readonly destroyRef = inject(DestroyRef);

  // -------------------------------------------------------------------------
  // Identity / profile data
  // -------------------------------------------------------------------------
  protected readonly profile = computed(() => this.identity.userProfile());
  protected readonly roles = computed(() => this.identity.roles());
  protected readonly active = computed(() => this.identity.active());
  protected readonly permissionCount = computed(() => this.identity.permissions()?.length ?? 0);

  protected readonly displayNameValue = computed(() => this.profile()?.displayName?.trim() ?? '');
  protected readonly accountNameValue = computed(() => this.profile()?.accountName ?? '');
  protected readonly avatarName = computed(
    () => this.displayNameValue() || this.accountNameValue(),
  );

  protected readonly restoring = signal(false);
  protected readonly loadFailed = signal(false);
  protected readonly refreshing = signal(false);

  // -------------------------------------------------------------------------
  // Edit profile form
  // -------------------------------------------------------------------------
  protected readonly displayName = signal('');
  protected readonly avatarUrl = signal('');
  private readonly savedDisplayName = signal('');
  private readonly savedAvatarUrl = signal('');
  protected readonly touchedDisplayName = signal(false);
  protected readonly touchedAvatarUrl = signal(false);
  protected readonly profileSubmitted = signal(false);
  protected readonly saving = signal(false);

  protected readonly dirty = computed(
    () =>
      this.displayName().trim() !== this.savedDisplayName() ||
      this.avatarUrl().trim() !== this.savedAvatarUrl(),
  );

  private readonly profileErrors = computed(() =>
    validateProfileForm({
      displayName: this.displayName(),
      avatarUrl: this.avatarUrl(),
    }),
  );

  protected readonly displayNameError = computed<string | null>(() => {
    if (!this.touchedDisplayName() && !this.profileSubmitted()) return null;
    const errors = this.profileErrors();
    return DISPLAY_NAME_ERROR_PRIORITY.find((key) => errors.includes(key)) ?? null;
  });

  protected readonly avatarUrlError = computed<string | null>(() => {
    if (!this.touchedAvatarUrl() && !this.profileSubmitted()) return null;
    const errors = this.profileErrors();
    return AVATAR_URL_ERROR_PRIORITY.find((key) => errors.includes(key)) ?? null;
  });

  protected readonly showDisplayNameError = computed(() => this.displayNameError() !== null);
  protected readonly showAvatarUrlError = computed(() => this.avatarUrlError() !== null);

  protected readonly previewDisplayName = computed(
    () => this.displayName().trim() || this.displayNameValue() || this.accountNameValue(),
  );
  protected readonly previewAvatarUrl = computed(() => this.avatarUrl().trim() || null);

  // -------------------------------------------------------------------------
  // Change password form
  // -------------------------------------------------------------------------
  protected readonly oldPassword = signal('');
  protected readonly newPassword = signal('');
  protected readonly confirmPassword = signal('');
  protected readonly touchedOldPassword = signal(false);
  protected readonly touchedNewPassword = signal(false);
  protected readonly touchedConfirmPassword = signal(false);
  protected readonly passwordSubmitted = signal(false);
  protected readonly showOld = signal(false);
  protected readonly showNew = signal(false);
  protected readonly showConfirm = signal(false);
  protected readonly submittingPassword = signal(false);

  private readonly passwordErrors = computed(() =>
    validatePasswordForm({
      oldPassword: this.oldPassword(),
      newPassword: this.newPassword(),
      confirmPassword: this.confirmPassword(),
    }),
  );

  protected readonly oldPasswordError = computed<string | null>(() => {
    if (!this.touchedOldPassword() && !this.passwordSubmitted()) return null;
    return this.passwordErrors().includes('profile.password.oldRequired')
      ? 'profile.password.oldRequired'
      : null;
  });

  protected readonly newPasswordError = computed<string | null>(() => {
    if (!this.touchedNewPassword() && !this.passwordSubmitted()) return null;
    const errors = this.passwordErrors();
    return NEW_PASSWORD_ERROR_PRIORITY.find((key) => errors.includes(key)) ?? null;
  });

  protected readonly confirmPasswordError = computed<string | null>(() => {
    if (!this.touchedConfirmPassword() && !this.passwordSubmitted()) return null;
    const errors = this.passwordErrors();
    return CONFIRM_PASSWORD_ERROR_PRIORITY.find((key) => errors.includes(key)) ?? null;
  });

  protected readonly showOldPasswordError = computed(() => this.oldPasswordError() !== null);
  protected readonly showNewPasswordError = computed(() => this.newPasswordError() !== null);
  protected readonly showConfirmPasswordError = computed(() => this.confirmPasswordError() !== null);

  protected readonly passwordStrength = computed(() => scorePassword(this.newPassword()));

  protected readonly strengthLabelKey = computed(() => {
    const score = this.passwordStrength();
    if (score <= 1) return 'profile.password.strength.weak';
    if (score === 2) return 'profile.password.strength.fair';
    if (score === 3) return 'profile.password.strength.good';
    return 'profile.password.strength.strong';
  });

  protected readonly strengthBarClass = computed(() => {
    const score = this.passwordStrength();
    if (score <= 1) return 'bg-error';
    if (score === 2) return 'bg-amber-500';
    if (score === 3) return 'bg-sky-500';
    return 'bg-emerald-600';
  });

  protected readonly strengthLabelClass = computed(() => {
    const score = this.passwordStrength();
    if (score <= 1) return 'text-error';
    if (score === 2) return 'text-amber-600';
    if (score === 3) return 'text-sky-600';
    return 'text-emerald-600';
  });

  protected readonly strengthSegments = computed<boolean[]>(() => {
    const score = this.passwordStrength();
    return [score >= 1, score >= 2, score >= 3, score >= 4];
  });

  protected readonly passwordChecklist = computed<PasswordChecklistItem[]>(() => {
    const password = this.newPassword();
    return [
      { key: 'length', met: password.length >= 8 },
      { key: 'case', met: /[a-z]/.test(password) && /[A-Z]/.test(password) },
      { key: 'number', met: /\d/.test(password) },
      { key: 'symbol', met: /[^A-Za-z0-9]/.test(password) },
    ];
  });

  // -------------------------------------------------------------------------
  // Danger zone
  // -------------------------------------------------------------------------
  protected readonly deleting = signal(false);

  constructor() {
    if (this.identity.userProfile()) {
      this.syncFormFromProfile();
    } else {
      this.loadProfile();
    }
  }

  // -------------------------------------------------------------------------
  // Styling helpers
  // -------------------------------------------------------------------------
  protected statusPillClass(isActive: boolean): string {
    return sharedStatusPillClass(isActive);
  }

  protected statusDotClass(isActive: boolean): string {
    return sharedStatusDotClass(isActive);
  }

  protected roleBadgeClass(code: string): string {
    return sharedRoleBadgeClass(code);
  }

  // -------------------------------------------------------------------------
  // Loading / refresh
  // -------------------------------------------------------------------------
  protected loadProfile(): void {
    if (this.restoring()) return;
    this.restoring.set(true);
    this.loadFailed.set(false);
    from(this.auth.restoreSession())
      .pipe(
        finalize(() => this.restoring.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (restored) => {
          if (!restored) {
            this.loadFailed.set(true);
            return;
          }
          this.syncFormFromProfile();
        },
        error: () => {
          this.loadFailed.set(true);
        },
      });
  }

  protected refreshProfile(): void {
    if (this.refreshing()) return;
    this.refreshing.set(true);
    this.auth
      .fetchProfileOnce()
      .pipe(
        finalize(() => this.refreshing.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: () => this.syncFormFromProfile(),
        error: () => {},
      });
  }

  private syncFormFromProfile(): void {
    const current = this.profile();
    const displayName = current?.displayName ?? '';
    const avatarUrl = current?.avatarUrl ?? '';
    this.displayName.set(displayName);
    this.avatarUrl.set(avatarUrl);
    this.savedDisplayName.set(displayName);
    this.savedAvatarUrl.set(avatarUrl);
    this.touchedDisplayName.set(false);
    this.touchedAvatarUrl.set(false);
    this.profileSubmitted.set(false);
  }

  // -------------------------------------------------------------------------
  // Actions
  // -------------------------------------------------------------------------
  protected async copyAccountId(): Promise<void> {
    const id = this.profile()?.id;
    if (!id) return;
    try {
      await navigator.clipboard?.writeText(id);
      this.toast.show(this.language.translate('profile.summary.copied'), {
        severity: 'success',
      });
    } catch {
      // Clipboard unavailable or permission denied; keep the UI silent.
    }
  }

  protected saveProfile(): void {
    this.profileSubmitted.set(true);
    this.touchedDisplayName.set(true);
    this.touchedAvatarUrl.set(true);
    if (this.saving()) return;
    if (this.profileErrors().length > 0) return;

    const displayName = this.displayName().trim();
    const avatarUrl = this.avatarUrl().trim();
    this.saving.set(true);
    this.profileApi
      .putUpdateProfile({ displayName, avatarUrl })
      .pipe(
        finalize(() => this.saving.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (updated) => {
          this.identity.setProfile(updated);
          const nextDisplayName = updated.displayName ?? '';
          const nextAvatarUrl = updated.avatarUrl ?? '';
          this.displayName.set(nextDisplayName);
          this.avatarUrl.set(nextAvatarUrl);
          this.savedDisplayName.set(nextDisplayName);
          this.savedAvatarUrl.set(nextAvatarUrl);
          this.touchedDisplayName.set(false);
          this.touchedAvatarUrl.set(false);
          this.profileSubmitted.set(false);
          this.toast.show(this.language.translate('profile.edit.saveSuccess'), {
            severity: 'success',
          });
        },
        error: () => {},
      });
  }

  protected resetProfile(): void {
    this.displayName.set(this.savedDisplayName());
    this.avatarUrl.set(this.savedAvatarUrl());
    this.touchedDisplayName.set(false);
    this.touchedAvatarUrl.set(false);
    this.profileSubmitted.set(false);
  }

  protected submitPassword(): void {
    this.passwordSubmitted.set(true);
    this.touchedOldPassword.set(true);
    this.touchedNewPassword.set(true);
    this.touchedConfirmPassword.set(true);
    if (this.submittingPassword()) return;
    if (this.passwordErrors().length > 0) return;

    this.submittingPassword.set(true);
    this.profileApi
      .changePassword({
        oldPassword: this.oldPassword(),
        newPassword: this.newPassword(),
      })
      .pipe(
        finalize(() => this.submittingPassword.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: () => {
          this.toast.show(this.language.translate('profile.password.success'), {
            severity: 'success',
          });
          this.oldPassword.set('');
          this.newPassword.set('');
          this.confirmPassword.set('');
          this.touchedOldPassword.set(false);
          this.touchedNewPassword.set(false);
          this.touchedConfirmPassword.set(false);
          this.passwordSubmitted.set(false);
          this.showOld.set(false);
          this.showNew.set(false);
          this.showConfirm.set(false);
        },
        error: () => {},
      });
  }

  protected confirmDeleteAccount(): void {
    if (this.deleting()) return;
    const title = this.language.translate('profile.danger.confirmTitle');
    const message = this.language.translate('profile.danger.confirmMessage');
    const confirmText = this.language.translate('profile.danger.confirmYes');
    const cancelText = this.language.translate('profile.danger.confirmNo');
    this.dialogFactory
      .open('confirm', title, message, { confirmText, cancelText })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (confirmed: boolean) => {
          if (!confirmed) return;
          this.deleteAccount();
        },
        error: () => {},
      });
  }

  private deleteAccount(): void {
    if (this.deleting()) return;
    this.deleting.set(true);
    this.profileApi
      .deleteAccount()
      .pipe(
        finalize(() => this.deleting.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: () => {
          this.toast.show(this.language.translate('profile.danger.success'), {
            severity: 'success',
          });
          this.auth.logout({ silent: true });
        },
        error: () => {},
      });
  }
}

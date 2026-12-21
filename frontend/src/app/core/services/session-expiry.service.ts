import { DestroyRef, inject, Injectable } from '@angular/core';
import { Subject } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { IdentityContextService } from '../context/identity-context.service';
import { TranslateKey } from '../constants/translate-key.const';
import { LanguageService } from './language.service';
import { ToastService } from '../../shared/components/toast/toast.service';

/**
 * Lightweight event bus used by the HTTP error interceptor to signal that the
 * session could not be refreshed, plus the root listener that clears local
 * identity state and notifies the user.
 */
@Injectable({ providedIn: 'root' })
export class SessionExpiryService {
  private readonly expiredSubject = new Subject<void>();
  private readonly identityContext = inject(IdentityContextService);
  private readonly toast = inject(ToastService);
  private readonly language = inject(LanguageService);
  private readonly destroyRef = inject(DestroyRef);
  private listening = false;

  private readonly expired$ = this.expiredSubject.asObservable();

  notifyExpired(): void {
    this.expiredSubject.next();
  }

  startListening(): void {
    if (this.listening) return;
    this.listening = true;
    this.expiredSubject.pipe(takeUntilDestroyed(this.destroyRef)).subscribe(() => {
      this.identityContext.clearProfile();
      this.toast.show(this.language.translate(TranslateKey.shell.sessionExpired), {
        severity: 'warning',
        title: this.language.translate(TranslateKey.error.domain.TOKEN_EXPIRED.title),
      });
    });
  }
}

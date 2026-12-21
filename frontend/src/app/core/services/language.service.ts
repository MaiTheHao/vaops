import { DestroyRef, Injectable, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TranslateService } from '@ngx-translate/core';
import type { TranslateKey } from '../constants/translate-key.const';

type SupportedLangCode = 'vi' | 'en';

@Injectable({
  providedIn: 'root',
})
export class LanguageService {
  private readonly translator = inject(TranslateService);
  private readonly destroyRef = inject(DestroyRef);

  readonly currentLang = signal<SupportedLangCode>('vi');
  private readonly translationsVersion = signal(0);

  constructor() {
    this.translator.setFallbackLang('vi');
    const savedLang = localStorage.getItem('lang');
    const initialLang: SupportedLangCode = savedLang === 'en' || savedLang === 'vi' ? savedLang : 'vi';
    this.currentLang.set(initialLang);
    this.translator.use(initialLang);
    this.translator.onLangChange
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => {
        this.translationsVersion.update((version) => version + 1);
      });
    this.translator.onTranslationChange
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(() => {
        this.translationsVersion.update((version) => version + 1);
      });
  }

  switchLang(lang: SupportedLangCode): void {
    this.currentLang.set(lang);
    this.translator.use(lang);
    localStorage.setItem('lang', lang);
  }

  translate(key: TranslateKey, params?: Record<string, unknown>): string {
    this.translationsVersion();
    return this.translator.instant(key, params ?? {});
  }
}

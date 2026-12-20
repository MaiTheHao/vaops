import { Injectable, inject, signal } from '@angular/core';
import { TranslateService } from '@ngx-translate/core';
import { TranslateKeyType } from '../constants/translate-key.const';

type SupportedLangCode = 'vi' | 'en';

@Injectable({
  providedIn: 'root',
})
export class LanguageService {
  private readonly translator = inject(TranslateService);

  readonly currentLang = signal<SupportedLangCode>('vi');
  private readonly translationsVersion = signal(0);

  constructor() {
    this.translator.setFallbackLang('vi');
    const saved = (localStorage.getItem('lang') || 'vi') as SupportedLangCode;
    this.currentLang.set(saved);
    this.translator.use(saved);
    this.translator.onLangChange.subscribe(() => {
      this.translationsVersion.update((version) => version + 1);
    });
    this.translator.onTranslationChange.subscribe(() => {
      this.translationsVersion.update((version) => version + 1);
    });
  }

  switchLang(lang: SupportedLangCode): void {
    this.currentLang.set(lang);
    this.translator.use(lang);
    localStorage.setItem('lang', lang);
  }

  translate(key: TranslateKeyType): string {
    this.translationsVersion();
    return this.translator.instant(key);
  }
}

import { TestBed } from '@angular/core/testing';
import { Subject } from 'rxjs';
import { TranslateService } from '@ngx-translate/core';
import { vi } from 'vitest';
import { LanguageService } from './language.service';

describe('LanguageService', () => {
  let translator: {
    setFallbackLang: ReturnType<typeof vi.fn>;
    use: ReturnType<typeof vi.fn>;
    instant: ReturnType<typeof vi.fn>;
    onLangChange: Subject<void>;
    onTranslationChange: Subject<void>;
  };

  beforeEach(() => {
    localStorage.clear();
    translator = {
      setFallbackLang: vi.fn(),
      use: vi.fn(),
      instant: vi.fn((key: string) => key),
      onLangChange: new Subject<void>(),
      onTranslationChange: new Subject<void>(),
    };

    TestBed.configureTestingModule({
      providers: [{ provide: TranslateService, useValue: translator }],
    });
  });

  afterEach(() => {
    localStorage.clear();
  });

  it('falls back to vi when the stored language is unsupported', () => {
    localStorage.setItem('lang', 'fr');

    const service = TestBed.inject(LanguageService);

    expect(service.currentLang()).toBe('vi');
    expect(translator.use).toHaveBeenCalledWith('vi');
  });

  it('restores a supported stored language', () => {
    localStorage.setItem('lang', 'en');

    const service = TestBed.inject(LanguageService);

    expect(service.currentLang()).toBe('en');
    expect(translator.use).toHaveBeenCalledWith('en');
  });

  it('switches language and persists it', () => {
    const service = TestBed.inject(LanguageService);

    service.switchLang('en');

    expect(service.currentLang()).toBe('en');
    expect(translator.use).toHaveBeenCalledWith('en');
    expect(localStorage.getItem('lang')).toBe('en');
  });

  it('delegates translation with and without params', () => {
    const service = TestBed.inject(LanguageService);
    translator.instant.mockReturnValue('Xin chào Jane');

    expect(service.translate('home.greeting.morning', { name: 'Jane' })).toBe('Xin chào Jane');
    expect(translator.instant).toHaveBeenCalledWith('home.greeting.morning', { name: 'Jane' });

    service.translate('home.greeting.morning');
    expect(translator.instant).toHaveBeenLastCalledWith('home.greeting.morning', {});
  });
});

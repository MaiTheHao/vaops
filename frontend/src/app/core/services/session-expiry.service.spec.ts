import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { IdentityContextService } from '../context/identity-context.service';
import { LanguageService } from './language.service';
import { ToastService } from '../../shared/components/toast/toast.service';
import { SessionExpiryService } from './session-expiry.service';

describe('SessionExpiryService', () => {
  let service: SessionExpiryService;
  let identity: { clearProfile: ReturnType<typeof vi.fn> };
  let toast: { show: ReturnType<typeof vi.fn> };
  let language: { translate: ReturnType<typeof vi.fn> };

  beforeEach(() => {
    identity = { clearProfile: vi.fn() };
    toast = { show: vi.fn() };
    language = { translate: vi.fn((key: string) => key) };

    TestBed.configureTestingModule({
      providers: [
        { provide: IdentityContextService, useValue: identity },
        { provide: ToastService, useValue: toast },
        { provide: LanguageService, useValue: language },
      ],
    });

    service = TestBed.inject(SessionExpiryService);
  });

  it('ignores expiry events until listening starts', () => {
    service.notifyExpired();

    expect(identity.clearProfile).not.toHaveBeenCalled();
    expect(toast.show).not.toHaveBeenCalled();
  });

  it('clears the profile and shows a warning toast on session expiry', () => {
    service.startListening();

    service.notifyExpired();

    expect(identity.clearProfile).toHaveBeenCalledTimes(1);
    expect(toast.show).toHaveBeenCalledWith('shell.sessionExpired', {
      severity: 'warning',
      title: 'error.domain.TOKEN_EXPIRED.title',
    });
  });

  it('registers the expiry listener only once', () => {
    service.startListening();
    service.startListening();

    service.notifyExpired();

    expect(identity.clearProfile).toHaveBeenCalledTimes(1);
    expect(toast.show).toHaveBeenCalledTimes(1);
  });
});

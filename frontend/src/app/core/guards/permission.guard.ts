import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { IdentityContextService } from '../context/identity-context.service';
import { LanguageService } from '../services/language.service';
import { ToastService } from '../../shared/components/toast/toast.service';

/** Route guard that checks the profile permission before entering a feature. */
export function permissionGuard(permission: string): CanActivateFn {
  return () => {
    const identity = inject(IdentityContextService);
    const router = inject(Router);
    const toast = inject(ToastService);
    const language = inject(LanguageService);

    if (identity.can(permission)) {
      return true;
    }

    toast.show(language.translate('common.accessDenied'), { severity: 'warning' });
    return router.parseUrl('/home');
  };
}

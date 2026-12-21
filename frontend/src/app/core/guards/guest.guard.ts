import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { IdentityContextService } from '../context/identity-context.service';

export const guestGuard: CanActivateFn = () => {
  const identity = inject(IdentityContextService);
  const router = inject(Router);

  if (identity.isAuthenticated()) {
    return router.parseUrl('/home');
  }
  return true;
};

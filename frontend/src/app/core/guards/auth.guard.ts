import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { from, map } from 'rxjs';
import { IdentityContextService } from '../context/identity-context.service';
import { AuthService } from '../services/auth.service';

export const authGuard: CanActivateFn = () => {
  const identity = inject(IdentityContextService);
  const auth = inject(AuthService);
  const router = inject(Router);

  if (identity.isAuthenticated()) {
    return true;
  }

  return from(auth.restoreSession()).pipe(
    map((restored) => (restored ? true : router.parseUrl('/auth'))),
  );
};

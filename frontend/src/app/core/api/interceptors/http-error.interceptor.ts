import { inject } from '@angular/core';
import {
  HttpErrorResponse,
  HttpEvent,
  HttpHandlerFn,
  HttpInterceptorFn,
  HttpRequest,
} from '@angular/common/http';
import { Observable, throwError } from 'rxjs';
import { catchError, switchMap } from 'rxjs/operators';
import { ErrorCode } from '../../constants/error-code';
import { ApiErrorMapper } from '../../mappers/api-error.mapper';
import { DomainErrorPresenter } from '../../error/domain-error-presenter.service';
import { AuthService } from '../../services/auth.service';
import { SessionExpiryService } from '../../services/session-expiry.service';
import { SKIP_GLOBAL_ERROR_EMISSION } from '../request-error.policy';
import { DomainError, ErrorActionType } from '../../../shared/models/domain-error.model';

function handleSessionExpired(
  domainError: DomainError,
  presenter: DomainErrorPresenter,
  auth: AuthService,
  expiry: SessionExpiryService,
): DomainError {
  if (!auth.isRedirectEmitted()) {
    auth.markRedirectEmitted();
    expiry.notifyExpired();
    presenter.present({
      ...domainError,
      actionType: ErrorActionType.REDIRECT,
      redirectUrl: domainError.redirectUrl || '/auth',
    });
  }

  return {
    ...domainError,
    actionType: ErrorActionType.SILENT,
  };
}

export const httpErrorInterceptor: HttpInterceptorFn = (
  req: HttpRequest<unknown>,
  next: HttpHandlerFn,
): Observable<HttpEvent<unknown>> => {
  const mapper = inject(ApiErrorMapper);
  const presenter = inject(DomainErrorPresenter);
  const auth = inject(AuthService);
  const expiry = inject(SessionExpiryService);

  return next(req).pipe(
    catchError((errorResponse: HttpErrorResponse) => {
      if (req.context.get(SKIP_GLOBAL_ERROR_EMISSION)) {
        return throwError(() => errorResponse);
      }

      const domainError = mapper.fromHttpError(errorResponse);

      if (domainError.code === ErrorCode.TOKEN_EXPIRED) {
        return auth.refreshToken().pipe(
          switchMap(() => next(req)),
          catchError(() =>
            throwError(() => handleSessionExpired(domainError, presenter, auth, expiry)),
          ),
        );
      }

      if (domainError.code === ErrorCode.AUTHENTICATION_FAILED) {
        return throwError(() => handleSessionExpired(domainError, presenter, auth, expiry));
      }

      presenter.present(domainError);

      return throwError(() => domainError);
    }),
  );
};

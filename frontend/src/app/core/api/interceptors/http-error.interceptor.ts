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
import { AuthSessionService } from '../../services/auth-session.service';
import { SKIP_GLOBAL_ERROR_EMISSION } from '../request-error.policy';
import { DomainError, ErrorActionType } from '../../../shared/models/domain-error.model';

function handleSessionExpired(
  domainError: DomainError,
  presenter: DomainErrorPresenter,
  session: AuthSessionService,
): DomainError {
  if (!session.isRedirectEmitted()) {
    session.markRedirectEmitted();
    presenter.present(domainError);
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
  const session = inject(AuthSessionService);

  return next(req).pipe(
    catchError((errorResponse: HttpErrorResponse) => {
      if (req.context.get(SKIP_GLOBAL_ERROR_EMISSION)) {
        return throwError(() => errorResponse);
      }

      const domainError = mapper.fromHttpError(errorResponse);

      if (domainError.code === ErrorCode.TOKEN_EXPIRED) {
        return session.refreshToken().pipe(
          switchMap(() => next(req)),
          catchError(() =>
            throwError(() => handleSessionExpired(domainError, presenter, session)),
          ),
        );
      }

      presenter.present(domainError);

      return throwError(() => domainError);
    }),
  );
};

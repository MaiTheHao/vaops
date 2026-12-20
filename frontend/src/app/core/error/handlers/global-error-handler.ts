import { ErrorHandler, inject, Injectable, Injector } from '@angular/core';
import { ErrorCode } from '../../constants/error-code';
import {
  DomainError,
  ErrorActionType,
  ErrorSeverity,
} from '../../../shared/models/domain-error.model';
import { DomainErrorPresenter } from '../domain-error-presenter.service';

@Injectable()
export class GlobalErrorHandler implements ErrorHandler {
  private readonly injector = inject(Injector);

  handleError(error: unknown): void {
    if (this.isDomainError(error)) return;

    const presenter = this.injector.get(DomainErrorPresenter);

    const clientError: DomainError = {
      code: ErrorCode.UNKNOWN_ERROR,
      httpStatus: 0,
      severity: ErrorSeverity.ERROR,
      actionType: ErrorActionType.DIALOG,
      retryable: false,
      requestId: `CLIENT-${Date.now()}`,
      originalError: error instanceof Error ? error : new Error(String(error)),
    };

    presenter.present(clientError);
  }

  private isDomainError(error: unknown): boolean {
    return !!error && typeof error === 'object' && 'actionType' in error && 'code' in error;
  }
}

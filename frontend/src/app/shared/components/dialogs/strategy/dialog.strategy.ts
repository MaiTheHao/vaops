import { Observable } from 'rxjs';
import { CdkDialogWrapper } from '../core/cdk-dialog.wrapper';
import { DomainError } from '../../../models/domain-error.model';

export interface ConfirmDialogExtra {
  confirmText?: string;
  cancelText?: string;
}

export interface DomainErrorDialogExtra {
  domainError?: DomainError;
}

export type DialogExtra = ConfirmDialogExtra | DomainErrorDialogExtra;

export interface DialogStrategy<T = unknown, TExtra = unknown> {
  execute(wrapper: CdkDialogWrapper, title: string, message: string, extra?: TExtra): Observable<T>;
}

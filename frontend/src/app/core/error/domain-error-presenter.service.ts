import { inject, Injectable } from '@angular/core';
import { Router } from '@angular/router';
import { TranslateKey } from '../constants/translate-key.const';
import { LanguageService } from '../services/language.service';
import { DialogFactoryService } from '../../shared/components/dialogs/dialog-factory.service';
import { ToastService, ToastSeverity } from '../../shared/components/toast/toast.service';
import {
  DomainError,
  ErrorActionType,
  ErrorSeverity,
} from '../../shared/models/domain-error.model';

@Injectable({
  providedIn: 'root',
})
export class DomainErrorPresenter {
  private readonly router = inject(Router);
  private readonly dialog = inject(DialogFactoryService);
  private readonly toast = inject(ToastService);
  private readonly languageService = inject(LanguageService);

  present(error: DomainError): void {
    console.error(`[Error] [${error.code}] [ReqId: ${error.requestId}]`);

    switch (error.actionType) {
      case ErrorActionType.DIALOG:
        this.presentDialog(error);
        return;
      case ErrorActionType.TOAST:
        this.presentToast(error);
        return;
      case ErrorActionType.REDIRECT:
        this.presentRedirect(error);
        return;
      case ErrorActionType.SILENT:
        return;
    }
  }

  private presentDialog(error: DomainError): void {
    const resolved = this.resolveMessage(error);
    this.dialog.openDomainError(error, resolved).subscribe();
  }

  private presentToast(error: DomainError): void {
    const { title, message } = this.resolveMessage(error);
    this.toast.show(message, {
      severity: this.toToastSeverity(error.severity),
      title,
    });
  }

  private presentRedirect(error: DomainError): void {
    const targetUrl = error.redirectUrl || '/auth';
    const currentUrl = this.router.url;
    this.router.navigate(
      [targetUrl],
      currentUrl && currentUrl !== targetUrl
        ? { queryParams: { returnUrl: currentUrl } }
        : undefined,
    );
  }

  private resolveMessage(error: DomainError): { title: string; message: string } {
    const domainErrorKeys = TranslateKey.error.domain;
    const errorCodeKey = error.code as keyof typeof domainErrorKeys;
    const keys = domainErrorKeys[errorCodeKey] || domainErrorKeys.UNKNOWN_ERROR;

    return {
      title: error.title ?? this.languageService.translate(keys.title),
      message: error.message ?? this.languageService.translate(keys.message),
    };
  }

  private toToastSeverity(severity: ErrorSeverity): ToastSeverity {
    switch (severity) {
      case ErrorSeverity.CRITICAL:
      case ErrorSeverity.ERROR:
        return 'error';
      case ErrorSeverity.WARNING:
        return 'warning';
      case ErrorSeverity.INFO:
        return 'info';
    }
  }
}

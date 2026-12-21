import { Component, inject } from '@angular/core';
import { DialogRef, DIALOG_DATA } from '@angular/cdk/dialog';
import { LanguageService } from '../../../../core/services/language.service';
import { IconComponent } from '../../ui/icon.component';

export interface DialogDataPayload {
  title: string;
  message: string;
  type: 'confirm' | 'info' | 'error';
  confirmText?: string;
  cancelText?: string;
  requestId?: string;
}

@Component({
  standalone: true,
  selector: 'app-generic-dialog',
  imports: [IconComponent],
  template: `
    <div
      class="bg-surface-container-lowest border border-outline-variant p-6 shadow-sm max-w-[27.5rem] w-full font-body-md text-on-background"
    >
      <!-- Header -->
      <div class="flex justify-between items-center pb-4 border-b border-outline-variant mb-4">
        <div class="flex items-center gap-2">
          @if (data.type === 'confirm') {
            <app-icon name="circle-question-mark" class="size-5 text-secondary" />
          } @else if (data.type === 'info') {
            <app-icon name="info" class="size-5 text-primary" />
          } @else if (data.type === 'error') {
            <app-icon name="circle-alert" class="size-5 text-error" />
          }
          <h3 class="font-headline-md text-base font-bold text-primary uppercase tracking-tight">
            {{ data.title }}
          </h3>
        </div>
        <button
          (click)="dialogRef.close(false)"
          [attr.aria-label]="language.translate('common.close')"
          class="text-outline hover:text-primary transition-colors cursor-pointer bg-transparent border-none p-0 flex items-center justify-center"
          type="button"
        >
          <app-icon name="x" class="size-5" />
        </button>
      </div>

      <!-- Body -->
      <div class="mb-6">
        @if (data.type === 'error') {
          <div
            class="bg-error-container/20 border border-error/20 p-4 text-on-error-container text-sm leading-relaxed mb-2"
          >
            {{ data.message }}
          </div>
          @if (data.requestId) {
            <details class="mb-2 text-xs">
              <summary
                class="cursor-pointer select-none font-button uppercase tracking-widest text-[10px] text-outline hover:text-primary transition-colors"
              >
                {{ language.translate('common.requestId') }}
              </summary>
              <p
                class="mt-1.5 p-2 bg-surface-container-low border border-outline-variant rounded font-mono text-[11px] text-on-secondary-container break-all"
              >
                {{ data.requestId }}
              </p>
            </details>
          }
        } @else {
          <p class="text-on-secondary-container text-sm leading-relaxed">{{ data.message }}</p>
        }
      </div>

      <!-- Actions -->
      <div class="flex justify-end gap-3 pt-4 border-t border-outline-variant">
        @if (data.type === 'confirm') {
          <button
            data-testid="dialog-cancel-btn"
            (click)="dialogRef.close(false)"
            class="border border-outline-variant text-secondary hover:text-primary bg-surface py-2 px-4 uppercase font-button tracking-widest text-xs transition-all cursor-pointer"
            type="button"
          >
            {{ data.cancelText || language.translate('common.cancel') }}
          </button>
          <button
            data-testid="dialog-confirm-btn"
            (click)="dialogRef.close(true)"
            class="bg-primary-container text-white py-2 px-4 uppercase font-button tracking-widest text-xs hover:bg-primary transition-all active:scale-[0.98] cursor-pointer"
            type="button"
          >
            {{ data.confirmText || language.translate('common.confirm') }}
          </button>
        } @else {
          <button
            data-testid="dialog-close-btn"
            (click)="dialogRef.close(true)"
            class="bg-primary-container text-white py-2 px-6 uppercase font-button tracking-widest text-xs hover:bg-primary transition-all active:scale-[0.98] cursor-pointer"
            type="button"
          >
            {{ language.translate('common.close') }}
          </button>
        }
      </div>
    </div>
  `,
})
export class GenericDialogComponent {
  readonly dialogRef = inject(DialogRef);
  readonly data = inject<DialogDataPayload>(DIALOG_DATA);
  protected readonly language = inject(LanguageService);
}

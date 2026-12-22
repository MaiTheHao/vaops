import { Component, inject } from '@angular/core';
import { LanguageService } from '../../../core/services/language.service';
import { IconComponent } from '../ui/icon.component';
import { ToastItem, ToastSeverity, ToastService } from './toast.service';

@Component({
  standalone: true,
  selector: 'app-toast-container',
  imports: [IconComponent],
  template: `
    <div class="flex flex-col items-end gap-3" role="status" aria-live="polite">
      @for (toast of toastService.toasts(); track toast.id) {
        <div [class]="toastCardClass(toast)" (click)="toastService.dismiss(toast.id)">
          <div class="flex items-start gap-3">
            @switch (toast.severity) {
              @case ('error') {
                <app-icon name="circle-alert" class="size-5 mt-0.5 text-error" />
              }
              @case ('success') {
                <app-icon name="circle-check" class="size-5 mt-0.5 text-emerald-600" />
              }
              @case ('warning') {
                <app-icon name="triangle-alert" class="size-5 mt-0.5 text-amber-600" />
              }
              @default {
                <app-icon name="info" class="size-5 mt-0.5 text-primary" />
              }
            }
            <div class="flex-1 min-w-0">
              @if (toast.title) {
                <div class="font-button text-xs uppercase tracking-widest text-on-background mb-1">
                  {{ toast.title }}
                </div>
              }
              <div class="text-sm leading-snug text-on-secondary-container break-words">
                {{ toast.message }}
              </div>
            </div>
            <button
              (click)="toastService.dismiss(toast.id); $event.stopPropagation()"
              class="text-outline hover:text-primary transition-colors cursor-pointer bg-transparent border-none p-0 flex items-center justify-center shrink-0"
              type="button"
              [attr.aria-label]="language.translate('common.close')"
            >
              <app-icon name="x" class="size-4" />
            </button>
          </div>
        </div>
      }
    </div>
  `,
})
export class ToastContainerComponent {
  readonly toastService = inject(ToastService);
  protected readonly language = inject(LanguageService);

  toastCardClass(toast: ToastItem): string {
    const severityBorder: Record<ToastSeverity, string> = {
      info: 'border-l-primary',
      warning: 'border-l-amber-500',
      error: 'border-l-error',
      success: 'border-l-emerald-500',
    };
    return (
      'pointer-events-auto w-[22rem] max-w-[calc(100vw-2rem)] rounded-md shadow-lg bg-surface-container-lowest border border-outline-variant border-l-4 p-4 cursor-pointer transition-transform hover:scale-[1.01] ' +
      severityBorder[toast.severity]
    );
  }
}

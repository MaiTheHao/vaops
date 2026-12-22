import { Component, HostListener, inject, input, output } from '@angular/core';
import { A11yModule } from '@angular/cdk/a11y';
import { LucideX } from '@lucide/angular';
import { LanguageService } from '../../../core/services/language.service';

export type ModalSize = 'sm' | 'md' | 'lg' | 'xl';

const PANEL_SIZE: Record<ModalSize, string> = {
  sm: 'sm:max-w-md',
  md: 'sm:max-w-xl',
  lg: 'sm:max-w-3xl',
  xl: 'sm:max-w-5xl',
};

const PANEL_BASE =
  'relative z-10 flex max-h-[92vh] w-full flex-col overflow-hidden border border-outline-variant bg-surface-container-lowest shadow-2xl sm:rounded-sm';

@Component({
  selector: 'app-modal',
  standalone: true,
  imports: [A11yModule, LucideX],
  template: `
    @if (open()) {
      <div class="fixed inset-0 z-50 flex items-end justify-center sm:items-center sm:p-6">
        <div
          class="absolute inset-0 bg-primary/55 backdrop-blur-[2px]"
          aria-hidden="true"
          (click)="requestClose()"
        ></div>
        <section
          cdkTrapFocus
          [cdkTrapFocusAutoCapture]="true"
          [class]="panelClass()"
          role="dialog"
          aria-modal="true"
          aria-labelledby="app-modal-title"
          [attr.aria-describedby]="subtitle() ? 'app-modal-subtitle' : null"
        >
          <header
            class="flex items-start justify-between gap-4 border-b border-outline-variant bg-surface-container-low/60 px-5 py-4 sm:px-6"
          >
            <div class="min-w-0">
              <h2
                id="app-modal-title"
                class="font-headline-md text-lg font-bold tracking-tight text-primary"
              >
                {{ title() }}
              </h2>
              @if (subtitle()) {
                <p
                  id="app-modal-subtitle"
                  class="mt-1 text-sm leading-relaxed text-on-secondary-container"
                >
                  {{ subtitle() }}
                </p>
              }
            </div>
            <button
              type="button"
              class="btn-icon shrink-0"
              [disabled]="busy()"
              [attr.aria-label]="closeLabel()"
              (click)="requestClose()"
            >
              <svg lucideX class="size-4" aria-hidden="true"></svg>
            </button>
          </header>

          <div class="flex-1 overflow-y-auto px-5 py-5 sm:px-6">
            <ng-content />
          </div>

          <footer
            class="flex flex-wrap items-center justify-end gap-2 border-t border-outline-variant bg-surface-container-low/50 px-5 py-4 sm:px-6"
          >
            <ng-content select="[modalFooter]" />
          </footer>
        </section>
      </div>
    }
  `,
})
export class ModalComponent {
  private readonly language = inject(LanguageService);

  readonly open = input.required<boolean>();
  readonly title = input.required<string>();
  readonly subtitle = input<string>('');
  readonly size = input<ModalSize>('md');
  readonly busy = input<boolean>(false);
  readonly closed = output<void>();

  protected panelClass(): string {
    return `${PANEL_BASE} ${PANEL_SIZE[this.size()]}`;
  }

  protected closeLabel(): string {
    return this.language.translate('common.close');
  }

  protected requestClose(): void {
    if (this.busy()) return;
    this.closed.emit();
  }

  @HostListener('document:keydown.escape')
  protected onEscape(): void {
    if (this.open()) {
      this.requestClose();
    }
  }
}

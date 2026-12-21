import { Component, input } from '@angular/core';

@Component({
  selector: 'app-page-header',
  standalone: true,
  template: `
    <div class="flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
      <div class="min-w-0">
        @if (eyebrow()) {
          <p
            class="mb-1.5 font-label-technical text-[11px] font-semibold uppercase tracking-[0.18em] text-secondary"
          >
            {{ eyebrow() }}
          </p>
        }
        <h1 class="font-headline-md text-2xl font-bold tracking-tight text-primary sm:text-3xl">
          {{ title() }}
        </h1>
        @if (subtitle()) {
          <p class="mt-1.5 max-w-2xl text-sm leading-relaxed text-on-secondary-container">
            {{ subtitle() }}
          </p>
        }
      </div>
      <div class="flex flex-wrap items-center gap-2 sm:shrink-0">
        <ng-content />
      </div>
    </div>
  `,
})
export class PageHeaderComponent {
  readonly eyebrow = input<string>('');
  readonly title = input.required<string>();
  readonly subtitle = input<string>('');
}

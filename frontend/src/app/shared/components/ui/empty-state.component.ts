import { Component, input, Type } from '@angular/core';
import { NgComponentOutlet } from '@angular/common';
import { LucideInbox } from '@lucide/angular';

@Component({
  selector: 'app-empty-state',
  standalone: true,
  imports: [NgComponentOutlet, LucideInbox],
  template: `
    <div class="flex flex-col items-center justify-center px-6 py-14 text-center">
      <div
        aria-hidden="true"
        class="mb-4 flex h-14 w-14 items-center justify-center rounded-full border border-outline-variant bg-surface-container-low text-secondary [&_svg]:size-6"
      >
        @if (icon()) {
          <ng-container *ngComponentOutlet="icon()" />
        } @else {
          <svg lucideInbox></svg>
        }
      </div>
      <h3 class="font-headline-md text-base font-semibold text-primary">{{ title() }}</h3>
      @if (message()) {
        <p class="mt-1 max-w-sm text-sm leading-relaxed text-on-secondary-container">
          {{ message() }}
        </p>
      }
      <div class="mt-5 flex flex-wrap items-center justify-center gap-2">
        <ng-content />
      </div>
    </div>
  `,
})
export class EmptyStateComponent {
  readonly title = input.required<string>();
  readonly message = input<string>('');
  readonly icon = input<Type<unknown> | null>(null);
}

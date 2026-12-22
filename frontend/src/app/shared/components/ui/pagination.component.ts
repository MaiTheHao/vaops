import { Component, computed, input, output } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { LucideChevronLeft, LucideChevronRight } from '@lucide/angular';

@Component({
  selector: 'app-pagination',
  standalone: true,
  imports: [TranslatePipe, LucideChevronLeft, LucideChevronRight],
  template: `
    @if (totalElements() > 0) {
      <nav
        class="flex flex-col gap-3 border-t border-outline-variant px-4 py-3 sm:flex-row sm:items-center sm:justify-between"
        aria-label="Pagination"
      >
        <p class="text-xs text-on-secondary-container">
          {{
            'common.pagination.showing'
              | translate: { start: start(), end: end(), total: totalElements() }
          }}
        </p>

        <div class="flex items-center gap-1.5">
          <button
            type="button"
            class="btn-icon"
            [disabled]="page() <= 0 || disabled()"
            [attr.aria-label]="'common.pagination.prev' | translate"
            (click)="goTo(page() - 1)"
          >
            <svg lucideChevronLeft class="size-4" aria-hidden="true"></svg>
          </button>

          @for (item of visiblePages(); track $index) {
            @if (item === null) {
              <span class="px-1 text-xs text-outline" aria-hidden="true">…</span>
            } @else {
              <button
                type="button"
                class="inline-flex h-8 min-w-8 items-center justify-center border px-2 font-button text-xs font-semibold transition-colors cursor-pointer disabled:cursor-not-allowed disabled:opacity-50"
                [class.border-primary-container]="item === page()"
                [class.bg-primary-container]="item === page()"
                [class.text-white]="item === page()"
                [class.border-outline-variant]="item !== page()"
                [class.bg-surface]="item !== page()"
                [class.text-secondary]="item !== page()"
                [class.hover:text-primary]="item !== page()"
                [attr.aria-current]="item === page() ? 'page' : null"
                [attr.aria-label]="
                  'common.pagination.pageInfo' | translate: { page: item + 1, totalPages: totalPages() }
                "
                [disabled]="disabled()"
                (click)="goTo(item)"
              >
                {{ item + 1 }}
              </button>
            }
          }

          <button
            type="button"
            class="btn-icon"
            [disabled]="page() >= totalPages() - 1 || disabled()"
            [attr.aria-label]="'common.pagination.next' | translate"
            (click)="goTo(page() + 1)"
          >
            <svg lucideChevronRight class="size-4" aria-hidden="true"></svg>
          </button>
        </div>
      </nav>
    }
  `,
})
export class PaginationComponent {
  /** Zero-based page index. */
  readonly page = input.required<number>();
  readonly totalPages = input.required<number>();
  readonly totalElements = input.required<number>();
  readonly size = input<number>(20);
  readonly disabled = input<boolean>(false);
  readonly pageChange = output<number>();

  protected readonly start = computed(() => {
    if (this.totalElements() === 0) return 0;
    return Math.min(this.totalElements(), this.page() * this.size() + 1);
  });

  protected readonly end = computed(() =>
    Math.min(this.totalElements(), (this.page() + 1) * this.size()),
  );

  protected readonly visiblePages = computed<Array<number | null>>(() => {
    const total = Math.max(0, this.totalPages());
    if (total <= 7) {
      return Array.from({ length: total }, (_, index) => index);
    }
    const current = Math.min(Math.max(0, this.page()), total - 1);
    const start = Math.max(0, Math.min(current - 1, total - 5));
    const end = Math.min(total - 1, start + 4);
    const pages: Array<number | null> = [];
    if (start > 0) {
      pages.push(0);
      if (start > 1) pages.push(null);
    }
    for (let index = start; index <= end; index += 1) {
      pages.push(index);
    }
    if (end < total - 1) {
      if (end < total - 2) pages.push(null);
      pages.push(total - 1);
    }
    return pages;
  });

  protected goTo(page: number): void {
    if (this.disabled()) return;
    if (page < 0 || page >= this.totalPages() || page === this.page()) return;
    this.pageChange.emit(page);
  }
}

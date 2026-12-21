import { Component, computed, input, signal } from '@angular/core';
import { avatarColorClass, initialsOf } from '../../utils/badge.util';

export type AvatarSize = 'sm' | 'md' | 'lg' | 'xl' | '2xl';

const HOST_SIZE: Record<AvatarSize, string> = {
  sm: 'h-8 w-8 text-[11px]',
  md: 'h-10 w-10 text-xs',
  lg: 'h-14 w-14 text-base',
  xl: 'h-24 w-24 text-2xl',
  '2xl': 'h-32 w-32 text-4xl',
};

@Component({
  selector: 'app-avatar',
  standalone: true,
  template: `
    @if (showImage()) {
      <img
        [src]="src()!"
        [alt]="alt()"
        class="h-full w-full object-cover"
        loading="lazy"
        (error)="onImageError()"
      />
    } @else {
      <span aria-hidden="true" class="font-button font-bold tracking-wide">{{ initials() }}</span>
    }
  `,
  host: {
    '[class]': 'hostClass()',
    '[attr.aria-label]': 'showImage() ? null : alt()',
    '[attr.role]': 'showImage() ? null : "img"',
  },
})
export class AvatarComponent {
  readonly src = input<string | null | undefined>(null);
  readonly name = input<string | null | undefined>('');
  readonly size = input<AvatarSize>('md');
  readonly alt = input<string>('');
  readonly colorSeed = input<string | null | undefined>(null);

  private readonly failedSrc = signal<string | null>(null);

  protected readonly showImage = computed(() => {
    const value = this.src()?.trim() ?? '';
    return value.length > 0 && this.failedSrc() !== value;
  });

  protected readonly initials = computed(() => initialsOf(this.name() || this.alt()));

  protected readonly hostClass = computed(() => {
    const seed = this.colorSeed() || this.name() || this.src() || '';
    const size = HOST_SIZE[this.size()];
    const palette = this.showImage() ? 'bg-surface-container-high text-secondary' : avatarColorClass(seed);
    return `inline-flex shrink-0 select-none items-center justify-center overflow-hidden rounded-full border border-outline-variant/70 shadow-sm ${size} ${palette}`;
  });

  protected onImageError(): void {
    this.failedSrc.set(this.src() ?? '');
  }
}

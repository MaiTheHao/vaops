import { Component, computed, input } from '@angular/core';

export type AppIconName =
  | 'circle-alert'
  | 'circle-check'
  | 'circle-question-mark'
  | 'info'
  | 'triangle-alert'
  | 'x';

interface IconShape {
  circles?: readonly { cx: number; cy: number; r: number }[];
  paths: readonly string[];
}

const ICONS: Record<AppIconName, IconShape> = {
  'circle-alert': {
    circles: [{ cx: 12, cy: 12, r: 10 }],
    paths: ['M12 8v4', 'M12 16h.01'],
  },
  'circle-check': {
    circles: [{ cx: 12, cy: 12, r: 10 }],
    paths: ['m9 12 2 2 4-4'],
  },
  'circle-question-mark': {
    circles: [{ cx: 12, cy: 12, r: 10 }],
    paths: ['M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3', 'M12 17h.01'],
  },
  info: {
    circles: [{ cx: 12, cy: 12, r: 10 }],
    paths: ['M12 16v-4', 'M12 8h.01'],
  },
  'triangle-alert': {
    paths: [
      'm21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3',
      'M12 9v4',
      'M12 17h.01',
    ],
  },
  x: {
    paths: ['M18 6 6 18', 'm6 6 12 12'],
  },
};

@Component({
  selector: 'app-icon',
  standalone: true,
  template: `
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      stroke-width="2"
      stroke-linecap="round"
      stroke-linejoin="round"
      class="size-full"
      aria-hidden="true"
    >
      @for (circle of icon().circles ?? []; track $index) {
        <circle [attr.cx]="circle.cx" [attr.cy]="circle.cy" [attr.r]="circle.r" />
      }
      @for (path of icon().paths; track $index) {
        <path [attr.d]="path" />
      }
    </svg>
  `,
  host: {
    class: 'inline-flex shrink-0',
  },
})
export class IconComponent {
  readonly name = input.required<AppIconName>();
  protected readonly icon = computed(() => ICONS[this.name()]);
}

import type { TranslateKey } from '../../core/constants/translate-key.const';

export type GreetingPeriod = 'morning' | 'afternoon' | 'evening';

export function greetingPeriodForHour(hour: number): GreetingPeriod {
  if (!Number.isFinite(hour)) return 'morning';
  const normalized = Math.floor(hour);
  if (normalized < 0 || normalized > 23) return 'morning';
  if (normalized < 12) return 'morning';
  if (normalized < 18) return 'afternoon';
  return 'evening';
}

export function greetingKeyForHour(hour: number): TranslateKey {
  return `home.greeting.${greetingPeriodForHour(hour)}`;
}

export function activeRatePercent(active: number, total: number): number {
  if (!Number.isFinite(active) || !Number.isFinite(total) || total <= 0) return 0;
  const percent = Math.round((active / total) * 100);
  return Math.max(0, Math.min(100, percent));
}

export function formatPercent(value: number): string {
  if (!Number.isFinite(value)) return '0%';
  const rounded = Math.round(value * 10) / 10;
  return `${rounded}%`;
}

export function barClass(roleCode: string | null | undefined): string {
  switch ((roleCode ?? '').trim().toUpperCase()) {
    case 'SUPER_ADMIN':
      return 'bg-amber-500';
    case 'ADMIN':
      return 'bg-indigo-500';
    case 'OPERATIONS':
      return 'bg-sky-500';
    case 'USER':
      return 'bg-slate-500';
    default:
      return 'bg-primary-container';
  }
}

export function sumUserCounts(items: readonly { userCount: number }[]): number {
  return items.reduce(
    (sum, item) => sum + (Number.isFinite(item.userCount) ? item.userCount : 0),
    0,
  );
}

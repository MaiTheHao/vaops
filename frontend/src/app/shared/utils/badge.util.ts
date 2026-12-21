export function roleBadgeClass(code: string | null | undefined): string {
  switch ((code ?? '').trim().toUpperCase()) {
    case 'SUPER_ADMIN':
      return 'border-amber-500/40 bg-amber-500/10 text-amber-700';
    case 'ADMIN':
      return 'border-indigo-500/40 bg-indigo-500/10 text-indigo-700';
    case 'OPERATIONS':
      return 'border-sky-500/40 bg-sky-500/10 text-sky-700';
    case 'USER':
      return 'border-slate-400/50 bg-slate-500/10 text-slate-700';
    default:
      return 'border-outline-variant bg-surface-container-high text-on-secondary-container';
  }
}

export function statusPillClass(active: boolean): string {
  return active
    ? 'border-emerald-500/40 bg-emerald-500/10 text-emerald-700'
    : 'border-outline-variant bg-surface-container-high text-secondary';
}

export function statusDotClass(active: boolean): string {
  return active ? 'bg-emerald-500' : 'bg-outline';
}

const AVATAR_COLORS = [
  'bg-primary-container text-white',
  'bg-sky-600 text-white',
  'bg-emerald-600 text-white',
  'bg-amber-600 text-white',
  'bg-violet-600 text-white',
  'bg-rose-600 text-white',
  'bg-teal-600 text-white',
];

export function avatarColorClass(seed: string | null | undefined): string {
  const value = (seed ?? '').trim();
  if (!value) return AVATAR_COLORS[0];
  let hash = 0;
  for (let i = 0; i < value.length; i += 1) {
    hash = (hash * 31 + value.charCodeAt(i)) >>> 0;
  }
  return AVATAR_COLORS[hash % AVATAR_COLORS.length];
}

export function initialsOf(name: string | null | undefined, max = 2): string {
  const parts = (name ?? '')
    .trim()
    .split(/\s+/)
    .filter(Boolean);
  if (parts.length === 0) return 'U';
  if (parts.length === 1) {
    return parts[0].slice(0, max).toUpperCase();
  }
  const first = parts[0][0] ?? '';
  const last = parts[parts.length - 1][0] ?? '';
  return `${first}${last}`.slice(0, max).toUpperCase();
}

export function displayUser(
  displayName: string | null | undefined,
  accountName: string | null | undefined,
  fallback = '—',
): string {
  return displayName?.trim() || accountName?.trim() || fallback;
}

export function clampPercent(value: number): number {
  if (!Number.isFinite(value)) return 0;
  return Math.max(0, Math.min(100, value));
}

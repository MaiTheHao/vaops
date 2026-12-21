import {
  avatarColorClass,
  clampPercent,
  displayUser,
  initialsOf,
  roleBadgeClass,
  statusDotClass,
  statusPillClass,
} from './badge.util';

describe('badge and avatar utilities', () => {
  it('derives initials from names', () => {
    expect(initialsOf('John Doe')).toBe('JD');
    expect(initialsOf('nguyen van a')).toBe('NA');
    expect(initialsOf('Alice')).toBe('AL');
    expect(initialsOf('  ')).toBe('U');
    expect(initialsOf(null)).toBe('U');
  });

  it('is deterministic for avatar colors', () => {
    expect(avatarColorClass('admin')).toBe(avatarColorClass('admin'));
    expect(avatarColorClass('admin')).toContain('text-white');
    expect(avatarColorClass('')).toContain('bg-primary-container');
  });

  it('resolves display names with fallbacks', () => {
    expect(displayUser('Jane', 'jane')).toBe('Jane');
    expect(displayUser('  ', 'jane')).toBe('jane');
    expect(displayUser(null, null)).toBe('—');
    expect(displayUser(null, null, 'User')).toBe('User');
  });

  it('clamps percentages', () => {
    expect(clampPercent(-5)).toBe(0);
    expect(clampPercent(55.5)).toBe(55.5);
    expect(clampPercent(180)).toBe(100);
    expect(clampPercent(Number.NaN)).toBe(0);
  });

  it('maps role codes to badge classes with a fallback', () => {
    expect(roleBadgeClass('SUPER_ADMIN')).toContain('amber');
    expect(roleBadgeClass('admin')).toContain('indigo');
    expect(roleBadgeClass('OPERATIONS')).toContain('sky');
    expect(roleBadgeClass('USER')).toContain('slate');
    expect(roleBadgeClass('CUSTOM_ROLE')).toContain('border-outline-variant');
    expect(roleBadgeClass(null)).toContain('border-outline-variant');
  });

  it('maps active status to pill classes and dots', () => {
    expect(statusPillClass(true)).toContain('emerald');
    expect(statusPillClass(false)).toContain('border-outline-variant');
    expect(statusDotClass(true)).toBe('bg-emerald-500');
    expect(statusDotClass(false)).toBe('bg-outline');
  });
});

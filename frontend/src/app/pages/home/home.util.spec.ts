import {
  activeRatePercent,
  barClass,
  formatPercent,
  greetingKeyForHour,
  greetingPeriodForHour,
  sumUserCounts,
} from './home.util';

describe('greetingPeriodForHour', () => {
  it('returns morning for hours 0 through 11', () => {
    expect(greetingPeriodForHour(0)).toBe('morning');
    expect(greetingPeriodForHour(8)).toBe('morning');
    expect(greetingPeriodForHour(11)).toBe('morning');
  });

  it('returns afternoon for hours 12 through 17', () => {
    expect(greetingPeriodForHour(12)).toBe('afternoon');
    expect(greetingPeriodForHour(17)).toBe('afternoon');
  });

  it('returns evening for hours 18 through 23', () => {
    expect(greetingPeriodForHour(18)).toBe('evening');
    expect(greetingPeriodForHour(23)).toBe('evening');
  });

  it('falls back to morning for out-of-range and invalid hours', () => {
    expect(greetingPeriodForHour(-1)).toBe('morning');
    expect(greetingPeriodForHour(24)).toBe('morning');
    expect(greetingPeriodForHour(Number.NaN)).toBe('morning');
  });
});

describe('greetingKeyForHour', () => {
  it('builds the matching translation key for each period', () => {
    expect(greetingKeyForHour(0)).toBe('home.greeting.morning');
    expect(greetingKeyForHour(12)).toBe('home.greeting.afternoon');
    expect(greetingKeyForHour(18)).toBe('home.greeting.evening');
  });

  it('uses the morning key for out-of-range hours', () => {
    expect(greetingKeyForHour(24)).toBe('home.greeting.morning');
    expect(greetingKeyForHour(-1)).toBe('home.greeting.morning');
  });
});

describe('activeRatePercent', () => {
  it('returns 0 when total is zero or negative', () => {
    expect(activeRatePercent(0, 0)).toBe(0);
    expect(activeRatePercent(5, 0)).toBe(0);
    expect(activeRatePercent(5, -1)).toBe(0);
  });

  it('rounds to the nearest integer', () => {
    expect(activeRatePercent(1, 3)).toBe(33);
    expect(activeRatePercent(2, 3)).toBe(67);
    expect(activeRatePercent(100, 100)).toBe(100);
  });

  it('clamps the result between 0 and 100', () => {
    expect(activeRatePercent(150, 100)).toBe(100);
    expect(activeRatePercent(-10, 100)).toBe(0);
  });
});

describe('formatPercent', () => {
  it('rounds to one decimal and strips trailing .0', () => {
    expect(formatPercent(0)).toBe('0%');
    expect(formatPercent(55.04)).toBe('55%');
    expect(formatPercent(55.55)).toBe('55.6%');
    expect(formatPercent(33.333)).toBe('33.3%');
    expect(formatPercent(100)).toBe('100%');
  });

  it('returns 0% for non-finite values', () => {
    expect(formatPercent(Number.NaN)).toBe('0%');
    expect(formatPercent(Number.POSITIVE_INFINITY)).toBe('0%');
  });
});

describe('barClass', () => {
  it('maps known role codes to bar colors', () => {
    expect(barClass('SUPER_ADMIN')).toBe('bg-amber-500');
    expect(barClass('ADMIN')).toBe('bg-indigo-500');
    expect(barClass('OPERATIONS')).toBe('bg-sky-500');
    expect(barClass('USER')).toBe('bg-slate-500');
  });

  it('normalizes casing and whitespace', () => {
    expect(barClass(' super_admin ')).toBe('bg-amber-500');
    expect(barClass('admin')).toBe('bg-indigo-500');
  });

  it('falls back for unknown or missing role codes', () => {
    expect(barClass('AUDITOR')).toBe('bg-primary-container');
    expect(barClass('')).toBe('bg-primary-container');
    expect(barClass(null)).toBe('bg-primary-container');
    expect(barClass(undefined)).toBe('bg-primary-container');
  });
});

describe('sumUserCounts', () => {
  it('returns 0 for an empty list', () => {
    expect(sumUserCounts([])).toBe(0);
  });

  it('sums user counts across items', () => {
    expect(sumUserCounts([{ userCount: 2 }, { userCount: 3 }, { userCount: 0 }])).toBe(5);
  });

  it('ignores non-finite counts', () => {
    expect(sumUserCounts([{ userCount: 4 }, { userCount: Number.NaN }])).toBe(4);
  });
});

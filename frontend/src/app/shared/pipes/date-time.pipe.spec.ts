import { AppDatePipe } from './date-time.pipe';

describe('AppDatePipe', () => {
  const pipe = new AppDatePipe();
  const iso = '2026-12-20T09:05:00Z';

  it('formats valid dates for vi and en locales', () => {
    const vi = pipe.transform(iso, 'vi', 'datetime');
    const en = pipe.transform(iso, 'en', 'datetime');

    expect(vi).not.toBe('—');
    expect(en).not.toBe('—');
    expect(vi).toMatch(/2026/);
    expect(en).toMatch(/2026/);
    expect(vi).not.toBe(en);
  });

  it('supports date and time modes', () => {
    const date = pipe.transform(iso, 'vi', 'date');
    const time = pipe.transform(iso, 'vi', 'time');

    expect(date).toMatch(/20\/12\/2026/);
    expect(time).toMatch(/\d{2}:\d{2}/);
    expect(date.length).toBeLessThan(pipe.transform(iso, 'vi', 'datetime').length);
  });

  it('returns an em dash for missing or invalid input', () => {
    expect(pipe.transform(null)).toBe('—');
    expect(pipe.transform(undefined)).toBe('—');
    expect(pipe.transform('')).toBe('—');
    expect(pipe.transform('not-a-date')).toBe('—');
  });

  it('accepts Date instances', () => {
    const output = pipe.transform(new Date(iso), 'en', 'date');
    expect(output).not.toBe('—');
    expect(output).toMatch(/2026/);
  });
});

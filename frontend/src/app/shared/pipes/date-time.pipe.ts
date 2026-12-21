import { Pipe, PipeTransform } from '@angular/core';

export type AppDateMode = 'datetime' | 'date' | 'time';

@Pipe({ name: 'appDate', standalone: true, pure: true })
export class AppDatePipe implements PipeTransform {
  transform(
    value: string | Date | null | undefined,
    lang: string = 'vi',
    mode: AppDateMode = 'datetime',
  ): string {
    if (!value) return '—';
    const date = value instanceof Date ? value : new Date(value);
    if (Number.isNaN(date.getTime())) return '—';

    const locale = lang === 'en' ? 'en-US' : 'vi-VN';
    const options: Intl.DateTimeFormatOptions =
      mode === 'date'
        ? { day: '2-digit', month: '2-digit', year: 'numeric' }
        : mode === 'time'
          ? { hour: '2-digit', minute: '2-digit' }
          : {
              day: '2-digit',
              month: '2-digit',
              year: 'numeric',
              hour: '2-digit',
              minute: '2-digit',
            };

    try {
      return new Intl.DateTimeFormat(locale, options).format(date);
    } catch {
      return date.toLocaleString();
    }
  }
}

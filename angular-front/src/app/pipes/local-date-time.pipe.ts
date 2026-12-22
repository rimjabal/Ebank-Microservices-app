import { formatDate } from '@angular/common';
import { Pipe, PipeTransform } from '@angular/core';

/**
 * Formats a date sent by the backend. Accepts an ISO string ("2026-12-19T10:15:30"),
 * epoch milliseconds, or the [year, month, day, hour, minute, second] array form.
 */
@Pipe({
  name: 'ldt',
  standalone: true,
})
export class LocalDateTimePipe implements PipeTransform {
  transform(value: unknown, format = 'dd/MM/yyyy HH:mm:ss'): string {
    if (value === null || value === undefined || value === '') {
      return '';
    }
    let date: Date;
    if (Array.isArray(value)) {
      const [y, m = 1, d = 1, h = 0, mi = 0, s = 0] = value as number[];
      date = new Date(y, m - 1, d, h, mi, s);
    } else if (typeof value === 'number' || typeof value === 'string') {
      date = new Date(value);
    } else {
      return '';
    }
    return isNaN(date.getTime()) ? String(value) : formatDate(date, format, 'en-US');
  }
}

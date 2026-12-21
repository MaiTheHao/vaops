import { HttpParams } from '@angular/common/http';

export type QueryValue = string | number | boolean | null | undefined;

export function toHttpParams(source: Record<string, QueryValue>): HttpParams {
  let params = new HttpParams();
  for (const [key, value] of Object.entries(source)) {
    if (value === null || value === undefined) continue;
    if (typeof value === 'string' && value.trim() === '') continue;
    params = params.set(key, String(value));
  }
  return params;
}

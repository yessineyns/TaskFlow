import { HttpParams } from '@angular/common/http';

/** Mirrors the backend's PageResponse. */
export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

/** Page number (from 0), size, and an optional Spring sort such as "name,asc". */
export interface PageRequest {
  page: number;
  size: number;
  sort?: string;
}

export const DEFAULT_PAGE_SIZE = 10;
export const PAGE_SIZE_OPTIONS = [10, 20, 50];

/** Builds query parameters, leaving out anything empty so the backend sees only real filters. */
export function toParams(
  values: Record<string, string | number | boolean | null | undefined>,
): HttpParams {
  let params = new HttpParams();
  for (const [key, value] of Object.entries(values)) {
    if (value !== null && value !== undefined && value !== '') {
      params = params.set(key, String(value));
    }
  }
  return params;
}

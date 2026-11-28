import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { AuthService } from './auth.service';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const token = auth.token();
  const outgoing = token && req.url.startsWith('/api/')
    ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } })
    : req;
  return next(outgoing).pipe(
    catchError((err: unknown) => {
      if (err instanceof HttpErrorResponse && err.status === 401 && !req.url.startsWith('/api/auth/login')) {
        auth.expire();
      }
      return throwError(() => err);
    }),
  );
};

/** Turns any failed call into text safe to show the user. */
export function errorText(err: unknown): string {
  if (err instanceof HttpErrorResponse) {
    const body = err.error as { message?: string; fields?: Record<string, string> } | null;
    if (body?.fields) {
      const first = Object.values(body.fields)[0];
      if (first) { return first; }
    }
    if (body?.message) { return body.message; }
    if (err.status === 0) { return 'Cannot reach the server. Check your connection and try again.'; }
    if (err.status === 429) { return 'Too many requests. Please wait a minute.'; }
  }
  return 'Something went wrong. Please try again.';
}

export function errorCode(err: unknown): string | null {
  if (err instanceof HttpErrorResponse) {
    return (err.error as { code?: string } | null)?.code ?? null;
  }
  return null;
}

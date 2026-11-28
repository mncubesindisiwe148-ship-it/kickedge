import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';

export const requireLogin: CanActivateFn = () => {
  const auth = inject(AuthService);
  return auth.loggedIn() ? true : inject(Router).parseUrl('/login');
};

export const requireAdmin: CanActivateFn = () => {
  const auth = inject(AuthService);
  if (!auth.loggedIn()) { return inject(Router).parseUrl('/login'); }
  const user = auth.user();
  // The profile may still be loading on a hard refresh; the API enforces ADMIN regardless.
  return user === null || user.role === 'ADMIN' ? true : inject(Router).parseUrl('/');
};

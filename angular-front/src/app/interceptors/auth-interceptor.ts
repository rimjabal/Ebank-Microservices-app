import { HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { from, switchMap } from 'rxjs';
import { AuthService } from '../services/auth';
import { GATEWAY_URL } from '../app.settings';

/** Adds the Keycloak access token to every request sent to the API gateway. */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  if (!req.url.startsWith(GATEWAY_URL)) {
    return next(req);
  }
  const auth = inject(AuthService);
  return from(auth.getToken()).pipe(
    switchMap((token) =>
      next(token ? req.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : req),
    ),
  );
};

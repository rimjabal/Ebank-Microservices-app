import { ApplicationConfig, inject, provideAppInitializer } from '@angular/core';
import { provideRouter } from '@angular/router';
import {provideHttpClient, withInterceptors} from '@angular/common/http';
import { routes } from './app.routes';
import {provideMarkdown} from 'ngx-markdown';
import {loadingInterceptorInterceptor} from './interceptors/loading-interceptor-interceptor';
import {authInterceptor} from './interceptors/auth-interceptor';
import {AuthService} from './services/auth';

export const appConfig: ApplicationConfig = {
  providers: [
    // Log in with Keycloak before the application renders anything.
    provideAppInitializer(() => inject(AuthService).init()),
    provideRouter(routes),
    provideHttpClient(withInterceptors([loadingInterceptorInterceptor, authInterceptor])),
    provideMarkdown(),

  ]
};

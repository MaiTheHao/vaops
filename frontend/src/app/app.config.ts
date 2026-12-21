import {
  ApplicationConfig,
  ErrorHandler,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
} from '@angular/core';
import { provideRouter } from '@angular/router';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideTranslateService } from '@ngx-translate/core';
import { provideTranslateHttpLoader } from '@ngx-translate/http-loader';

import { routes } from './app.routes';
import { AuthService } from './core/services/auth.service';
import { GlobalErrorHandler } from './core/error/handlers/global-error-handler';
import { httpErrorInterceptor } from './core/api/interceptors/http-error.interceptor';
import { AppConfigService } from './core/services/app-config.service';
import { SessionExpiryService } from './core/services/session-expiry.service';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes),
    provideHttpClient(withInterceptors([httpErrorInterceptor])),
    { provide: ErrorHandler, useClass: GlobalErrorHandler },
    provideTranslateService({
      loader: provideTranslateHttpLoader({
        prefix: '/assets/i18n/',
        suffix: '.json',
        useHttpBackend: true,
      }),
      lang: 'vi',
      fallbackLang: 'vi',
    }),
    provideAppInitializer(async () => {
      const configService = inject(AppConfigService);
      const authService = inject(AuthService);
      const sessionExpiry = inject(SessionExpiryService);

      sessionExpiry.startListening();

      await configService.loadConfig();
      await authService.restoreSession();
    }),
  ],
};

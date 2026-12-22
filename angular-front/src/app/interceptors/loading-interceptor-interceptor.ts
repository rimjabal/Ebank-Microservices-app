import { HttpContextToken, HttpInterceptorFn } from '@angular/common/http';
import {inject} from '@angular/core';
import {LoadingService} from '../services/loading';
import {finalize} from 'rxjs';

/** Background polling requests set this flag so they do not make the global spinner blink. */
export const SILENT = new HttpContextToken<boolean>(() => false);

export const loadingInterceptorInterceptor: HttpInterceptorFn = (req, next) => {
  if (req.context.get(SILENT)) {
    return next(req);
  }
  const loadingService = inject(LoadingService);
  loadingService.setLoading(true);
  return next(req).pipe(finalize(()=>{
    loadingService.setLoading(false)
  }));
};

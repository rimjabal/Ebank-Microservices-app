import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { CREDIT_API, NOTIFICATION_API } from '../app.settings';
import { SILENT } from '../interceptors/loading-interceptor-interceptor';
import {
  AppNotification,
  CreditDecision,
  CreditRequest,
  CreditStats,
  TelegramLinkCode,
  TelegramLinkStatus,
} from '../model/credit.model';

/** REST client of credit-service, through the API gateway. */
@Injectable({
  providedIn: 'root',
})
export class CreditApi {
  private readonly http = inject(HttpClient);

  private silent(): { context: HttpContext } {
    return { context: new HttpContext().set(SILENT, true) };
  }

  // ---- client
  deposit(amount: number, durationMonths: number): Observable<CreditRequest> {
    return this.http.post<CreditRequest>(CREDIT_API, { amount, durationMonths });
  }

  myRequests(): Observable<CreditRequest[]> {
    return this.http.get<CreditRequest[]>(`${CREDIT_API}/mine`, this.silent());
  }

  telegramLinkStatus(): Observable<TelegramLinkStatus> {
    return this.http.get<TelegramLinkStatus>(`${CREDIT_API}/telegram-link`, this.silent());
  }

  createTelegramLinkCode(): Observable<TelegramLinkCode> {
    return this.http.post<TelegramLinkCode>(`${CREDIT_API}/telegram-link/code`, {});
  }

  myNotifications(): Observable<AppNotification[]> {
    return this.http.get<AppNotification[]>(`${NOTIFICATION_API}/mine`, this.silent());
  }

  markNotificationRead(id: number): Observable<AppNotification> {
    return this.http.post<AppNotification>(`${NOTIFICATION_API}/${id}/read`, {}, this.silent());
  }

  // ---- advisor
  allRequests(): Observable<CreditRequest[]> {
    return this.http.get<CreditRequest[]>(CREDIT_API, this.silent());
  }

  decide(reference: string, decision: CreditDecision, motif: string): Observable<CreditRequest> {
    return this.http.post<CreditRequest>(`${CREDIT_API}/${reference}/decision`, { decision, motif });
  }

  replayDecisionEvent(reference: string): Observable<CreditRequest> {
    return this.http.post<CreditRequest>(`${CREDIT_API}/${reference}/decision/replay`, {});
  }

  stats(from: string, to: string): Observable<CreditStats> {
    let params = new HttpParams();
    if (from) {
      params = params.set('from', from);
    }
    if (to) {
      params = params.set('to', to);
    }
    return this.http.get<CreditStats>(`${CREDIT_API}/stats`, { params, ...this.silent() });
  }
}

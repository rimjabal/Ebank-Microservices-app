import { DecimalPipe } from '@angular/common';
import { HttpClient, HttpContext } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { catchError, of, switchMap, timer } from 'rxjs';
import { ANALYTICS_API, EBANK_API } from '../app.settings';
import { SILENT } from '../interceptors/loading-interceptor-interceptor';
import { Account } from '../model/account.model';
import { AnalyticsSummary, OperationType } from '../model/analytics.model';
import { LocalDateTimePipe } from '../pipes/local-date-time.pipe';
import { describeHttpError } from '../services/http-error';

/**
 * Real-time dashboard fed by Kafka Streams (analytics-service).
 * It is polled every two seconds, so the figures move as operations are processed.
 * The form at the top records operations in ebank-service, which publishes them to Kafka.
 */
@Component({
  selector: 'app-analytics-dashboard',
  standalone: true,
  imports: [FormsModule, DecimalPipe, LocalDateTimePipe],
  templateUrl: './analytics-dashboard.html',
})
export class AnalyticsDashboard {
  private readonly http = inject(HttpClient);
  private readonly silent = { context: new HttpContext().set(SILENT, true) };

  readonly summary = signal<AnalyticsSummary | null>(null);
  readonly accounts = signal<Account[]>([]);
  readonly error = signal('');
  readonly operationError = signal('');
  readonly operationInfo = signal('');
  readonly sending = signal(false);

  /** Account id -> short label with the customer id, for the tables. */
  readonly accountLabels = computed(() => {
    const labels: Record<string, string> = {};
    for (const account of this.accounts()) {
      if (account.id) {
        labels[account.id] = `${account.id.substring(0, 8)}… (client ${account.customerId})`;
      }
    }
    return labels;
  });

  accountId = '';
  type: OperationType = 'CREDIT';
  amount: number | null = null;

  constructor() {
    this.http.get<Account[]>(`${EBANK_API}/accounts`, this.silent).subscribe({
      next: (accounts) => {
        this.accounts.set(accounts);
        if (!this.accountId && accounts.length > 0 && accounts[0].id) {
          this.accountId = accounts[0].id;
        }
      },
      error: (err) => this.operationError.set(describeHttpError(err)),
    });

    timer(0, 2000)
      .pipe(
        switchMap(() =>
          this.http.get<AnalyticsSummary>(`${ANALYTICS_API}/summary?minutes=30`, this.silent).pipe(
            catchError((err) => {
              this.error.set(describeHttpError(err));
              return of(null);
            }),
          ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((summary) => {
        if (summary) {
          this.summary.set(summary);
          this.error.set('');
        }
      });
  }

  label(accountId: string): string {
    return this.accountLabels()[accountId] ?? accountId;
  }

  recordOperation(): void {
    if (!this.accountId || this.amount === null || this.amount <= 0) {
      return;
    }
    this.post(this.accountId, this.type, this.amount);
  }

  /** Handy for the demo: one random operation on a random account. */
  recordRandomOperation(): void {
    const accounts = this.accounts().filter((a) => !!a.id);
    if (accounts.length === 0) {
      return;
    }
    const account = accounts[Math.floor(Math.random() * accounts.length)];
    const type: OperationType = Math.random() < 0.5 ? 'DEBIT' : 'CREDIT';
    const amount = Math.round((50 + Math.random() * 950) * 100) / 100;
    this.post(account.id as string, type, amount);
  }

  private post(accountId: string, type: OperationType, amount: number): void {
    this.sending.set(true);
    this.operationError.set('');
    this.operationInfo.set('');
    this.http
      .post(`${EBANK_API}/accounts/${accountId}/operations`, { type, amount }, this.silent)
      .subscribe({
        next: () => {
          this.operationInfo.set(
            `${type === 'DEBIT' ? 'Débit' : 'Crédit'} de ${amount.toFixed(2)} enregistré sur ${this.label(accountId)}.`,
          );
          this.sending.set(false);
        },
        error: (err) => {
          this.operationError.set(describeHttpError(err));
          this.sending.set(false);
        },
      });
  }
}

import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { catchError, merge, of, Subject, switchMap, timer } from 'rxjs';
import { CreditStats } from '../model/credit.model';
import { CreditApi } from '../services/credit-api';
import { describeHttpError } from '../services/http-error';

/** Advisor dashboard: counts per status, average decision delay, filter on the deposit period. */
@Component({
  selector: 'app-advisor-dashboard',
  standalone: true,
  imports: [FormsModule],
  templateUrl: './advisor-dashboard.html',
})
export class AdvisorDashboard {
  private readonly api = inject(CreditApi);
  private readonly refresh$ = new Subject<void>();

  /** Deposit period, as yyyy-MM-dd strings (empty = no bound). */
  from = '';
  to = '';

  readonly stats = signal<CreditStats | null>(null);
  readonly error = signal('');

  constructor() {
    merge(timer(0, 4000), this.refresh$)
      .pipe(
        switchMap(() =>
          this.api.stats(this.from, this.to).pipe(
            catchError((err) => {
              this.error.set(describeHttpError(err));
              return of(null);
            }),
          ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((stats) => {
        if (stats) {
          this.stats.set(stats);
          this.error.set('');
        }
      });
  }

  applyFilter(): void {
    this.refresh$.next();
  }

  clearFilter(): void {
    this.from = '';
    this.to = '';
    this.refresh$.next();
  }

  /** Human-readable delay between deposit and decision. */
  formatDelay(stats: CreditStats): string {
    if (stats.acceptees + stats.refusees === 0) {
      return '—';
    }
    const seconds = stats.averageDecisionSeconds;
    if (seconds < 60) {
      return `${seconds.toFixed(0)} s`;
    }
    if (seconds < 3600) {
      return `${(seconds / 60).toFixed(1)} min`;
    }
    if (seconds < 86400) {
      return `${(seconds / 3600).toFixed(1)} h`;
    }
    return `${(seconds / 86400).toFixed(1)} j`;
  }
}

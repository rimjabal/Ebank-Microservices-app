import { DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { catchError, of, switchMap, timer } from 'rxjs';
import { CreditRequest, STATUS_BADGES, STATUS_LABELS } from '../model/credit.model';
import { LocalDateTimePipe } from '../pipes/local-date-time.pipe';
import { CreditApi } from '../services/credit-api';
import { describeHttpError } from '../services/http-error';
import { NotificationsService } from '../services/notifications';

/** Client space: own requests from both channels, refreshed automatically, plus notifications. */
@Component({
  selector: 'app-my-credits',
  standalone: true,
  imports: [DecimalPipe, LocalDateTimePipe, RouterLink],
  templateUrl: './my-credits.html',
})
export class MyCredits {
  private readonly api = inject(CreditApi);
  protected readonly notifications = inject(NotificationsService);

  protected readonly labels = STATUS_LABELS;
  protected readonly badges = STATUS_BADGES;

  readonly requests = signal<CreditRequest[] | null>(null);
  readonly error = signal('');

  constructor() {
    timer(0, 4000)
      .pipe(
        switchMap(() =>
          this.api.myRequests().pipe(
            catchError((err) => {
              this.error.set(describeHttpError(err));
              return of(null);
            }),
          ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((list) => {
        if (list) {
          this.requests.set(list);
          this.error.set('');
        }
      });
  }
}

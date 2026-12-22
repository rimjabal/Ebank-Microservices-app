import { DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { catchError, merge, of, Subject, switchMap, timer } from 'rxjs';
import { CreditDecision, CreditRequest, STATUS_BADGES, STATUS_LABELS } from '../model/credit.model';
import { LocalDateTimePipe } from '../pipes/local-date-time.pipe';
import { CreditApi } from '../services/credit-api';
import { describeHttpError } from '../services/http-error';

/** Advisor: every request from both channels, with accept / refuse. */
@Component({
  selector: 'app-advisor-credits',
  standalone: true,
  imports: [FormsModule, DecimalPipe, LocalDateTimePipe],
  templateUrl: './advisor-credits.html',
})
export class AdvisorCredits {
  private readonly api = inject(CreditApi);
  private readonly refresh$ = new Subject<void>();

  protected readonly labels = STATUS_LABELS;
  protected readonly badges = STATUS_BADGES;

  readonly requests = signal<CreditRequest[] | null>(null);
  readonly error = signal('');
  readonly info = signal('');
  readonly busy = signal(false);

  /** Request currently being decided, with the chosen decision. */
  readonly selected = signal<{ request: CreditRequest; decision: CreditDecision } | null>(null);
  motif = '';

  constructor() {
    merge(timer(0, 4000), this.refresh$)
      .pipe(
        switchMap(() =>
          this.api.allRequests().pipe(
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
        }
      });
  }

  open(request: CreditRequest, decision: CreditDecision): void {
    this.motif = '';
    this.error.set('');
    this.info.set('');
    this.selected.set({ request, decision });
  }

  cancel(): void {
    this.selected.set(null);
  }

  submit(): void {
    const current = this.selected();
    if (!current) {
      return;
    }
    if (current.decision === 'REFUSEE' && this.motif.trim() === '') {
      this.error.set('Un motif est obligatoire pour refuser une demande.');
      return;
    }
    this.busy.set(true);
    this.error.set('');
    this.api.decide(current.request.reference, current.decision, this.motif.trim()).subscribe({
      next: (updated) => {
        this.info.set(`Demande ${updated.reference} : ${this.labels[updated.status].toLowerCase()}.`);
        this.selected.set(null);
        this.busy.set(false);
        this.refresh$.next();
      },
      error: (err) => {
        this.error.set(describeHttpError(err));
        this.busy.set(false);
        this.refresh$.next();
      },
    });
  }

  /** Demo of the Notifications extension: the same decision event is sent a second time. */
  replay(request: CreditRequest): void {
    this.error.set('');
    this.info.set('');
    this.api.replayDecisionEvent(request.reference).subscribe({
      next: () =>
        this.info.set(
          `Événement de décision de ${request.reference} renvoyé : le client ne doit toujours voir qu'une seule notification.`,
        ),
      error: (err) => this.error.set(describeHttpError(err)),
    });
  }
}

import { DecimalPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { CreditRequest } from '../model/credit.model';
import { CreditApi } from '../services/credit-api';
import { describeHttpError } from '../services/http-error';

type Step = 'form' | 'confirm' | 'done';

/** Client: enter amount and duration, confirm, then receive the reference of the request. */
@Component({
  selector: 'app-credit-new',
  standalone: true,
  imports: [FormsModule, DecimalPipe, RouterLink],
  templateUrl: './credit-new.html',
})
export class CreditNew {
  private readonly api = inject(CreditApi);

  amount: number | null = null;
  durationMonths: number | null = null;

  readonly step = signal<Step>('form');
  readonly sending = signal(false);
  readonly error = signal('');
  readonly created = signal<CreditRequest | null>(null);

  get valid(): boolean {
    return (
      this.amount !== null &&
      this.amount > 0 &&
      this.durationMonths !== null &&
      Number.isInteger(this.durationMonths) &&
      this.durationMonths > 0 &&
      this.durationMonths <= 360
    );
  }

  review(): void {
    this.error.set('');
    if (this.valid) {
      this.step.set('confirm');
    }
  }

  back(): void {
    this.step.set('form');
  }

  confirm(): void {
    if (!this.valid || this.amount === null || this.durationMonths === null) {
      return;
    }
    this.sending.set(true);
    this.error.set('');
    this.api.deposit(this.amount, this.durationMonths).subscribe({
      next: (request) => {
        this.created.set(request);
        this.step.set('done');
        this.sending.set(false);
      },
      error: (err) => {
        this.error.set(describeHttpError(err));
        this.sending.set(false);
      },
    });
  }

  reset(): void {
    this.amount = null;
    this.durationMonths = null;
    this.created.set(null);
    this.error.set('');
    this.step.set('form');
  }
}

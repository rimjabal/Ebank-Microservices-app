import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { catchError, of, switchMap, timer } from 'rxjs';
import { TelegramLinkCode, TelegramLinkStatus } from '../model/credit.model';
import { LocalDateTimePipe } from '../pipes/local-date-time.pipe';
import { CreditApi } from '../services/credit-api';
import { describeHttpError } from '../services/http-error';

/**
 * Client: associates a Telegram chat with the authenticated E-Bank identity.
 * The one-time code generated here is typed in the chat ("/link 123456").
 */
@Component({
  selector: 'app-telegram-link',
  standalone: true,
  imports: [LocalDateTimePipe],
  templateUrl: './telegram-link.html',
})
export class TelegramLink {
  private readonly api = inject(CreditApi);

  readonly status = signal<TelegramLinkStatus | null>(null);
  readonly code = signal<TelegramLinkCode | null>(null);
  readonly error = signal('');
  readonly generating = signal(false);

  constructor() {
    // Polling shows "associé" as soon as the client has sent the code to the bot.
    timer(0, 3000)
      .pipe(
        switchMap(() => this.api.telegramLinkStatus().pipe(catchError(() => of(null)))),
        takeUntilDestroyed(),
      )
      .subscribe((status) => {
        if (status) {
          this.status.set(status);
        }
      });
  }

  generate(): void {
    this.generating.set(true);
    this.error.set('');
    this.api.createTelegramLinkCode().subscribe({
      next: (code) => {
        this.code.set(code);
        this.generating.set(false);
      },
      error: (err) => {
        this.error.set(describeHttpError(err));
        this.generating.set(false);
      },
    });
  }
}

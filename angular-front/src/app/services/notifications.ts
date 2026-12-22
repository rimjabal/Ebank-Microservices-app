import { computed, inject, Injectable, signal } from '@angular/core';
import { catchError, of, switchMap, timer } from 'rxjs';
import { AppNotification } from '../model/credit.model';
import { AuthService } from './auth';
import { CreditApi } from './credit-api';

/**
 * Extension "Notifications": informs the client as soon as an advisor has decided.
 * The server stores one notification per decision event; on top of that, the SPA remembers the
 * event ids it has already displayed, so a notification never pops up twice.
 */
@Injectable({
  providedIn: 'root',
})
export class NotificationsService {
  private readonly api = inject(CreditApi);
  private readonly auth = inject(AuthService);

  private readonly displayedEventIds = new Set<string>();
  private started = false;

  readonly notifications = signal<AppNotification[]>([]);
  readonly toasts = signal<AppNotification[]>([]);
  readonly unreadCount = computed(() => this.notifications().filter((n) => !n.readAt).length);

  /** Starts polling; does nothing for users who are not clients. */
  start(): void {
    if (this.started || !this.auth.isClient()) {
      return;
    }
    this.started = true;
    timer(0, 4000)
      .pipe(switchMap(() => this.api.myNotifications().pipe(catchError(() => of(null)))))
      .subscribe((list) => {
        if (list) {
          this.onNotifications(list);
        }
      });
  }

  private onNotifications(list: AppNotification[]): void {
    this.notifications.set(list);
    const fresh = list.filter((n) => !n.readAt && !this.displayedEventIds.has(n.eventId));
    if (fresh.length > 0) {
      fresh.forEach((n) => this.displayedEventIds.add(n.eventId));
      this.toasts.update((current) => [...fresh, ...current]);
    }
  }

  /** Closes the toast and marks the notification as read on the server. */
  dismiss(notification: AppNotification): void {
    this.toasts.update((current) => current.filter((n) => n.id !== notification.id));
    this.api.markNotificationRead(notification.id).subscribe({
      next: (updated) =>
        this.notifications.update((current) => current.map((n) => (n.id === updated.id ? updated : n))),
      error: () => undefined,
    });
  }
}

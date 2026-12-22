export type CreditStatus = 'EN_ATTENTE' | 'ACCEPTEE' | 'REFUSEE';
export type CreditChannel = 'ANGULAR' | 'TELEGRAM';
export type CreditDecision = 'ACCEPTEE' | 'REFUSEE';

export interface CreditRequest {
  id: number;
  reference: string;
  customerId: number;
  amount: number;
  durationMonths: number;
  status: CreditStatus;
  channel: CreditChannel;
  telegramChatId?: string | null;
  decisionReason?: string | null;
  createdAt: string;
  decidedAt?: string | null;
  decidedBy?: string | null;
}

export interface CreditStats {
  enAttente: number;
  acceptees: number;
  refusees: number;
  total: number;
  averageDecisionDays: number;
  averageDecisionSeconds: number;
}

export interface TelegramLinkStatus {
  linked: boolean;
  telegramChatId: string | null;
  linkedAt: string | null;
}

export interface TelegramLinkCode {
  code: string;
  expiresAt: string;
}

export interface AppNotification {
  id: number;
  eventId: string;
  reference: string;
  status: CreditStatus;
  message: string;
  createdAt: string;
  readAt: string | null;
  deliveryCount: number;
}

export const STATUS_LABELS: Record<CreditStatus, string> = {
  EN_ATTENTE: 'En attente',
  ACCEPTEE: 'Acceptée',
  REFUSEE: 'Refusée',
};

export const STATUS_BADGES: Record<CreditStatus, string> = {
  EN_ATTENTE: 'text-bg-warning',
  ACCEPTEE: 'text-bg-success',
  REFUSEE: 'text-bg-danger',
};

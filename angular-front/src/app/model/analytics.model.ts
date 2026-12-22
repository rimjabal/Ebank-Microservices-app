export interface AccountStats {
  accountId: string;
  operationCount: number;
  debitCount: number;
  creditCount: number;
  totalDebits: number;
  totalCredits: number;
  lastOperationAt: number;
}

export interface WindowStats {
  accountId: string;
  windowStart: number;
  windowEnd: number;
  operationCount: number;
  totalDebits: number;
  totalCredits: number;
}

export interface AnalyticsSummary {
  streamsState: string;
  generatedAt: number;
  windowSeconds: number;
  operationCount: number;
  totalDebits: number;
  totalCredits: number;
  accounts: AccountStats[];
  windows: WindowStats[];
}

export type OperationType = 'DEBIT' | 'CREDIT';

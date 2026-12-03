import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API_BASE } from './api';

export interface RiskReason {
  count: number;
  amount: number;
}

export interface MoneyAtRisk {
  totalAmount: number;
  totalCount: number;
  withoutAmountCount: number;
  stalled: RiskReason;
  overdue: RiskReason;
  noNextStep: RiskReason;
}

export interface RecoveredBucket {
  count: number;
  amount: number;
  withoutAmountCount: number;
}

export interface MoneyRecovered {
  days: number;
  won: RecoveredBucket;
  advanced: RecoveredBucket;
}

@Injectable({ providedIn: 'root' })
export class MoneyApi {
  private readonly http = inject(HttpClient);

  atRisk() {
    return this.http.get<MoneyAtRisk>(`${API_BASE}/money/at-risk`);
  }

  recovered(days: number) {
    return this.http.get<MoneyRecovered>(`${API_BASE}/money/recovered`, {
      params: new HttpParams().set('days', days),
    });
  }
}
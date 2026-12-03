import { HttpClient } from '@angular/common/http';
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

@Injectable({ providedIn: 'root' })
export class MoneyApi {
  private readonly http = inject(HttpClient);

  atRisk() {
    return this.http.get<MoneyAtRisk>(`${API_BASE}/money/at-risk`);
  }
}
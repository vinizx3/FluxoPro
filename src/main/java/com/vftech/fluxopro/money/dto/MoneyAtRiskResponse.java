package com.vftech.fluxopro.money.dto;

import java.math.BigDecimal;

public record MoneyAtRiskResponse(
        BigDecimal totalAmount,
        int totalCount,
        int withoutAmountCount,
        Reason stalled,
        Reason overdue,
        Reason noNextStep) {

    public record Reason(int count, BigDecimal amount) {
        public static Reason empty() {
            return new Reason(0, BigDecimal.ZERO);
        }
    }
}

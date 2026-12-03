package com.vftech.fluxopro.money.dto;

import java.math.BigDecimal;

public record MoneyRecoveredResponse(int days, Bucket won, Bucket advanced) {

    public record Bucket(int count, BigDecimal amount, int withoutAmountCount) {
        public static Bucket empty() {
            return new Bucket(0, BigDecimal.ZERO, 0);
        }
    }
}
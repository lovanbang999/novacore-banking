package com.novacore.banking.domain.exception;

import java.math.BigDecimal;

public class InsufficientFundsException extends RuntimeException {
    public InsufficientFundsException(String accountNumber, BigDecimal available, BigDecimal requested) {
        super(String.format(
            "Insufficient available balance on account %s: available=%s, requested=%s",
            accountNumber, available, requested
        ));
    }
}

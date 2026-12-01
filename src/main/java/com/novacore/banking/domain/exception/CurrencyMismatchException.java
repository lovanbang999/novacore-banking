package com.novacore.banking.domain.exception;

public class CurrencyMismatchException extends RuntimeException {
    public CurrencyMismatchException(String sourceCurrency, String destinationCurrency) {
        super(String.format(
            "Currency mismatch between source (%s) and destination (%s)",
            sourceCurrency, destinationCurrency
        ));
    }
}

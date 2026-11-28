package com.novacore.banking.domain.exception;

public class FxRateNotAvailableException extends RuntimeException {
    public FxRateNotAvailableException(String baseCurrency, String quoteCurrency) {
        super(String.format("FX rate not available for pair %s/%s", baseCurrency, quoteCurrency));
    }
}

package com.novacore.banking.application.dtos;

import java.math.BigDecimal;
import java.time.Instant;
import com.novacore.banking.domain.FxRate;

public record FxRateResponse(
    String baseCurrency,
    String quoteCurrency,
    BigDecimal rate,
    Instant effectiveAt
) {
    public static FxRateResponse fromEntity(FxRate fxRate) {
        return new FxRateResponse(
            fxRate.getBaseCurrency(),
            fxRate.getQuoteCurrency(),
            fxRate.getRate(),
            fxRate.getEffectiveAt()
        );
    }
}

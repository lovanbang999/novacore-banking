package com.novacore.banking.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.novacore.banking.application.dtos.FxRateResponse;
import com.novacore.banking.domain.FxRate;
import com.novacore.banking.domain.exception.FxRateNotAvailableException;
import com.novacore.banking.infrastructure.persistence.FxRateRepository;

@Service
@RequiredArgsConstructor
public class FxRateService {

    private static final int RATE_SCALE = 8;

    private final FxRateRepository fxRateRepository;

    @Transactional(readOnly = true)
    public FxRateResponse getExchangeRate(String base, String quote) {
        String baseCurrency = normalizeCurrency(base, "base");
        String quoteCurrency = normalizeCurrency(quote, "quote");

        if (baseCurrency.equals(quoteCurrency)) {
            return new FxRateResponse(
                baseCurrency,
                quoteCurrency,
                BigDecimal.ONE.setScale(RATE_SCALE, RoundingMode.HALF_UP),
                Instant.now()
            );
        }

        FxRate fxRate = fxRateRepository.findLatestRate(baseCurrency, quoteCurrency)
            .orElseThrow(() -> new FxRateNotAvailableException(baseCurrency, quoteCurrency));

        return FxRateResponse.fromEntity(fxRate);
    }

    private String normalizeCurrency(String currency, String fieldName) {
        if (currency == null || currency.isBlank()) {
            throw new IllegalArgumentException("Currency parameter '" + fieldName + "' must not be blank");
        }
        String normalized = currency.trim().toUpperCase(Locale.ROOT);
        if (normalized.length() != 3 || !normalized.chars().allMatch(Character::isLetter)) {
            throw new IllegalArgumentException("Currency parameter '" + fieldName + "' must be a 3-letter ISO code");
        }
        return normalized;
    }
}

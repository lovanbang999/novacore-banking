package com.novacore.banking.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.novacore.banking.application.dtos.FxRateResponse;
import com.novacore.banking.domain.FxRate;
import com.novacore.banking.domain.exception.FxRateNotAvailableException;
import com.novacore.banking.infrastructure.persistence.FxRateRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FxRateServiceTest {

    @Mock
    private FxRateRepository fxRateRepository;

    @InjectMocks
    private FxRateService fxRateService;

    @Test
    void getExchangeRate_returnsLatestRate_whenPairExists() {
        Instant effectiveAt = Instant.parse("2026-09-29T08:00:00Z");
        FxRate rate = FxRate.builder()
            .id(UUID.randomUUID())
            .baseCurrency("USD")
            .quoteCurrency("VND")
            .rate(new BigDecimal("25450.00000000"))
            .source("MANUAL")
            .effectiveAt(effectiveAt)
            .createdAt(effectiveAt)
            .build();

        when(fxRateRepository.findLatestRate("USD", "VND")).thenReturn(Optional.of(rate));

        FxRateResponse response = fxRateService.getExchangeRate(" usd ", "vnd");

        assertThat(response.baseCurrency()).isEqualTo("USD");
        assertThat(response.quoteCurrency()).isEqualTo("VND");
        assertThat(response.rate()).isEqualByComparingTo("25450.00000000");
        assertThat(response.effectiveAt()).isEqualTo(effectiveAt);
    }

    @Test
    void getExchangeRate_returnsUnityRate_whenBaseEqualsQuote() {
        FxRateResponse response = fxRateService.getExchangeRate("usd", "USD");

        assertThat(response.baseCurrency()).isEqualTo("USD");
        assertThat(response.quoteCurrency()).isEqualTo("USD");
        assertThat(response.rate()).isEqualByComparingTo("1.00000000");
        verifyNoInteractions(fxRateRepository);
    }

    @Test
    void getExchangeRate_throwsFxRateNotAvailableException_whenPairMissing() {
        when(fxRateRepository.findLatestRate("EUR", "JPY")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> fxRateService.getExchangeRate("EUR", "JPY"))
            .isInstanceOf(FxRateNotAvailableException.class)
            .hasMessageContaining("EUR/JPY");
    }

    @Test
    void getExchangeRate_throwsIllegalArgumentException_whenCurrencyInvalid() {
        assertThatThrownBy(() -> fxRateService.getExchangeRate("US", "VND"))
            .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(fxRateRepository);
    }
}

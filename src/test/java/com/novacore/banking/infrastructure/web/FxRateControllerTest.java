package com.novacore.banking.infrastructure.web;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.novacore.banking.application.FxRateService;
import com.novacore.banking.application.dtos.FxRateResponse;
import com.novacore.banking.domain.exception.FxRateNotAvailableException;
import com.novacore.banking.shared.exception.GlobalExceptionHandler;
import com.novacore.banking.shared.i18n.MessageHelper;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FxRateController.class)
@Import({GlobalExceptionHandler.class, MessageHelper.class})
class FxRateControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FxRateService fxRateService;

    @Test
    void getExchangeRate_returns200_whenPairFound() throws Exception {
        FxRateResponse response = new FxRateResponse(
            "USD",
            "VND",
            new BigDecimal("25450.00000000"),
            Instant.parse("2026-09-29T08:00:00Z")
        );

        when(fxRateService.getExchangeRate("USD", "VND")).thenReturn(response);

        mockMvc.perform(get("/api/v1/fx-rates").param("base", "USD").param("quote", "VND"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data.baseCurrency").value("USD"))
            .andExpect(jsonPath("$.data.quoteCurrency").value("VND"))
            .andExpect(jsonPath("$.data.rate").value(25450.0))
            .andExpect(jsonPath("$.data.effectiveAt").value("2026-09-29T08:00:00Z"));
    }

    @Test
    void getExchangeRate_returns422_whenRateMissing() throws Exception {
        when(fxRateService.getExchangeRate("EUR", "JPY"))
            .thenThrow(new FxRateNotAvailableException("EUR", "JPY"));

        mockMvc.perform(get("/api/v1/fx-rates").param("base", "EUR").param("quote", "JPY"))
            .andExpect(status().is(422))
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.code").value("error.fx_rate.not_available"));
    }

    @Test
    void getExchangeRate_returns400_whenCurrencyInvalid() throws Exception {
        when(fxRateService.getExchangeRate("US", "VND"))
            .thenThrow(new IllegalArgumentException("Currency parameter 'base' must be a 3-letter ISO code"));

        mockMvc.perform(get("/api/v1/fx-rates").param("base", "US").param("quote", "VND"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.code").value("error.invalid.argument"));
    }
}

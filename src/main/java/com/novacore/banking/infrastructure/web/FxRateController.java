package com.novacore.banking.infrastructure.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import com.novacore.banking.application.FxRateService;
import com.novacore.banking.application.dtos.FxRateResponse;
import com.novacore.banking.shared.response.ApiResponse;
import com.novacore.banking.shared.response.SuccessCode;

@RestController
@RequestMapping("/api/v1/fx-rates")
@RequiredArgsConstructor
@Tag(name = "FX Rate Inquiry", description = "APIs for querying latest foreign exchange rates")
public class FxRateController {

    private final FxRateService fxRateService;

    @GetMapping
    @Operation(
        summary = "Get latest exchange rate",
        description = "Retrieves the latest effective exchange rate for a base/quote currency pair"
    )
    public ResponseEntity<ApiResponse<FxRateResponse>> getExchangeRate(
        @Parameter(description = "3-letter ISO base currency code (e.g. USD)", example = "USD", required = true)
        @RequestParam String base,
        @Parameter(description = "3-letter ISO quote currency code (e.g. VND)", example = "VND", required = true)
        @RequestParam String quote
    ) {
        FxRateResponse response = fxRateService.getExchangeRate(base, quote);
        return ApiResponse.success(SuccessCode.FX_RATE_RETRIEVED, response);
    }
}

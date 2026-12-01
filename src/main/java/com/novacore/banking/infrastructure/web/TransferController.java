package com.novacore.banking.infrastructure.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.novacore.banking.application.TransferService;
import com.novacore.banking.application.dtos.ExecuteTransferCommand;
import com.novacore.banking.application.dtos.TransferResponse;
import com.novacore.banking.shared.response.ApiResponse;
import com.novacore.banking.shared.response.SuccessCode;

@RestController
@RequestMapping("/api/v1/transfers")
@RequiredArgsConstructor
@Tag(name = "Transfers", description = "APIs for executing atomic double-entry fund transfers")
public class TransferController {

    private final TransferService transferService;

    @PostMapping
    @Operation(
        summary = "Execute same-currency transfer",
        description = "Transfers funds atomically between two accounts in the same currency and posts balanced 2-leg ledger entries"
    )
    public ResponseEntity<ApiResponse<TransferResponse>> executeTransfer(
        @Valid @RequestBody ExecuteTransferCommand command
    ) {
        TransferResponse response = transferService.executeTransfer(command);
        return ApiResponse.success(SuccessCode.TRANSFER_EXECUTED, response);
    }
}

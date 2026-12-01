package com.novacore.banking.application.dtos;

import java.math.BigDecimal;
import com.novacore.banking.domain.Transaction;
import com.novacore.banking.domain.TransactionStatus;

public record TransferResponse(
    String referenceNumber,
    String sourceAccountNumber,
    String destinationAccountNumber,
    BigDecimal sourceAmount,
    String sourceCurrency,
    BigDecimal destinationAmount,
    String destinationCurrency,
    BigDecimal fxRateApplied,
    TransactionStatus status
) {
    public static TransferResponse fromEntity(
        Transaction transaction,
        String sourceAccountNumber,
        String destinationAccountNumber
    ) {
        return new TransferResponse(
            transaction.getReferenceNumber(),
            sourceAccountNumber,
            destinationAccountNumber,
            transaction.getSourceAmount(),
            transaction.getSourceCurrency(),
            transaction.getDestinationAmount(),
            transaction.getDestinationCurrency(),
            transaction.getFxRateApplied(),
            transaction.getStatus()
        );
    }
}

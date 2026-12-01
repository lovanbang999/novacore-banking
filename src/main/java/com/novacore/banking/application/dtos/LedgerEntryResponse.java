package com.novacore.banking.application.dtos;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import com.novacore.banking.domain.LedgerEntry;
import com.novacore.banking.domain.LedgerEntryType;

public record LedgerEntryResponse(
    UUID id,
    UUID transactionId,
    LedgerEntryType entryType,
    BigDecimal amount,
    String currency,
    BigDecimal runningBalance,
    String description,
    Instant createdAt
) {
    public static LedgerEntryResponse fromEntity(LedgerEntry entry) {
        return new LedgerEntryResponse(
            entry.getId(),
            entry.getTransactionId(),
            entry.getEntryType(),
            entry.getAmount(),
            entry.getCurrency(),
            entry.getRunningBalance(),
            entry.getDescription(),
            entry.getCreatedAt()
        );
    }
}

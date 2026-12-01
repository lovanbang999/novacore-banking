package com.novacore.banking.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.novacore.banking.application.dtos.ExecuteTransferCommand;
import com.novacore.banking.application.dtos.TransferResponse;
import com.novacore.banking.domain.Account;
import com.novacore.banking.domain.AccountStatus;
import com.novacore.banking.domain.HoldStatus;
import com.novacore.banking.domain.LedgerAccountRefType;
import com.novacore.banking.domain.LedgerEntry;
import com.novacore.banking.domain.LedgerEntryType;
import com.novacore.banking.domain.Transaction;
import com.novacore.banking.domain.TransactionStatus;
import com.novacore.banking.domain.exception.AccountNotFoundException;
import com.novacore.banking.domain.exception.CurrencyMismatchException;
import com.novacore.banking.domain.exception.InsufficientFundsException;
import com.novacore.banking.domain.exception.SelfTransferException;
import com.novacore.banking.infrastructure.persistence.AccountHoldingRepository;
import com.novacore.banking.infrastructure.persistence.AccountRepository;
import com.novacore.banking.infrastructure.persistence.LedgerEntryRepository;
import com.novacore.banking.infrastructure.persistence.TransactionRepository;

@Service
@RequiredArgsConstructor
public class TransferService {

    private static final DateTimeFormatter REF_DATE_FMT =
        DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

    private final AccountRepository accountRepository;
    private final AccountHoldingRepository accountHoldingRepository;
    private final TransactionRepository transactionRepository;
    private final LedgerEntryRepository ledgerEntryRepository;

    @Transactional
    public TransferResponse executeTransfer(ExecuteTransferCommand command) {
        String sourceNumber = command.sourceAccountNumber().trim();
        String destNumber = command.destinationAccountNumber().trim();

        if (sourceNumber.equalsIgnoreCase(destNumber)) {
            throw new SelfTransferException(sourceNumber);
        }

        Account sourceLookup = accountRepository.findByAccountNumber(sourceNumber)
            .orElseThrow(() -> new AccountNotFoundException(sourceNumber));
        Account destLookup = accountRepository.findByAccountNumber(destNumber)
            .orElseThrow(() -> new AccountNotFoundException(destNumber));

        // Deterministic lock ordering (min UUID first) to prevent deadlocks under concurrent transfers
        UUID sourceId = sourceLookup.getId();
        UUID destId = destLookup.getId();
        boolean sourceFirst = sourceId.compareTo(destId) <= 0;

        Account firstLocked = accountRepository.findByIdForUpdate(sourceFirst ? sourceId : destId)
            .orElseThrow(() -> new AccountNotFoundException(sourceFirst ? sourceNumber : destNumber));
        Account secondLocked = accountRepository.findByIdForUpdate(sourceFirst ? destId : sourceId)
            .orElseThrow(() -> new AccountNotFoundException(sourceFirst ? destNumber : sourceNumber));

        Account sourceAccount = sourceFirst ? firstLocked : secondLocked;
        Account destAccount = sourceFirst ? secondLocked : firstLocked;

        validateAccountStatuses(sourceAccount, destAccount);

        if (!sourceAccount.getCurrency().equals(destAccount.getCurrency())) {
            throw new CurrencyMismatchException(sourceAccount.getCurrency(), destAccount.getCurrency());
        }

        BigDecimal amount = command.amount().setScale(4, RoundingMode.HALF_UP);
        BigDecimal activeHolds = accountHoldingRepository.sumAmountByAccountIdAndStatus(
            sourceAccount.getId(), HoldStatus.ACTIVE
        );
        if (activeHolds == null) {
            activeHolds = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }

        BigDecimal availableBalance = sourceAccount.getCurrentBalance().subtract(activeHolds);
        if (availableBalance.compareTo(amount) < 0) {
            throw new InsufficientFundsException(sourceAccount.getAccountNumber(), availableBalance, amount);
        }

        sourceAccount.debit(amount);
        destAccount.credit(amount);
        accountRepository.save(sourceAccount);
        accountRepository.save(destAccount);

        Instant now = Instant.now();
        Transaction transaction = Transaction.builder()
            .referenceNumber(generateReferenceNumber(now))
            .sourceAccountId(sourceAccount.getId())
            .destinationAccountId(destAccount.getId())
            .sourceAmount(amount)
            .sourceCurrency(sourceAccount.getCurrency())
            .destinationAmount(amount)
            .destinationCurrency(destAccount.getCurrency())
            .fxRateApplied(null)
            .status(TransactionStatus.SETTLED)
            .completedAt(now)
            .build();
        Transaction savedTransaction = transactionRepository.save(transaction);

        LedgerEntry debitLeg = LedgerEntry.builder()
            .transactionId(savedTransaction.getId())
            .accountId(sourceAccount.getId())
            .accountRefType(LedgerAccountRefType.CUSTOMER)
            .entryType(LedgerEntryType.DEBIT)
            .amount(amount)
            .currency(sourceAccount.getCurrency())
            .runningBalance(sourceAccount.getCurrentBalance())
            .description("Transfer to " + destAccount.getAccountNumber())
            .build();

        LedgerEntry creditLeg = LedgerEntry.builder()
            .transactionId(savedTransaction.getId())
            .accountId(destAccount.getId())
            .accountRefType(LedgerAccountRefType.CUSTOMER)
            .entryType(LedgerEntryType.CREDIT)
            .amount(amount)
            .currency(destAccount.getCurrency())
            .runningBalance(destAccount.getCurrentBalance())
            .description("Transfer from " + sourceAccount.getAccountNumber())
            .build();

        ledgerEntryRepository.saveAll(List.of(debitLeg, creditLeg));

        return TransferResponse.fromEntity(
            savedTransaction,
            sourceAccount.getAccountNumber(),
            destAccount.getAccountNumber()
        );
    }

    private void validateAccountStatuses(Account source, Account destination) {
        if (source.getStatus() != AccountStatus.ACTIVE) {
            throw new IllegalStateException(
                "Source account must be ACTIVE for transfer. Current status: " + source.getStatus()
            );
        }
        if (destination.getStatus() != AccountStatus.ACTIVE && destination.getStatus() != AccountStatus.FROZEN) {
            throw new IllegalStateException(
                "Destination account must be ACTIVE or FROZEN. Current status: " + destination.getStatus()
            );
        }
    }

    private String generateReferenceNumber(Instant now) {
        String suffix = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        return "TXN-" + REF_DATE_FMT.format(now) + "-" + suffix;
    }
}

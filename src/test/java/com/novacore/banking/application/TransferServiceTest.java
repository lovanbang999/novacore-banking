package com.novacore.banking.application;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.novacore.banking.application.dtos.ExecuteTransferCommand;
import com.novacore.banking.application.dtos.TransferResponse;
import com.novacore.banking.domain.Account;
import com.novacore.banking.domain.AccountStatus;
import com.novacore.banking.domain.HoldStatus;
import com.novacore.banking.domain.LedgerEntry;
import com.novacore.banking.domain.LedgerEntryType;
import com.novacore.banking.domain.Transaction;
import com.novacore.banking.domain.TransactionStatus;
import com.novacore.banking.domain.exception.CurrencyMismatchException;
import com.novacore.banking.domain.exception.InsufficientFundsException;
import com.novacore.banking.domain.exception.SelfTransferException;
import com.novacore.banking.infrastructure.persistence.AccountHoldingRepository;
import com.novacore.banking.infrastructure.persistence.AccountRepository;
import com.novacore.banking.infrastructure.persistence.LedgerEntryRepository;
import com.novacore.banking.infrastructure.persistence.TransactionRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    private AccountRepository accountRepository;
    @Mock
    private AccountHoldingRepository accountHoldingRepository;
    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private LedgerEntryRepository ledgerEntryRepository;

    @InjectMocks
    private TransferService transferService;

    @Test
    void executeTransfer_locksInDeterministicOrder_updatesBalances_andPostsTwoLedgerLegs() {
        UUID smallerId = UUID.fromString("10000000-0000-0000-0000-000000000001");
        UUID largerId = UUID.fromString("20000000-0000-0000-0000-000000000002");

        // Source has larger UUID so we verify min(sourceId, destId) is locked first
        Account source = Account.builder()
            .id(largerId)
            .customerId(UUID.randomUUID())
            .accountNumber("ACC-VND-111111")
            .currency("VND")
            .status(AccountStatus.ACTIVE)
            .currentBalance(new BigDecimal("500000.0000"))
            .build();
        Account dest = Account.builder()
            .id(smallerId)
            .customerId(UUID.randomUUID())
            .accountNumber("ACC-VND-222222")
            .currency("VND")
            .status(AccountStatus.ACTIVE)
            .currentBalance(new BigDecimal("100000.0000"))
            .build();

        when(accountRepository.findByAccountNumber("ACC-VND-111111")).thenReturn(Optional.of(source));
        when(accountRepository.findByAccountNumber("ACC-VND-222222")).thenReturn(Optional.of(dest));
        when(accountRepository.findByIdForUpdate(smallerId)).thenReturn(Optional.of(dest));
        when(accountRepository.findByIdForUpdate(largerId)).thenReturn(Optional.of(source));
        when(accountHoldingRepository.sumAmountByAccountIdAndStatus(largerId, HoldStatus.ACTIVE))
            .thenReturn(new BigDecimal("50000.0000"));
        when(transactionRepository.save(any(Transaction.class))).thenAnswer(inv -> {
            Transaction t = inv.getArgument(0);
            return Transaction.builder()
                .id(UUID.randomUUID())
                .referenceNumber(t.getReferenceNumber())
                .sourceAccountId(t.getSourceAccountId())
                .destinationAccountId(t.getDestinationAccountId())
                .sourceAmount(t.getSourceAmount())
                .sourceCurrency(t.getSourceCurrency())
                .destinationAmount(t.getDestinationAmount())
                .destinationCurrency(t.getDestinationCurrency())
                .fxRateApplied(t.getFxRateApplied())
                .status(t.getStatus())
                .completedAt(t.getCompletedAt())
                .build();
        });

        TransferResponse response = transferService.executeTransfer(
            new ExecuteTransferCommand("ACC-VND-111111", "ACC-VND-222222", new BigDecimal("200000.0000"))
        );

        InOrder lockOrder = inOrder(accountRepository);
        lockOrder.verify(accountRepository).findByIdForUpdate(smallerId);
        lockOrder.verify(accountRepository).findByIdForUpdate(largerId);

        assertThat(source.getCurrentBalance()).isEqualByComparingTo("300000.0000");
        assertThat(dest.getCurrentBalance()).isEqualByComparingTo("300000.0000");
        assertThat(response.status()).isEqualTo(TransactionStatus.SETTLED);
        assertThat(response.fxRateApplied()).isNull();
        assertThat(response.referenceNumber()).startsWith("TXN-");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<LedgerEntry>> ledgerCaptor = ArgumentCaptor.forClass(List.class);
        verify(ledgerEntryRepository).saveAll(ledgerCaptor.capture());
        List<LedgerEntry> legs = ledgerCaptor.getValue();
        assertThat(legs).hasSize(2);
        assertThat(legs.get(0).getEntryType()).isEqualTo(LedgerEntryType.DEBIT);
        assertThat(legs.get(0).getRunningBalance()).isEqualByComparingTo("300000.0000");
        assertThat(legs.get(1).getEntryType()).isEqualTo(LedgerEntryType.CREDIT);
        assertThat(legs.get(1).getRunningBalance()).isEqualByComparingTo("300000.0000");
    }

    @Test
    void executeTransfer_throwsSelfTransferException_whenAccountsMatch() {
        assertThatThrownBy(() -> transferService.executeTransfer(
            new ExecuteTransferCommand("ACC-VND-111111", "acc-vnd-111111", new BigDecimal("1000.0000"))
        )).isInstanceOf(SelfTransferException.class);
        verifyNoInteractions(accountRepository);
    }

    @Test
    void executeTransfer_throwsInsufficientFundsException_whenHoldsReduceAvailableBalance() {
        UUID sourceId = UUID.randomUUID();
        UUID destId = UUID.randomUUID();
        Account source = Account.builder()
            .id(sourceId)
            .customerId(UUID.randomUUID())
            .accountNumber("ACC-VND-111111")
            .currency("VND")
            .status(AccountStatus.ACTIVE)
            .currentBalance(new BigDecimal("250000.0000"))
            .build();
        Account dest = Account.builder()
            .id(destId)
            .customerId(UUID.randomUUID())
            .accountNumber("ACC-VND-222222")
            .currency("VND")
            .status(AccountStatus.ACTIVE)
            .currentBalance(BigDecimal.ZERO.setScale(4))
            .build();

        when(accountRepository.findByAccountNumber("ACC-VND-111111")).thenReturn(Optional.of(source));
        when(accountRepository.findByAccountNumber("ACC-VND-222222")).thenReturn(Optional.of(dest));
        when(accountRepository.findByIdForUpdate(sourceId)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdForUpdate(destId)).thenReturn(Optional.of(dest));
        when(accountHoldingRepository.sumAmountByAccountIdAndStatus(sourceId, HoldStatus.ACTIVE))
            .thenReturn(new BigDecimal("100000.0000")); // available = 150,000 < 200,000

        assertThatThrownBy(() -> transferService.executeTransfer(
            new ExecuteTransferCommand("ACC-VND-111111", "ACC-VND-222222", new BigDecimal("200000.0000"))
        )).isInstanceOf(InsufficientFundsException.class);
        verifyNoInteractions(transactionRepository, ledgerEntryRepository);
    }

    @Test
    void executeTransfer_throwsCurrencyMismatchException_whenCurrenciesDiffer() {
        UUID sourceId = UUID.randomUUID();
        UUID destId = UUID.randomUUID();
        Account source = Account.builder()
            .id(sourceId)
            .customerId(UUID.randomUUID())
            .accountNumber("ACC-USD-111111")
            .currency("USD")
            .status(AccountStatus.ACTIVE)
            .currentBalance(new BigDecimal("1000.0000"))
            .build();
        Account dest = Account.builder()
            .id(destId)
            .customerId(UUID.randomUUID())
            .accountNumber("ACC-VND-222222")
            .currency("VND")
            .status(AccountStatus.ACTIVE)
            .currentBalance(BigDecimal.ZERO.setScale(4))
            .build();

        when(accountRepository.findByAccountNumber("ACC-USD-111111")).thenReturn(Optional.of(source));
        when(accountRepository.findByAccountNumber("ACC-VND-222222")).thenReturn(Optional.of(dest));
        when(accountRepository.findByIdForUpdate(sourceId)).thenReturn(Optional.of(source));
        when(accountRepository.findByIdForUpdate(destId)).thenReturn(Optional.of(dest));

        assertThatThrownBy(() -> transferService.executeTransfer(
            new ExecuteTransferCommand("ACC-USD-111111", "ACC-VND-222222", new BigDecimal("100.0000"))
        )).isInstanceOf(CurrencyMismatchException.class);
    }
}

package com.novacore.banking.infrastructure.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import com.novacore.banking.domain.LedgerAccountRefType;
import com.novacore.banking.domain.LedgerEntry;

public interface LedgerEntryRepository extends JpaRepository<LedgerEntry, UUID> {

    List<LedgerEntry> findByAccountRefTypeAndAccountIdOrderByCreatedAtAsc(
        LedgerAccountRefType accountRefType,
        UUID accountId
    );
}

package com.novacore.banking.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import com.novacore.banking.domain.FxRate;

public interface FxRateRepository extends JpaRepository<FxRate, UUID> {

    Optional<FxRate> findFirstByBaseCurrencyAndQuoteCurrencyOrderByEffectiveAtDesc(
        String baseCurrency,
        String quoteCurrency
    );

    default Optional<FxRate> findLatestRate(String baseCurrency, String quoteCurrency) {
        return findFirstByBaseCurrencyAndQuoteCurrencyOrderByEffectiveAtDesc(baseCurrency, quoteCurrency);
    }
}

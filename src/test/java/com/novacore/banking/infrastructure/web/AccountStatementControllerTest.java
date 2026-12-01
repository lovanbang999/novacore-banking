package com.novacore.banking.infrastructure.web;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.novacore.banking.application.AccountService;
import com.novacore.banking.application.dtos.LedgerEntryResponse;
import com.novacore.banking.domain.LedgerEntryType;
import com.novacore.banking.shared.exception.GlobalExceptionHandler;
import com.novacore.banking.shared.i18n.MessageHelper;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AccountController.class)
@Import({GlobalExceptionHandler.class, MessageHelper.class})
class AccountStatementControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AccountService accountService;

    @Test
    void getAccountStatement_returns200_withChronologicalEntries() throws Exception {
        List<LedgerEntryResponse> entries = List.of(
            new LedgerEntryResponse(
                UUID.randomUUID(),
                UUID.randomUUID(),
                LedgerEntryType.DEBIT,
                new BigDecimal("200000.0000"),
                "VND",
                new BigDecimal("300000.0000"),
                "Transfer to ACC-VND-222222",
                Instant.parse("2026-11-29T10:00:00Z")
            )
        );

        when(accountService.getAccountStatement("ACC-VND-111111")).thenReturn(entries);

        mockMvc.perform(get("/api/v1/accounts/ACC-VND-111111/statement"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data[0].entryType").value("DEBIT"))
            .andExpect(jsonPath("$.data[0].runningBalance").value(300000.0));
    }
}

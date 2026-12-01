package com.novacore.banking.infrastructure.web;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import com.novacore.banking.application.TransferService;
import com.novacore.banking.application.dtos.TransferResponse;
import com.novacore.banking.domain.TransactionStatus;
import com.novacore.banking.domain.exception.InsufficientFundsException;
import com.novacore.banking.domain.exception.SelfTransferException;
import com.novacore.banking.shared.exception.GlobalExceptionHandler;
import com.novacore.banking.shared.i18n.MessageHelper;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TransferController.class)
@Import({GlobalExceptionHandler.class, MessageHelper.class})
class TransferControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TransferService transferService;

    @Test
    void executeTransfer_returns201_whenSettled() throws Exception {
        TransferResponse response = new TransferResponse(
            "TXN-20261129-ABC12345",
            "ACC-VND-111111",
            "ACC-VND-222222",
            new BigDecimal("200000.0000"),
            "VND",
            new BigDecimal("200000.0000"),
            "VND",
            null,
            TransactionStatus.SETTLED
        );

        when(transferService.executeTransfer(any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/transfers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "sourceAccountNumber": "ACC-VND-111111",
                      "destinationAccountNumber": "ACC-VND-222222",
                      "amount": 200000.0000
                    }
                    """))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.success").value(true))
            .andExpect(jsonPath("$.data.referenceNumber").value("TXN-20261129-ABC12345"))
            .andExpect(jsonPath("$.data.status").value("SETTLED"));
    }

    @Test
    void executeTransfer_returns422_whenSelfTransfer() throws Exception {
        when(transferService.executeTransfer(any()))
            .thenThrow(new SelfTransferException("ACC-VND-111111"));

        mockMvc.perform(post("/api/v1/transfers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "sourceAccountNumber": "ACC-VND-111111",
                      "destinationAccountNumber": "ACC-VND-111111",
                      "amount": 200000.0000
                    }
                    """))
            .andExpect(status().is(422))
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.code").value("error.transfer.self_transfer"));
    }

    @Test
    void executeTransfer_returns422_whenInsufficientFunds() throws Exception {
        when(transferService.executeTransfer(any()))
            .thenThrow(new InsufficientFundsException("ACC-VND-111111", BigDecimal.ZERO, new BigDecimal("200000")));

        mockMvc.perform(post("/api/v1/transfers")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "sourceAccountNumber": "ACC-VND-111111",
                      "destinationAccountNumber": "ACC-VND-222222",
                      "amount": 200000.0000
                    }
                    """))
            .andExpect(status().is(422))
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.code").value("error.transfer.insufficient_funds"));
    }
}

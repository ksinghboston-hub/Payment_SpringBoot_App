package com.wex.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.wex.payment.client.TreasuryApiClient;
import com.wex.payment.dto.TransactionRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentApplicationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    // Mocked so tests don't depend on the external Treasury API being available
    @MockBean
    private TreasuryApiClient treasuryApiClient;

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    @DisplayName("Full flow: store a transaction then retrieve it with currency conversion")
    void fullFlow_storeAndRetrieveWithConversion() throws Exception {
        TransactionRequest request = new TransactionRequest();
        request.setDescription("Business travel");
        request.setTransactionDate(LocalDate.of(2024, 3, 15));
        request.setPurchaseAmount(new BigDecimal("200.00"));

        MvcResult createResult = mockMvc.perform(
                        post("/api/transactions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.description").value("Business travel"))
                .andExpect(jsonPath("$.purchaseAmount").value(200.00))
                .andReturn();

        String transactionId = objectMapper.readTree(
                createResult.getResponse().getContentAsString()).get("id").asText();

        when(treasuryApiClient.getExchangeRate(eq("Euro"), any(LocalDate.class)))
                .thenReturn(new BigDecimal("0.920"));

        mockMvc.perform(
                        get("/api/transactions/" + transactionId)
                                .param("currency", "Euro")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(transactionId))
                .andExpect(jsonPath("$.description").value("Business travel"))
                .andExpect(jsonPath("$.originalAmountUsd").value(200.00))
                .andExpect(jsonPath("$.exchangeRate").value(0.920))
                // 200.00 × 0.920 = 184.00
                .andExpect(jsonPath("$.convertedAmount").value(184.00))
                .andExpect(jsonPath("$.targetCurrency").value("Euro"));
    }

    @Test
    @DisplayName("Store transaction: empty description returns 400")
    void storeTransaction_emptyDescription_returns400() throws Exception {
        String invalidJson = """
                {
                    "description": "",
                    "transactionDate": "2024-03-15",
                    "purchaseAmount": 50.00
                }
                """;

        mockMvc.perform(
                        post("/api/transactions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(invalidJson)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Validation Failed"));
    }

    @Test
    @DisplayName("Retrieve transaction: unknown ID returns 404")
    void getTransaction_unknownId_returns404() throws Exception {
        mockMvc.perform(
                        get("/api/transactions/00000000-0000-0000-0000-000000000000")
                                .param("currency", "Euro")
                )
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    @Test
    @DisplayName("Retrieve transaction: no exchange rate within 6 months returns 422")
    void getTransaction_noExchangeRate_returns422() throws Exception {
        TransactionRequest request = new TransactionRequest();
        request.setDescription("Old purchase");
        request.setTransactionDate(LocalDate.of(2020, 1, 1));
        request.setPurchaseAmount(new BigDecimal("50.00"));

        MvcResult createResult = mockMvc.perform(
                        post("/api/transactions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isCreated())
                .andReturn();

        String transactionId = objectMapper.readTree(
                createResult.getResponse().getContentAsString()).get("id").asText();

        when(treasuryApiClient.getExchangeRate(any(), any())).thenReturn(null);

        mockMvc.perform(
                        get("/api/transactions/" + transactionId)
                                .param("currency", "Euro")
                )
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message", containsString("cannot be converted")));
    }
}

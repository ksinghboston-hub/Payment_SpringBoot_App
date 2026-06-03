package com.wex.payment.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.wex.payment.dto.ConvertedTransactionResponse;
import com.wex.payment.dto.TransactionRequest;
import com.wex.payment.dto.TransactionResponse;
import com.wex.payment.exception.ResourceNotFoundException;
import com.wex.payment.service.TransactionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(TransactionController.class)
class TransactionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TransactionService transactionService;

    private ObjectMapper objectMapper;
    private UUID testId;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        testId = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
    }

    @Test
    @DisplayName("POST /api/transactions: valid request should return 201 Created")
    void storeTransaction_validRequest_returns201() throws Exception {
        TransactionRequest request = new TransactionRequest();
        request.setDescription("Office supplies");
        request.setTransactionDate(LocalDate.of(2024, 3, 15));
        request.setPurchaseAmount(new BigDecimal("42.50"));

        TransactionResponse serviceResponse = new TransactionResponse(
                testId, "Office supplies", LocalDate.of(2024, 3, 15), new BigDecimal("42.50"));

        when(transactionService.storeTransaction(any(TransactionRequest.class))).thenReturn(serviceResponse);

        mockMvc.perform(
                        post("/api/transactions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(testId.toString()))
                .andExpect(jsonPath("$.description").value("Office supplies"))
                .andExpect(jsonPath("$.purchaseAmount").value(42.50));
    }

    @Test
    @DisplayName("POST /api/transactions: missing description should return 400 Bad Request")
    void storeTransaction_missingDescription_returns400() throws Exception {
        TransactionRequest request = new TransactionRequest();
        request.setTransactionDate(LocalDate.of(2024, 3, 15));
        request.setPurchaseAmount(new BigDecimal("42.50"));

        mockMvc.perform(
                        post("/api/transactions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/transactions: description over 50 chars should return 400 Bad Request")
    void storeTransaction_descriptionTooLong_returns400() throws Exception {
        TransactionRequest request = new TransactionRequest();
        request.setDescription("A".repeat(51));
        request.setTransactionDate(LocalDate.of(2024, 3, 15));
        request.setPurchaseAmount(new BigDecimal("42.50"));

        mockMvc.perform(
                        post("/api/transactions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /api/transactions: negative purchase amount should return 400 Bad Request")
    void storeTransaction_negativeAmount_returns400() throws Exception {
        TransactionRequest request = new TransactionRequest();
        request.setDescription("Office supplies");
        request.setTransactionDate(LocalDate.of(2024, 3, 15));
        request.setPurchaseAmount(new BigDecimal("-1.00"));

        mockMvc.perform(
                        post("/api/transactions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(request))
                )
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /api/transactions/{id}: valid request should return 200 with converted data")
    void getConvertedTransaction_validRequest_returns200() throws Exception {
        ConvertedTransactionResponse serviceResponse = new ConvertedTransactionResponse(
                testId,
                "Office supplies",
                LocalDate.of(2024, 3, 15),
                new BigDecimal("42.50"),
                new BigDecimal("0.915"),
                new BigDecimal("38.89"),
                "Euro"
        );

        when(transactionService.getConvertedTransaction(eq(testId), eq("Euro")))
                .thenReturn(serviceResponse);

        mockMvc.perform(
                        get("/api/transactions/" + testId)
                                .param("currency", "Euro")
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.originalAmountUsd").value(42.50))
                .andExpect(jsonPath("$.exchangeRate").value(0.915))
                .andExpect(jsonPath("$.convertedAmount").value(38.89))
                .andExpect(jsonPath("$.targetCurrency").value("Euro"));
    }

    @Test
    @DisplayName("GET /api/transactions/{id}: unknown transaction ID should return 404")
    void getConvertedTransaction_unknownId_returns404() throws Exception {
        when(transactionService.getConvertedTransaction(eq(testId), any()))
                .thenThrow(new ResourceNotFoundException("Transaction not found with id: " + testId));

        mockMvc.perform(
                        get("/api/transactions/" + testId)
                                .param("currency", "Euro")
                )
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /api/transactions/{id}: no exchange rate within 6 months should return 422")
    void getConvertedTransaction_noExchangeRate_returns422() throws Exception {
        when(transactionService.getConvertedTransaction(eq(testId), any()))
                .thenThrow(new IllegalArgumentException("Purchase cannot be converted to 'Euro': no exchange rate available within 6 months"));

        mockMvc.perform(
                        get("/api/transactions/" + testId)
                                .param("currency", "Euro")
                )
                .andExpect(status().isUnprocessableEntity());
    }
}

package com.wex.payment.service;

import com.wex.payment.client.TreasuryApiClient;
import com.wex.payment.dto.ConvertedTransactionResponse;
import com.wex.payment.dto.TransactionRequest;
import com.wex.payment.dto.TransactionResponse;
import com.wex.payment.exception.ResourceNotFoundException;
import com.wex.payment.model.Transaction;
import com.wex.payment.repository.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TransactionServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private TreasuryApiClient treasuryApiClient;

    @InjectMocks
    private TransactionService transactionService;

    private UUID testId;
    private Transaction savedTransaction;

    @BeforeEach
    void setUp() {
        testId = UUID.randomUUID();
        savedTransaction = new Transaction("Office supplies", LocalDate.of(2024, 3, 15), new BigDecimal("42.50"));
    }

    @Test
    @DisplayName("Store transaction: should save and return transaction with generated ID")
    void storeTransaction_shouldSaveAndReturnTransactionWithId() {
        TransactionRequest request = new TransactionRequest();
        request.setDescription("Office supplies");
        request.setTransactionDate(LocalDate.of(2024, 3, 15));
        request.setPurchaseAmount(new BigDecimal("42.50"));

        Transaction fakeDbResult = new Transaction("Office supplies", LocalDate.of(2024, 3, 15), new BigDecimal("42.50"));
        when(transactionRepository.save(any(Transaction.class))).thenReturn(fakeDbResult);

        TransactionResponse response = transactionService.storeTransaction(request);

        assertThat(response.getDescription()).isEqualTo("Office supplies");
        assertThat(response.getTransactionDate()).isEqualTo(LocalDate.of(2024, 3, 15));
        assertThat(response.getPurchaseAmount()).isEqualByComparingTo(new BigDecimal("42.50"));
        verify(transactionRepository, times(1)).save(any(Transaction.class));
    }

    @Test
    @DisplayName("Store transaction: purchase amount should be rounded to 2 decimal places")
    void storeTransaction_shouldRoundAmountToTwoDecimalPlaces() {
        TransactionRequest request = new TransactionRequest();
        request.setDescription("Test item");
        request.setTransactionDate(LocalDate.of(2024, 1, 1));
        request.setPurchaseAmount(new BigDecimal("10.999")); // rounds to 11.00

        when(transactionRepository.save(any(Transaction.class))).thenAnswer(invocation ->
                invocation.getArgument(0));

        transactionService.storeTransaction(request);

        verify(transactionRepository).save(argThat(t ->
                t.getPurchaseAmount().compareTo(new BigDecimal("11.00")) == 0
        ));
    }

    @Test
    @DisplayName("Get converted transaction: should return correct converted amount")
    void getConvertedTransaction_shouldReturnConvertedAmount() {
        when(transactionRepository.findById(testId)).thenReturn(Optional.of(savedTransaction));
        when(treasuryApiClient.getExchangeRate("Euro", LocalDate.of(2024, 3, 15)))
                .thenReturn(new BigDecimal("0.915"));

        ConvertedTransactionResponse response = transactionService.getConvertedTransaction(testId, "Euro");

        // 42.50 × 0.915 = 38.8875, rounded to 38.89
        assertThat(response.getOriginalAmountUsd()).isEqualByComparingTo(new BigDecimal("42.50"));
        assertThat(response.getExchangeRate()).isEqualByComparingTo(new BigDecimal("0.915"));
        assertThat(response.getConvertedAmount()).isEqualByComparingTo(new BigDecimal("38.89"));
        assertThat(response.getTargetCurrency()).isEqualTo("Euro");
    }

    @Test
    @DisplayName("Get converted transaction: should round converted amount to 2 decimal places")
    void getConvertedTransaction_shouldRoundConvertedAmountToTwoDecimalPlaces() {
        Transaction transaction = new Transaction("Test", LocalDate.of(2024, 1, 1), new BigDecimal("100.00"));
        when(transactionRepository.findById(testId)).thenReturn(Optional.of(transaction));
        when(treasuryApiClient.getExchangeRate(any(), any())).thenReturn(new BigDecimal("1.334"));

        ConvertedTransactionResponse response = transactionService.getConvertedTransaction(testId, "Canadian Dollar");

        // 100.00 × 1.334 = 133.40
        assertThat(response.getConvertedAmount()).isEqualByComparingTo(new BigDecimal("133.40"));
    }

    @Test
    @DisplayName("Get converted transaction: should throw ResourceNotFoundException when transaction not found")
    void getConvertedTransaction_whenTransactionNotFound_shouldThrowResourceNotFoundException() {
        when(transactionRepository.findById(testId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> transactionService.getConvertedTransaction(testId, "Euro"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining(testId.toString());
    }

    @Test
    @DisplayName("Get converted transaction: should throw IllegalArgumentException when no exchange rate available")
    void getConvertedTransaction_whenNoExchangeRateAvailable_shouldThrowIllegalArgumentException() {
        when(transactionRepository.findById(testId)).thenReturn(Optional.of(savedTransaction));
        when(treasuryApiClient.getExchangeRate(any(), any())).thenReturn(null);

        assertThatThrownBy(() -> transactionService.getConvertedTransaction(testId, "Obscure Currency"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("cannot be converted");
    }
}

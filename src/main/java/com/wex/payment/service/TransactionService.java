package com.wex.payment.service;

import com.wex.payment.client.TreasuryApiClient;
import com.wex.payment.dto.ConvertedTransactionResponse;
import com.wex.payment.dto.TransactionRequest;
import com.wex.payment.dto.TransactionResponse;
import com.wex.payment.exception.ResourceNotFoundException;
import com.wex.payment.model.Transaction;
import com.wex.payment.repository.TransactionRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;
    private final TreasuryApiClient treasuryApiClient;

    public TransactionService(TransactionRepository transactionRepository, TreasuryApiClient treasuryApiClient) {
        this.transactionRepository = transactionRepository;
        this.treasuryApiClient = treasuryApiClient;
    }

    public TransactionResponse storeTransaction(TransactionRequest request) {
        Transaction transaction = new Transaction();
        transaction.setDescription(request.getDescription());
        transaction.setTransactionDate(request.getTransactionDate());
        transaction.setPurchaseAmount(request.getPurchaseAmount().setScale(2, RoundingMode.HALF_UP));

        Transaction saved = transactionRepository.save(transaction);

        return new TransactionResponse(
                saved.getId(),
                saved.getDescription(),
                saved.getTransactionDate(),
                saved.getPurchaseAmount()
        );
    }

    public ConvertedTransactionResponse getConvertedTransaction(UUID id, String targetCurrency) {
        Transaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction not found with id: " + id));

        BigDecimal exchangeRate = treasuryApiClient.getExchangeRate(targetCurrency, transaction.getTransactionDate());

        if (exchangeRate == null) {
            throw new IllegalArgumentException(
                    "Purchase cannot be converted to '" + targetCurrency + "': " +
                    "no exchange rate available within 6 months of the purchase date.");
        }

        BigDecimal convertedAmount = transaction.getPurchaseAmount()
                .multiply(exchangeRate)
                .setScale(2, RoundingMode.HALF_UP);

        return new ConvertedTransactionResponse(
                transaction.getId(),
                transaction.getDescription(),
                transaction.getTransactionDate(),
                transaction.getPurchaseAmount(),
                exchangeRate,
                convertedAmount,
                targetCurrency
        );
    }
}

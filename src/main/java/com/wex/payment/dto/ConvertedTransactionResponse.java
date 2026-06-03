package com.wex.payment.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public class ConvertedTransactionResponse {

    private UUID id;
    private String description;
    private LocalDate transactionDate;
    private BigDecimal originalAmountUsd;
    private BigDecimal exchangeRate;
    private BigDecimal convertedAmount;
    private String targetCurrency;

    public ConvertedTransactionResponse(UUID id, String description, LocalDate transactionDate,
                                        BigDecimal originalAmountUsd, BigDecimal exchangeRate,
                                        BigDecimal convertedAmount, String targetCurrency) {
        this.id = id;
        this.description = description;
        this.transactionDate = transactionDate;
        this.originalAmountUsd = originalAmountUsd;
        this.exchangeRate = exchangeRate;
        this.convertedAmount = convertedAmount;
        this.targetCurrency = targetCurrency;
    }

    public UUID getId() { return id; }
    public String getDescription() { return description; }
    public LocalDate getTransactionDate() { return transactionDate; }
    public BigDecimal getOriginalAmountUsd() { return originalAmountUsd; }
    public BigDecimal getExchangeRate() { return exchangeRate; }
    public BigDecimal getConvertedAmount() { return convertedAmount; }
    public String getTargetCurrency() { return targetCurrency; }
}

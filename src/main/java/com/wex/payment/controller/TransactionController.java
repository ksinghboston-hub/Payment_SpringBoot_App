package com.wex.payment.controller;

import com.wex.payment.dto.ConvertedTransactionResponse;
import com.wex.payment.dto.TransactionRequest;
import com.wex.payment.dto.TransactionResponse;
import com.wex.payment.service.TransactionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    @PostMapping
    public ResponseEntity<TransactionResponse> storeTransaction(@Valid @RequestBody TransactionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(transactionService.storeTransaction(request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ConvertedTransactionResponse> getConvertedTransaction(
            @PathVariable UUID id,
            @RequestParam String currency) {
        return ResponseEntity.ok(transactionService.getConvertedTransaction(id, currency));
    }
}

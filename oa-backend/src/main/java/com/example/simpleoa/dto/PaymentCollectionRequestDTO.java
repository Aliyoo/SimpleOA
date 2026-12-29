package com.example.simpleoa.dto;

import lombok.Data;

import java.time.LocalDate;

@Data
public class PaymentCollectionRequestDTO {
    private Long projectId;
    private Long contractId;
    private Double amount;
    private LocalDate collectionDate;
    private String collectionMethod;
    private String paymentReference;
    private String remarks;
}

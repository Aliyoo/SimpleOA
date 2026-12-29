package com.example.simpleoa.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.Date;

@Data
public class PaymentCollectionResponseDTO {
    private Long id;
    private Long projectId;
    private String projectName;
    private Long contractId;
    private String contractName;
    private String contractClientName;
    private Double contractAmount;
    private String contractStatus;
    private Double amount;
    private LocalDate collectionDate;
    private String collectionMethod;
    private String paymentReference;
    private String status;
    private Boolean voided;
    private Boolean legacyUnlinked;
    private String remarks;
    private Long recordedById;
    private String recordedByName;
    private Date recordTime;
    private String voidReason;
    private Long voidedById;
    private String voidedByName;
    private Date voidTime;
    private Boolean overCollected;
}

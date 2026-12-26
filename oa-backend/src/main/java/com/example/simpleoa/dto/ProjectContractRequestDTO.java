package com.example.simpleoa.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class ProjectContractRequestDTO {
    private String name;
    private String clientName;
    private Double amount;
    private String status;
    private LocalDate signDate;
    private LocalDate planInitialAcceptanceDate;
    private String initialAcceptanceStatus;
    private LocalDate initialAcceptanceDate;
    private LocalDate planFinalAcceptanceDate;
    private String finalAcceptanceStatus;
    private LocalDate finalAcceptanceDate;
    private List<ContractPaymentTermDTO> paymentTerms;
}

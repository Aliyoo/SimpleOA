package com.example.simpleoa.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Data
public class ProjectContractResponseDTO {
    private Long id;
    private Long projectId;
    private String projectName;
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
    private Long createdById;
    private String createdByName;
    private Date createTime;
    private Double collectedAmount = 0.0;
    private Double pendingAmount;
    private Boolean overCollected = false;
    private List<ContractPaymentTermDTO> paymentTerms = new ArrayList<>();
}

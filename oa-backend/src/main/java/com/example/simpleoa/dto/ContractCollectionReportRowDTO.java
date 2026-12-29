package com.example.simpleoa.dto;

import lombok.Data;

import java.time.LocalDate;

@Data
public class ContractCollectionReportRowDTO {
    private Long contractId;
    private String contractName;
    private Long projectId;
    private String projectName;
    private String projectManagerName;
    private String clientName;
    private LocalDate signDate;
    private Double contractAmount;
    private Double totalCollectedAmount;
    private Double pendingAmount;
    private Double periodCollectedAmount;
    private Boolean overCollected;
    private Double overCollectedAmount;
}

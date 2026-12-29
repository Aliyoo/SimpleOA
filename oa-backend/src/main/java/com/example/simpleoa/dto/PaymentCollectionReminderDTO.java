package com.example.simpleoa.dto;

import lombok.Data;

import java.time.LocalDate;

@Data
public class PaymentCollectionReminderDTO {
    private Long termId;
    private Long contractId;
    private String contractName;
    private String clientName;
    private Long projectId;
    private String projectName;
    private String termName;
    private Integer termOrder;
    private Double plannedAmount;
    private LocalDate plannedDate;
    private Double contractAmount;
    private Double contractCollectedAmount;
    private Long daysLeft;
    private String status;
}

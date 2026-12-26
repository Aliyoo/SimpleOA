package com.example.simpleoa.dto;

import lombok.Data;

import java.time.LocalDate;

@Data
public class ContractPaymentTermDTO {
    private Long id;
    private String termName;
    private Double amount;
    private String condition;
    private LocalDate plannedDate;
    private Integer termOrder;
}

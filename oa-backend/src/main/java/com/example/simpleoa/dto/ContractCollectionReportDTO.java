package com.example.simpleoa.dto;

import lombok.Data;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
public class ContractCollectionReportDTO {
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer contractCount = 0;
    private Integer overCollectedCount = 0;
    private Double totalContractAmount = 0.0;
    private Double totalCollectedAmount = 0.0;
    private Double totalPendingAmount = 0.0;
    private Double totalPeriodCollectedAmount = 0.0;
    private List<ContractCollectionReportRowDTO> rows = new ArrayList<>();
}

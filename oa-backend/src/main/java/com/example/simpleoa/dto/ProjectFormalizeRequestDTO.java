package com.example.simpleoa.dto;

import lombok.Data;

import java.util.Date;

@Data
public class ProjectFormalizeRequestDTO {
    private String name;
    private String description;
    private Date startDate;
    private Date endDate;
    private String priority;
    private String type;
    private Double totalBudget;
    private Long managerId;
}

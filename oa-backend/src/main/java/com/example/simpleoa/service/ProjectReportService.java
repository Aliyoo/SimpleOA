package com.example.simpleoa.service;

import com.example.simpleoa.model.User;

import java.time.LocalDate;
import java.util.Map;

public interface ProjectReportService {
    Map<String, Object> getProjectHrCostReport(Long projectId, LocalDate startDate, LocalDate endDate, User currentUser);

    Map<String, Object> getProjectExpenseReport(Long projectId, LocalDate startDate, LocalDate endDate, User currentUser);

    byte[] exportProjectReportExcel(Long projectId, LocalDate startDate, LocalDate endDate, User currentUser);
}

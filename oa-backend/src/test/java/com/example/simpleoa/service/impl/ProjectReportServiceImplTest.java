package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ReimbursementItem;
import com.example.simpleoa.model.ReimbursementRequest;
import com.example.simpleoa.model.ReimbursementStatus;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.model.WorkTimeRecord;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.repository.ReimbursementRequestRepository;
import com.example.simpleoa.repository.WorkTimeRecordRepository;
import com.example.simpleoa.service.ProjectPermissionEvaluator;
import com.example.simpleoa.service.SystemConfigService;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProjectReportServiceImplTest {

    private final ProjectRepository projectRepository = mock(ProjectRepository.class);
    private final WorkTimeRecordRepository workTimeRecordRepository = mock(WorkTimeRecordRepository.class);
    private final ReimbursementRequestRepository reimbursementRequestRepository = mock(ReimbursementRequestRepository.class);
    private final SystemConfigService systemConfigService = mock(SystemConfigService.class);
    private final ProjectReportServiceImpl service = new ProjectReportServiceImpl(
            projectRepository,
            workTimeRecordRepository,
            reimbursementRequestRepository,
            systemConfigService,
            new ProjectPermissionEvaluator()
    );

    @Test
    @SuppressWarnings("unchecked")
    void hrCostReportUsesConfiguredRateAndAggregatesByUser() {
        Project project = project(7L, null);
        User alice = user(10L, "alice", "张三", "ROLE_USER");
        WorkTimeRecord r1 = new WorkTimeRecord();
        r1.setUser(alice);
        r1.setHours(8.0);
        WorkTimeRecord r2 = new WorkTimeRecord();
        r2.setUser(alice);
        r2.setHours(4.5);

        when(projectRepository.findById(7L)).thenReturn(Optional.of(project));
        when(systemConfigService.getConfigValueAsString("report.hr.hourly_rate", "150.0")).thenReturn("200");
        when(workTimeRecordRepository.findByProjectIdAndDateBetweenWithUser(eq(7L), any(), any()))
                .thenReturn(List.of(r1, r2));

        Map<String, Object> report = service.getProjectHrCostReport(
                7L, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30), user(2L, "fin", "财务", "ROLE_FINANCE")
        );

        assertEquals(200.0, report.get("hourlyRate"));
        assertEquals(12.5, report.get("totalHours"));
        assertEquals(2500.0, report.get("totalEstimatedCost"));
        Map<String, Map<String, Object>> userSummary = (Map<String, Map<String, Object>>) report.get("userSummary");
        assertEquals(2500.0, userSummary.get("张三").get("cost"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void expenseReportAggregatesApprovedItemsAndExportsDualSheetExcel() throws Exception {
        Project project = project(7L, null);
        ReimbursementItem item1 = new ReimbursementItem();
        item1.setItemCategory("交通");
        item1.setAmount(new BigDecimal("120.50"));
        ReimbursementItem item2 = new ReimbursementItem();
        item2.setItemCategory("交通");
        item2.setAmount(new BigDecimal("79.50"));
        ReimbursementItem item3 = new ReimbursementItem();
        item3.setItemCategory("");
        item3.setAmount(new BigDecimal("50.00"));

        ReimbursementRequest request = new ReimbursementRequest();
        request.setItems(List.of(item1, item2, item3));

        when(projectRepository.findById(7L)).thenReturn(Optional.of(project));
        when(systemConfigService.getConfigValueAsString("report.hr.hourly_rate", "150.0")).thenReturn("invalid");
        when(workTimeRecordRepository.findByProjectIdAndDateBetweenWithUser(eq(7L), any(), any()))
                .thenReturn(List.of());
        when(reimbursementRequestRepository.findByProjectIdAndStatusAndCreateTimeBetweenWithItems(
                eq(7L), eq(ReimbursementStatus.APPROVED), any(), any()))
                .thenReturn(List.of(request));

        User finance = user(2L, "fin", "财务", "ROLE_FINANCE");
        Map<String, Object> expenseReport = service.getProjectExpenseReport(
                7L, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30), finance
        );

        assertEquals(250.0, expenseReport.get("totalExpense"));
        Map<String, Double> categories = (Map<String, Double>) expenseReport.get("categorySummary");
        assertEquals(200.0, categories.get("交通"));
        assertEquals(50.0, categories.get("其他"));

        byte[] excelBytes = service.exportProjectReportExcel(
                7L, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30), finance
        );
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(excelBytes))) {
            assertNotNull(workbook.getSheet("人力投入报表"));
            assertNotNull(workbook.getSheet("报销统计报表"));
            assertEquals(250.0, workbook.getSheet("报销统计报表").getRow(4).getCell(1).getNumericCellValue());
        }
    }

    @Test
    void unrelatedEmployeeCannotViewProjectReport() {
        Project project = project(7L, user(42L, "pm", "经理", "ROLE_USER"));
        when(projectRepository.findById(7L)).thenReturn(Optional.of(project));

        assertThrows(AccessDeniedException.class, () -> service.getProjectHrCostReport(
                7L, LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 30), user(99L, "emp", "员工", "ROLE_USER")
        ));
    }

    private Project project(Long id, User manager) {
        Project project = new Project();
        project.setId(id);
        project.setName("项目" + id);
        project.setManager(manager);
        return project;
    }

    private User user(Long id, String username, String realName, String roleName) {
        Role role = new Role();
        role.setName(roleName);
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setRealName(realName);
        user.setRoles(List.of(role));
        return user;
    }
}

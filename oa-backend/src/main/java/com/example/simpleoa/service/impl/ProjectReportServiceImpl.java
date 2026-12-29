package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ReimbursementItem;
import com.example.simpleoa.model.ReimbursementRequest;
import com.example.simpleoa.model.ReimbursementStatus;
import com.example.simpleoa.model.User;
import com.example.simpleoa.model.WorkTimeRecord;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.repository.ReimbursementRequestRepository;
import com.example.simpleoa.repository.WorkTimeRecordRepository;
import com.example.simpleoa.service.ProjectPermissionEvaluator;
import com.example.simpleoa.service.ProjectReportService;
import com.example.simpleoa.service.SystemConfigService;
import com.example.simpleoa.service.UserRoleUtils;
import jakarta.persistence.EntityNotFoundException;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ProjectReportServiceImpl implements ProjectReportService {

    static final double DEFAULT_HOURLY_RATE = 150.0;
    static final String HOURLY_RATE_CONFIG_KEY = "report.hr.hourly_rate";

    private final ProjectRepository projectRepository;
    private final WorkTimeRecordRepository workTimeRecordRepository;
    private final ReimbursementRequestRepository reimbursementRequestRepository;
    private final SystemConfigService systemConfigService;
    private final ProjectPermissionEvaluator permissionEvaluator;

    @Autowired
    public ProjectReportServiceImpl(ProjectRepository projectRepository,
                                    WorkTimeRecordRepository workTimeRecordRepository,
                                    ReimbursementRequestRepository reimbursementRequestRepository,
                                    SystemConfigService systemConfigService,
                                    ProjectPermissionEvaluator permissionEvaluator) {
        this.projectRepository = projectRepository;
        this.workTimeRecordRepository = workTimeRecordRepository;
        this.reimbursementRequestRepository = reimbursementRequestRepository;
        this.systemConfigService = systemConfigService;
        this.permissionEvaluator = permissionEvaluator;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getProjectHrCostReport(Long projectId, LocalDate startDate, LocalDate endDate, User currentUser) {
        Project project = requireProject(projectId);
        requireReportAccess(project, currentUser);
        LocalDate[] range = normalizeDateRange(startDate, endDate);
        double hourlyRate = resolveHourlyRate();

        List<WorkTimeRecord> records = workTimeRecordRepository.findByProjectIdAndDateBetweenWithUser(
                projectId, range[0], range[1]
        );

        Map<Long, String> displayKeyByUserId = new HashMap<>();
        Map<String, Long> userIdByDisplayKey = new HashMap<>();
        Map<String, Map<String, Object>> userSummary = new LinkedHashMap<>();
        double totalHours = 0.0;

        for (WorkTimeRecord record : records) {
            if (record == null) {
                continue;
            }
            double hours = record.getHours();
            if (!Double.isFinite(hours) || hours <= 0) {
                continue;
            }
            User user = record.getUser();
            Long userId = user != null ? user.getId() : null;
            String baseName = resolveUserDisplayName(user);
            String key;
            if (userId != null) {
                key = displayKeyByUserId.get(userId);
                if (key == null) {
                    Long existingId = userIdByDisplayKey.get(baseName);
                    key = (existingId != null && !existingId.equals(userId))
                            ? baseName + " (#" + userId + ")"
                            : baseName;
                    displayKeyByUserId.put(userId, key);
                    userIdByDisplayKey.put(key, userId);
                }
            } else {
                key = baseName;
            }

            Map<String, Object> bucket = userSummary.computeIfAbsent(key, k -> {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put("userId", userId);
                map.put("hours", 0.0);
                map.put("cost", 0.0);
                return map;
            });
            double updatedHours = ((Double) bucket.get("hours")) + hours;
            bucket.put("hours", updatedHours);
            bucket.put("cost", updatedHours * hourlyRate);
            totalHours += hours;
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("projectId", project.getId());
        result.put("projectName", project.getName());
        result.put("startDate", range[0].toString());
        result.put("endDate", range[1].toString());
        result.put("hourlyRate", hourlyRate);
        result.put("totalHours", totalHours);
        result.put("totalEstimatedCost", totalHours * hourlyRate);
        result.put("userSummary", userSummary);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getProjectExpenseReport(Long projectId, LocalDate startDate, LocalDate endDate, User currentUser) {
        Project project = requireProject(projectId);
        requireReportAccess(project, currentUser);
        LocalDate[] range = normalizeDateRange(startDate, endDate);

        LocalDateTime startDateTime = range[0].atStartOfDay();
        LocalDateTime endDateTime = range[1].atTime(LocalTime.MAX);
        List<ReimbursementRequest> requests = reimbursementRequestRepository
                .findByProjectIdAndStatusAndCreateTimeBetweenWithItems(
                        projectId, ReimbursementStatus.APPROVED, startDateTime, endDateTime
                );

        Map<String, Double> categorySummary = new LinkedHashMap<>();
        double totalExpense = 0.0;

        for (ReimbursementRequest request : requests) {
            if (request == null) {
                continue;
            }
            List<ReimbursementItem> items = request.getItems();
            if (items != null && !items.isEmpty()) {
                for (ReimbursementItem item : items) {
                    if (item == null || item.getAmount() == null) {
                        continue;
                    }
                    String category = item.getItemCategory() != null && !item.getItemCategory().isBlank()
                            ? item.getItemCategory().trim()
                            : "其他";
                    double amount = item.getAmount().doubleValue();
                    categorySummary.put(category, categorySummary.getOrDefault(category, 0.0) + amount);
                    totalExpense += amount;
                }
            } else if (request.getTotalAmount() != null) {
                BigDecimal totalAmount = request.getTotalAmount();
                double amount = totalAmount.doubleValue();
                categorySummary.put("其他", categorySummary.getOrDefault("其他", 0.0) + amount);
                totalExpense += amount;
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("projectId", project.getId());
        result.put("projectName", project.getName());
        result.put("startDate", range[0].toString());
        result.put("endDate", range[1].toString());
        result.put("totalExpense", totalExpense);
        result.put("approvedRequestCount", requests.size());
        result.put("categorySummary", categorySummary);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public byte[] exportProjectReportExcel(Long projectId, LocalDate startDate, LocalDate endDate, User currentUser) {
        Map<String, Object> hrReport = getProjectHrCostReport(projectId, startDate, endDate, currentUser);
        Map<String, Object> expenseReport = getProjectExpenseReport(projectId, startDate, endDate, currentUser);

        String projectName = String.valueOf(hrReport.getOrDefault("projectName", ""));
        String rangeLabel = hrReport.get("startDate") + " 至 " + hrReport.get("endDate");

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 13);
            CellStyle titleStyle = workbook.createCellStyle();
            titleStyle.setFont(titleFont);
            titleStyle.setAlignment(HorizontalAlignment.CENTER);

            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(boldFont);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);

            DataFormat dataFormat = workbook.createDataFormat();
            CellStyle numStyle = workbook.createCellStyle();
            numStyle.setDataFormat(dataFormat.getFormat("#,##0.00"));
            CellStyle totalNumStyle = workbook.createCellStyle();
            totalNumStyle.setFont(boldFont);
            totalNumStyle.setDataFormat(dataFormat.getFormat("#,##0.00"));
            CellStyle totalLabelStyle = workbook.createCellStyle();
            totalLabelStyle.setFont(boldFont);

            // Sheet 1: 人力投入报表
            Sheet hrSheet = workbook.createSheet("人力投入报表");
            Row hrTitle = hrSheet.createRow(0);
            Cell hrTitleCell = hrTitle.createCell(0);
            hrTitleCell.setCellValue(projectName + " - 人力投入报表（" + rangeLabel + "，时薪 ¥" + hrReport.get("hourlyRate") + "/h）");
            hrTitleCell.setCellStyle(titleStyle);
            hrSheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 2));

            String[] hrHeaders = {"姓名", "投入工时（小时）", "估算人力成本（元）"};
            Row hrHeaderRow = hrSheet.createRow(1);
            for (int i = 0; i < hrHeaders.length; i++) {
                Cell cell = hrHeaderRow.createCell(i);
                cell.setCellValue(hrHeaders[i]);
                cell.setCellStyle(headerStyle);
            }

            int hrRowIdx = 2;
            Map<String, Map<String, Object>> userSummary =
                    (Map<String, Map<String, Object>>) hrReport.get("userSummary");
            if (userSummary != null) {
                for (Map.Entry<String, Map<String, Object>> entry : userSummary.entrySet()) {
                    Row row = hrSheet.createRow(hrRowIdx++);
                    row.createCell(0).setCellValue(entry.getKey());
                    writeNumberCell(row, 1, (Double) entry.getValue().get("hours"), numStyle);
                    writeNumberCell(row, 2, (Double) entry.getValue().get("cost"), numStyle);
                }
            }
            Row hrTotalRow = hrSheet.createRow(hrRowIdx);
            Cell hrTotalLabel = hrTotalRow.createCell(0);
            hrTotalLabel.setCellValue("合计");
            hrTotalLabel.setCellStyle(totalLabelStyle);
            writeNumberCell(hrTotalRow, 1, (Double) hrReport.get("totalHours"), totalNumStyle);
            writeNumberCell(hrTotalRow, 2, (Double) hrReport.get("totalEstimatedCost"), totalNumStyle);
            hrSheet.setColumnWidth(0, 24 * 256);
            hrSheet.setColumnWidth(1, 20 * 256);
            hrSheet.setColumnWidth(2, 22 * 256);

            // Sheet 2: 报销统计报表
            Sheet expenseSheet = workbook.createSheet("报销统计报表");
            Row expTitle = expenseSheet.createRow(0);
            Cell expTitleCell = expTitle.createCell(0);
            expTitleCell.setCellValue(projectName + " - 报销统计报表（" + rangeLabel + "，仅已批准）");
            expTitleCell.setCellStyle(titleStyle);
            expenseSheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 1));

            String[] expHeaders = {"费用类别", "报销金额（元）"};
            Row expHeaderRow = expenseSheet.createRow(1);
            for (int i = 0; i < expHeaders.length; i++) {
                Cell cell = expHeaderRow.createCell(i);
                cell.setCellValue(expHeaders[i]);
                cell.setCellStyle(headerStyle);
            }

            int expRowIdx = 2;
            Map<String, Double> categorySummary = (Map<String, Double>) expenseReport.get("categorySummary");
            if (categorySummary != null) {
                for (Map.Entry<String, Double> entry : categorySummary.entrySet()) {
                    Row row = expenseSheet.createRow(expRowIdx++);
                    row.createCell(0).setCellValue(entry.getKey());
                    writeNumberCell(row, 1, entry.getValue(), numStyle);
                }
            }
            Row expTotalRow = expenseSheet.createRow(expRowIdx);
            Cell expTotalLabel = expTotalRow.createCell(0);
            expTotalLabel.setCellValue("合计");
            expTotalLabel.setCellStyle(totalLabelStyle);
            writeNumberCell(expTotalRow, 1, (Double) expenseReport.get("totalExpense"), totalNumStyle);
            expenseSheet.setColumnWidth(0, 24 * 256);
            expenseSheet.setColumnWidth(1, 22 * 256);

            workbook.write(outputStream);
            return outputStream.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("导出项目报表失败", e);
        }
    }

    private void writeNumberCell(Row row, int colIndex, Double value, CellStyle style) {
        Cell cell = row.createCell(colIndex);
        cell.setCellValue(value != null ? value : 0.0);
        cell.setCellStyle(style);
    }

    private Project requireProject(Long projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new EntityNotFoundException("Project not found"));
    }

    private void requireReportAccess(Project project, User currentUser) {
        if (currentUser == null) {
            throw new AccessDeniedException("没有权限查看该项目报表");
        }
        if (UserRoleUtils.hasAnyRole(currentUser, "ROLE_ADMIN", "ROLE_FINANCE", "ROLE_MANAGER")) {
            return;
        }
        if (permissionEvaluator != null && permissionEvaluator.canManageProject(currentUser, project)) {
            return;
        }
        throw new AccessDeniedException("没有权限查看该项目报表");
    }

    private LocalDate[] normalizeDateRange(LocalDate startDate, LocalDate endDate) {
        LocalDate effectiveStart;
        LocalDate effectiveEnd;
        if (startDate == null && endDate == null) {
            effectiveEnd = LocalDate.now();
            effectiveStart = effectiveEnd.minusMonths(1);
        } else if (startDate == null) {
            effectiveStart = endDate;
            effectiveEnd = endDate;
        } else if (endDate == null) {
            effectiveStart = startDate;
            effectiveEnd = startDate;
        } else {
            effectiveStart = startDate;
            effectiveEnd = endDate;
        }
        if (effectiveStart.isAfter(effectiveEnd)) {
            throw new IllegalArgumentException("开始日期不能晚于结束日期");
        }
        return new LocalDate[]{effectiveStart, effectiveEnd};
    }

    private double resolveHourlyRate() {
        if (systemConfigService == null) {
            return DEFAULT_HOURLY_RATE;
        }
        try {
            String raw = systemConfigService.getConfigValueAsString(HOURLY_RATE_CONFIG_KEY, String.valueOf(DEFAULT_HOURLY_RATE));
            if (raw == null || raw.isBlank()) {
                return DEFAULT_HOURLY_RATE;
            }
            double parsed = Double.parseDouble(raw.trim());
            return Double.isFinite(parsed) && parsed > 0 ? parsed : DEFAULT_HOURLY_RATE;
        } catch (Exception e) {
            return DEFAULT_HOURLY_RATE;
        }
    }

    private String resolveUserDisplayName(User user) {
        if (user == null) {
            return "未知成员";
        }
        if (user.getRealName() != null && !user.getRealName().isBlank()) {
            return user.getRealName().trim();
        }
        if (user.getUsername() != null && !user.getUsername().isBlank()) {
            return user.getUsername().trim();
        }
        return "未知成员";
    }
}

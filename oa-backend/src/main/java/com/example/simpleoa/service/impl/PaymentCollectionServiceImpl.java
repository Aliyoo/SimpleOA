package com.example.simpleoa.service.impl;

import com.example.simpleoa.dto.ContractCollectionReportDTO;
import com.example.simpleoa.dto.ContractCollectionReportRowDTO;
import com.example.simpleoa.dto.PaymentCollectionReminderDTO;
import com.example.simpleoa.dto.PaymentCollectionRequestDTO;
import com.example.simpleoa.dto.PaymentCollectionResponseDTO;
import com.example.simpleoa.dto.PaymentCollectionVoidRequestDTO;
import com.example.simpleoa.model.ContractPaymentTerm;
import com.example.simpleoa.model.PaymentCollection;
import com.example.simpleoa.model.PaymentCollectionPlan;
import com.example.simpleoa.model.PaymentCollectionPlanItem;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ProjectContract;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.ContractPaymentTermRepository;
import com.example.simpleoa.repository.PaymentCollectionPlanItemRepository;
import com.example.simpleoa.repository.PaymentCollectionPlanRepository;
import com.example.simpleoa.repository.PaymentCollectionRepository;
import com.example.simpleoa.repository.ProjectContractRepository;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.service.PaymentCollectionService;
import com.example.simpleoa.service.ProjectPermissionEvaluator;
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
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class PaymentCollectionServiceImpl implements PaymentCollectionService {

    private final PaymentCollectionRepository collectionRepository;
    private final PaymentCollectionPlanRepository planRepository;
    private final PaymentCollectionPlanItemRepository planItemRepository;
    private final ProjectRepository projectRepository;
    private final ProjectContractRepository contractRepository;
    private final ContractPaymentTermRepository paymentTermRepository;
    private final ProjectPermissionEvaluator permissionEvaluator;

    public PaymentCollectionServiceImpl(
            PaymentCollectionRepository collectionRepository,
            PaymentCollectionPlanRepository planRepository,
            PaymentCollectionPlanItemRepository planItemRepository,
            ProjectRepository projectRepository) {
        this(collectionRepository, planRepository, planItemRepository, projectRepository,
                null, null, new ProjectPermissionEvaluator());
    }

    @Autowired
    public PaymentCollectionServiceImpl(
            PaymentCollectionRepository collectionRepository,
            PaymentCollectionPlanRepository planRepository,
            PaymentCollectionPlanItemRepository planItemRepository,
            ProjectRepository projectRepository,
            ProjectContractRepository contractRepository,
            ContractPaymentTermRepository paymentTermRepository,
            ProjectPermissionEvaluator permissionEvaluator) {
        this.collectionRepository = collectionRepository;
        this.planRepository = planRepository;
        this.planItemRepository = planItemRepository;
        this.projectRepository = projectRepository;
        this.contractRepository = contractRepository;
        this.paymentTermRepository = paymentTermRepository;
        this.permissionEvaluator = permissionEvaluator;
    }

    // ==================== 合同关联回款 DTO 实现（P2-C/P2-D） ====================

    @Override
    @Transactional
    public PaymentCollectionResponseDTO createContractCollection(PaymentCollectionRequestDTO request, User currentUser) {
        requireManagePermission(currentUser);
        ValidatedCollectionInput input = validateRequest(request);

        PaymentCollection collection = new PaymentCollection();
        collection.setProject(input.project);
        collection.setProjectContract(input.contract);
        collection.setAmount(input.amount);
        collection.setCollectionDate(java.sql.Date.valueOf(input.collectionDate));
        collection.setCollectionMethod(trimToNull(request.getCollectionMethod()));
        collection.setPaymentReference(trimToNull(request.getPaymentReference()));
        collection.setRemarks(trimToNull(request.getRemarks()));
        collection.setStatus("RECORDED");
        collection.setRecordedBy(currentUser);
        collection.setRecordTime(new Date());

        PaymentCollection saved = collectionRepository.save(collection);
        Map<Long, Double> activeTotals = loadActiveTotalsForCollections(List.of(saved));
        return toResponseDTO(saved, activeTotals);
    }

    @Override
    @Transactional
    public PaymentCollectionResponseDTO updateContractCollection(Long id, PaymentCollectionRequestDTO request, User currentUser) {
        requireManagePermission(currentUser);
        PaymentCollection existing = collectionRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Payment collection not found"));
        if (isVoided(existing)) {
            throw new IllegalStateException("已作废的回款记录不能编辑");
        }

        ValidatedCollectionInput input = validateRequest(request);
        existing.setProject(input.project);
        existing.setProjectContract(input.contract);
        existing.setAmount(input.amount);
        existing.setCollectionDate(java.sql.Date.valueOf(input.collectionDate));
        existing.setCollectionMethod(trimToNull(request.getCollectionMethod()));
        existing.setPaymentReference(trimToNull(request.getPaymentReference()));
        existing.setRemarks(trimToNull(request.getRemarks()));

        PaymentCollection saved = collectionRepository.save(existing);
        Map<Long, Double> activeTotals = loadActiveTotalsForCollections(List.of(saved));
        return toResponseDTO(saved, activeTotals);
    }

    @Override
    @Transactional
    public PaymentCollectionResponseDTO voidCollection(Long id, PaymentCollectionVoidRequestDTO request, User currentUser) {
        requireManagePermission(currentUser);
        String reason = request != null ? trimToNull(request.getReason()) : null;
        if (reason == null) {
            throw new IllegalArgumentException("作废原因不能为空");
        }
        if (reason.codePointCount(0, reason.length()) > 500) {
            throw new IllegalArgumentException("作废原因不能超过500个字符");
        }

        PaymentCollection existing = collectionRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Payment collection not found"));
        if (isVoided(existing)) {
            throw new IllegalStateException("该回款记录已作废，不能重复作废");
        }

        existing.setStatus("VOID");
        existing.setVoidReason(reason);
        existing.setVoidedBy(currentUser);
        existing.setVoidTime(new Date());

        PaymentCollection saved = collectionRepository.save(existing);
        Map<Long, Double> activeTotals = loadActiveTotalsForCollections(List.of(saved));
        return toResponseDTO(saved, activeTotals);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentCollectionResponseDTO> queryCollections(Long projectId, Long contractId, String statusFilter,
                                                               LocalDate startDate, LocalDate endDate, User currentUser) {
        boolean canViewAll = canManageFinancials(currentUser);
        List<PaymentCollection> records;

        if (contractId != null) {
            ProjectContract contract = contractRepository.findById(contractId)
                    .orElseThrow(() -> new EntityNotFoundException("Project contract not found"));
            if (!canViewAll && !permissionEvaluator.canViewProjectFinancials(currentUser, contract.getProject())) {
                throw new AccessDeniedException("您没有权限查看该合同回款记录");
            }
            if (projectId != null && (contract.getProject() == null || !projectId.equals(contract.getProject().getId()))) {
                return List.of();
            }
            records = collectionRepository.findByProjectContractIdOrderByCollectionDateDescIdDesc(contractId);
        } else if (projectId != null) {
            Project project = projectRepository.findById(projectId)
                    .orElseThrow(() -> new EntityNotFoundException("Project not found"));
            if (!canViewAll && !permissionEvaluator.canViewProjectFinancials(currentUser, project)) {
                throw new AccessDeniedException("您没有权限查看该项目回款记录");
            }
            records = collectionRepository.findByProjectIdOrderByCollectionDateDescIdDesc(projectId);
        } else if (canViewAll) {
            records = collectionRepository.findAllByOrderByCollectionDateDescIdDesc();
        } else {
            List<Long> managedProjectIds = getManagedProjectIds(currentUser);
            if (managedProjectIds.isEmpty()) {
                return List.of();
            }
            records = collectionRepository.findByProjectIdInOrderByCollectionDateDescIdDesc(managedProjectIds);
        }

        String normalizedStatus = statusFilter == null || statusFilter.isBlank()
                ? "ACTIVE"
                : statusFilter.trim().toUpperCase(Locale.ROOT);

        List<PaymentCollection> filtered = records.stream()
                .filter(pc -> matchesStatus(pc, normalizedStatus))
                .filter(pc -> matchesDateRange(pc, startDate, endDate))
                .toList();

        Map<Long, Double> activeTotals = loadActiveTotalsForCollections(filtered);
        return filtered.stream()
                .map(pc -> toResponseDTO(pc, activeTotals))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PaymentCollectionResponseDTO getCollectionDetail(Long id, User currentUser) {
        PaymentCollection collection = collectionRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Payment collection not found"));
        if (!canManageFinancials(currentUser)
                && !permissionEvaluator.canViewProjectFinancials(currentUser, collection.getProject())) {
            throw new EntityNotFoundException("Payment collection not found");
        }
        Map<Long, Double> activeTotals = loadActiveTotalsForCollections(List.of(collection));
        return toResponseDTO(collection, activeTotals);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getMonthlyDashboard(String startMonth, String endMonth, User currentUser) {
        YearMonth startYm = parseYearMonth(startMonth, YearMonth.now());
        YearMonth endYm = parseYearMonth(endMonth, startYm);
        if (startYm.isAfter(endYm)) {
            throw new IllegalArgumentException("开始月份不能晚于结束月份");
        }

        LocalDate startDate = startYm.atDay(1);
        LocalDate endDate = endYm.atEndOfMonth();
        List<PaymentCollectionResponseDTO> activeRecords =
                queryCollections(null, null, "ACTIVE", startDate, endDate, currentUser);

        double totalAmount = 0.0;
        Map<Long, Map<String, Object>> byProjectMap = new LinkedHashMap<>();
        Map<String, Map<String, Object>> byMonthMap = new TreeMap<>();

        DateTimeFormatter ymFormatter = DateTimeFormatter.ofPattern("yyyy-MM");
        for (YearMonth cursor = startYm; !cursor.isAfter(endYm); cursor = cursor.plusMonths(1)) {
            String key = cursor.format(ymFormatter);
            Map<String, Object> monthBucket = new LinkedHashMap<>();
            monthBucket.put("month", key);
            monthBucket.put("totalAmount", 0.0);
            monthBucket.put("collectionCount", 0);
            byMonthMap.put(key, monthBucket);
        }

        for (PaymentCollectionResponseDTO record : activeRecords) {
            double amount = record.getAmount() != null ? record.getAmount() : 0.0;
            totalAmount += amount;

            if (record.getProjectId() != null) {
                Map<String, Object> projectBucket = byProjectMap.computeIfAbsent(record.getProjectId(), key -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    map.put("projectId", key);
                    map.put("projectName", record.getProjectName() != null ? record.getProjectName() : "未知项目");
                    map.put("totalAmount", 0.0);
                    map.put("collectionCount", 0);
                    return map;
                });
                projectBucket.put("totalAmount", ((Double) projectBucket.get("totalAmount")) + amount);
                projectBucket.put("collectionCount", ((Integer) projectBucket.get("collectionCount")) + 1);
            }

            if (record.getCollectionDate() != null) {
                String monthKey = record.getCollectionDate().format(ymFormatter);
                Map<String, Object> monthBucket = byMonthMap.get(monthKey);
                if (monthBucket != null) {
                    monthBucket.put("totalAmount", ((Double) monthBucket.get("totalAmount")) + amount);
                    monthBucket.put("collectionCount", ((Integer) monthBucket.get("collectionCount")) + 1);
                }
            }
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("startMonth", startYm.format(ymFormatter));
        result.put("endMonth", endYm.format(ymFormatter));
        result.put("totalAmount", totalAmount);
        result.put("collectionCount", activeRecords.size());
        result.put("projectCount", byProjectMap.size());
        result.put("byProject", new ArrayList<>(byProjectMap.values()));
        result.put("byMonth", new ArrayList<>(byMonthMap.values()));
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentCollectionReminderDTO> getContractPaymentReminders(User currentUser) {
        if (paymentTermRepository == null) {
            return List.of();
        }
        boolean canViewAll = canManageFinancials(currentUser);
        List<ContractPaymentTerm> terms = paymentTermRepository.findSignedTermsWithPlannedDate().stream()
                .filter(term -> term.getContract() != null && term.getContract().getProject() != null)
                .filter(term -> canViewAll || permissionEvaluator.canViewProjectFinancials(currentUser, term.getContract().getProject()))
                .toList();
        if (terms.isEmpty()) {
            return List.of();
        }

        Set<Long> contractIds = new HashSet<>();
        for (ContractPaymentTerm term : terms) {
            if (term.getContract().getId() != null) {
                contractIds.add(term.getContract().getId());
            }
        }
        Map<Long, Double> collectedByContract = loadActiveTotalsByContractIds(contractIds);

        // 按合同内排序顺序累计应付款，判断当前付款条件是否已被累计有效回款覆盖
        Map<Long, List<ContractPaymentTerm>> termsByContract = new LinkedHashMap<>();
        for (ContractPaymentTerm term : terms) {
            termsByContract.computeIfAbsent(term.getContract().getId(), k -> new ArrayList<>()).add(term);
        }

        Map<Long, Double> cumulativeTargetByTermId = new HashMap<>();
        for (List<ContractPaymentTerm> contractTerms : termsByContract.values()) {
            contractTerms.sort(Comparator
                    .comparing(ContractPaymentTerm::getTermOrder, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(ContractPaymentTerm::getPlannedDate, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(ContractPaymentTerm::getId, Comparator.nullsLast(Comparator.naturalOrder())));
            double cumulative = 0.0;
            for (ContractPaymentTerm term : contractTerms) {
                cumulative += term.getAmount() != null ? term.getAmount() : 0.0;
                cumulativeTargetByTermId.put(term.getId(), cumulative);
            }
        }

        LocalDate today = LocalDate.now();
        List<PaymentCollectionReminderDTO> reminders = new ArrayList<>();
        for (ContractPaymentTerm term : terms) {
            ProjectContract contract = term.getContract();
            Project project = contract.getProject();
            double collected = collectedByContract.getOrDefault(contract.getId(), 0.0);
            double cumulativeTarget = cumulativeTargetByTermId.getOrDefault(term.getId(), 0.0);
            long daysLeft = ChronoUnit.DAYS.between(today, term.getPlannedDate());

            String status;
            if (collected >= cumulativeTarget - 1e-6) {
                status = "已覆盖";
            } else if (daysLeft < 0) {
                status = "已逾期";
            } else {
                status = "待回款";
            }

            PaymentCollectionReminderDTO dto = new PaymentCollectionReminderDTO();
            dto.setTermId(term.getId());
            dto.setContractId(contract.getId());
            dto.setContractName(contract.getName());
            dto.setClientName(contract.getClientName());
            dto.setProjectId(project.getId());
            dto.setProjectName(project.getName());
            dto.setTermName(term.getTermName());
            dto.setTermOrder(term.getTermOrder());
            dto.setPlannedAmount(term.getAmount());
            dto.setPlannedDate(term.getPlannedDate());
            dto.setContractAmount(contract.getAmount());
            dto.setContractCollectedAmount(collected);
            dto.setDaysLeft(daysLeft);
            dto.setStatus(status);
            reminders.add(dto);
        }
        return reminders;
    }

    @Override
    @Transactional(readOnly = true)
    public ContractCollectionReportDTO getContractCollectionReport(LocalDate startDate, LocalDate endDate,
                                                                   List<Long> projectIds, User currentUser) {
        LocalDate effectiveStart;
        LocalDate effectiveEnd;
        if (startDate == null && endDate == null) {
            YearMonth currentMonth = YearMonth.now();
            effectiveStart = currentMonth.atDay(1);
            effectiveEnd = currentMonth.atEndOfMonth();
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

        List<Long> cleanedProjectIds = projectIds == null
                ? List.of()
                : projectIds.stream().filter(Objects::nonNull).distinct().toList();

        boolean canViewAll = canManageFinancials(currentUser);
        List<ProjectContract> contracts;
        if (canViewAll) {
            contracts = cleanedProjectIds.isEmpty()
                    ? contractRepository.findAllSignedWithProjectAndManager()
                    : contractRepository.findSignedByProjectIdsWithProjectAndManager(cleanedProjectIds);
        } else {
            List<Long> managedProjectIds = getManagedProjectIds(currentUser);
            Set<Long> managedSet = new HashSet<>(managedProjectIds);
            if (!cleanedProjectIds.isEmpty()) {
                for (Long requestedProjectId : cleanedProjectIds) {
                    if (!managedSet.contains(requestedProjectId)) {
                        throw new AccessDeniedException("您没有权限查看所选项目的回款报表");
                    }
                }
                contracts = contractRepository.findSignedByProjectIdsWithProjectAndManager(cleanedProjectIds);
            } else if (managedProjectIds.isEmpty()) {
                contracts = List.of();
            } else {
                contracts = contractRepository.findSignedByProjectIdsWithProjectAndManager(managedProjectIds);
            }
        }

        ContractCollectionReportDTO report = new ContractCollectionReportDTO();
        report.setStartDate(effectiveStart);
        report.setEndDate(effectiveEnd);

        if (contracts == null || contracts.isEmpty()) {
            return report;
        }

        List<Long> contractIds = contracts.stream()
                .map(ProjectContract::getId)
                .filter(Objects::nonNull)
                .toList();
        Map<Long, Double> totalCollectedMap = loadActiveTotalsByContractIds(contractIds);
        Map<Long, Double> periodCollectedMap = loadActiveTotalsByContractIdsAndRange(
                contractIds,
                java.sql.Date.valueOf(effectiveStart),
                java.sql.Date.valueOf(effectiveEnd)
        );

        double sumContractAmount = 0.0;
        double sumCollectedAmount = 0.0;
        double sumPendingAmount = 0.0;
        double sumPeriodCollectedAmount = 0.0;
        int overCollectedCount = 0;

        List<ContractCollectionReportRowDTO> rows = new ArrayList<>();
        for (ProjectContract contract : contracts) {
            double contractAmount = contract.getAmount() != null ? contract.getAmount() : 0.0;
            double totalCollected = totalCollectedMap.getOrDefault(contract.getId(), 0.0);
            double periodCollected = periodCollectedMap.getOrDefault(contract.getId(), 0.0);
            double pendingAmount = contractAmount - totalCollected;
            boolean overCollected = totalCollected > contractAmount + 1e-6;
            double overCollectedAmount = overCollected ? (totalCollected - contractAmount) : 0.0;

            if (overCollected) {
                overCollectedCount++;
            }
            sumContractAmount += contractAmount;
            sumCollectedAmount += totalCollected;
            sumPendingAmount += pendingAmount;
            sumPeriodCollectedAmount += periodCollected;

            ContractCollectionReportRowDTO row = new ContractCollectionReportRowDTO();
            row.setContractId(contract.getId());
            row.setContractName(contract.getName());
            if (contract.getProject() != null) {
                row.setProjectId(contract.getProject().getId());
                row.setProjectName(contract.getProject().getName());
                if (contract.getProject().getManager() != null) {
                    row.setProjectManagerName(displayName(contract.getProject().getManager()));
                }
            }
            row.setClientName(contract.getClientName());
            row.setSignDate(contract.getSignDate());
            row.setContractAmount(contractAmount);
            row.setTotalCollectedAmount(totalCollected);
            row.setPendingAmount(pendingAmount);
            row.setPeriodCollectedAmount(periodCollected);
            row.setOverCollected(overCollected);
            row.setOverCollectedAmount(overCollectedAmount);
            rows.add(row);
        }

        report.setContractCount(rows.size());
        report.setOverCollectedCount(overCollectedCount);
        report.setTotalContractAmount(sumContractAmount);
        report.setTotalCollectedAmount(sumCollectedAmount);
        report.setTotalPendingAmount(sumPendingAmount);
        report.setTotalPeriodCollectedAmount(sumPeriodCollectedAmount);
        report.setRows(rows);
        return report;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportContractCollectionReportExcel(LocalDate startDate, LocalDate endDate,
                                                      List<Long> projectIds, User currentUser) {
        ContractCollectionReportDTO report = getContractCollectionReport(startDate, endDate, projectIds, currentUser);

        try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("回款统计报表");

            Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            CellStyle titleStyle = workbook.createCellStyle();
            titleStyle.setFont(titleFont);
            titleStyle.setAlignment(HorizontalAlignment.CENTER);

            Font boldFont = workbook.createFont();
            boldFont.setBold(true);
            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(boldFont);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);

            DataFormat dataFormat = workbook.createDataFormat();
            CellStyle moneyStyle = workbook.createCellStyle();
            moneyStyle.setDataFormat(dataFormat.getFormat("#,##0.00"));

            CellStyle totalMoneyStyle = workbook.createCellStyle();
            totalMoneyStyle.setFont(boldFont);
            totalMoneyStyle.setDataFormat(dataFormat.getFormat("#,##0.00"));

            CellStyle totalLabelStyle = workbook.createCellStyle();
            totalLabelStyle.setFont(boldFont);

            String[] headers = {
                "项目名称", "项目经理", "合同名称", "合同甲方", "签订日期",
                "合同额", "总共回款额", "待回款额", "本时段内回款额", "回款状态"
            };

            Row titleRow = sheet.createRow(0);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue(String.format("合同回款统计报表（%s 至 %s）", report.getStartDate(), report.getEndDate()));
            titleCell.setCellStyle(titleStyle);
            sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, headers.length - 1));

            Row headerRow = sheet.createRow(1);
            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            int rowIndex = 2;
            for (ContractCollectionReportRowDTO item : report.getRows()) {
                Row row = sheet.createRow(rowIndex++);
                row.createCell(0).setCellValue(item.getProjectName() != null ? item.getProjectName() : "");
                row.createCell(1).setCellValue(item.getProjectManagerName() != null ? item.getProjectManagerName() : "");
                row.createCell(2).setCellValue(item.getContractName() != null ? item.getContractName() : "");
                row.createCell(3).setCellValue(item.getClientName() != null ? item.getClientName() : "");
                row.createCell(4).setCellValue(item.getSignDate() != null ? item.getSignDate().toString() : "");

                writeMoneyCell(row, 5, item.getContractAmount(), moneyStyle);
                writeMoneyCell(row, 6, item.getTotalCollectedAmount(), moneyStyle);
                writeMoneyCell(row, 7, item.getPendingAmount(), moneyStyle);
                writeMoneyCell(row, 8, item.getPeriodCollectedAmount(), moneyStyle);

                String statusText;
                if (Boolean.TRUE.equals(item.getOverCollected())) {
                    statusText = "超额回款";
                } else if (item.getPendingAmount() != null && item.getPendingAmount() <= 1e-6) {
                    statusText = "已结清";
                } else {
                    statusText = "待回款";
                }
                row.createCell(9).setCellValue(statusText);
            }

            Row totalRow = sheet.createRow(rowIndex);
            Cell totalLabelCell = totalRow.createCell(0);
            totalLabelCell.setCellValue("合计");
            totalLabelCell.setCellStyle(totalLabelStyle);
            totalRow.createCell(4).setCellValue("共 " + report.getContractCount() + " 份已签合同");
            writeMoneyCell(totalRow, 5, report.getTotalContractAmount(), totalMoneyStyle);
            writeMoneyCell(totalRow, 6, report.getTotalCollectedAmount(), totalMoneyStyle);
            writeMoneyCell(totalRow, 7, report.getTotalPendingAmount(), totalMoneyStyle);
            writeMoneyCell(totalRow, 8, report.getTotalPeriodCollectedAmount(), totalMoneyStyle);
            totalRow.createCell(9).setCellValue(
                    report.getOverCollectedCount() > 0 ? "含 " + report.getOverCollectedCount() + " 份超额" : ""
            );

            int[] columnWidths = {24, 14, 26, 24, 14, 16, 16, 16, 18, 14};
            for (int i = 0; i < columnWidths.length; i++) {
                sheet.setColumnWidth(i, columnWidths[i] * 256);
            }

            workbook.write(outputStream);
            return outputStream.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("导出回款统计报表失败", e);
        }
    }

    private void writeMoneyCell(Row row, int colIndex, Double value, CellStyle style) {
        Cell cell = row.createCell(colIndex);
        cell.setCellValue(value != null ? value : 0.0);
        cell.setCellStyle(style);
    }

    private Map<Long, Double> loadActiveTotalsByContractIdsAndRange(Collection<Long> contractIds,
                                                                    Date startDate,
                                                                    Date endDate) {
        Map<Long, Double> totals = new HashMap<>();
        if (contractIds == null || contractIds.isEmpty()) {
            return totals;
        }
        List<Object[]> rows = collectionRepository.sumActiveAmountsByContractIdsAndDateRange(
                contractIds, startDate, endDate
        );
        if (rows != null) {
            for (Object[] row : rows) {
                if (row != null && row.length >= 2 && row[0] instanceof Number id && row[1] instanceof Number amount) {
                    totals.put(id.longValue(), amount.doubleValue());
                }
            }
        }
        return totals;
    }

    private ValidatedCollectionInput validateRequest(PaymentCollectionRequestDTO request) {
        if (request == null) {
            throw new IllegalArgumentException("回款信息不能为空");
        }
        if (request.getProjectId() == null) {
            throw new IllegalArgumentException("请选择所属项目");
        }
        if (request.getContractId() == null) {
            throw new IllegalArgumentException("新回款必须关联合同");
        }
        if (request.getAmount() == null || !Double.isFinite(request.getAmount()) || request.getAmount() <= 0) {
            throw new IllegalArgumentException("回款金额必须大于0");
        }
        if (request.getCollectionDate() == null) {
            throw new IllegalArgumentException("回款日期不能为空");
        }

        Project project = projectRepository.findById(request.getProjectId())
                .orElseThrow(() -> new EntityNotFoundException("Project not found"));
        ProjectContract contract = contractRepository.findById(request.getContractId())
                .orElseThrow(() -> new EntityNotFoundException("Project contract not found"));
        if (contract.getProject() == null || !request.getProjectId().equals(contract.getProject().getId())) {
            throw new IllegalArgumentException("所选合同不属于该项目");
        }
        return new ValidatedCollectionInput(project, contract, request.getAmount(), request.getCollectionDate());
    }

    private boolean canManageFinancials(User user) {
        return permissionEvaluator != null && permissionEvaluator.canManageProjectFinancials(user);
    }

    private void requireManagePermission(User user) {
        if (!canManageFinancials(user)) {
            throw new AccessDeniedException("仅财务或管理员可维护回款记录");
        }
    }

    private List<Long> getManagedProjectIds(User currentUser) {
        if (currentUser == null || currentUser.getId() == null) {
            return List.of();
        }
        List<Project> managedProjects = projectRepository.findByManagerId(currentUser.getId());
        if (managedProjects == null || managedProjects.isEmpty()) {
            return List.of();
        }
        return managedProjects.stream()
                .map(Project::getId)
                .filter(Objects::nonNull)
                .toList();
    }

    private boolean isVoided(PaymentCollection pc) {
        return pc != null && "VOID".equalsIgnoreCase(pc.getStatus());
    }

    private boolean matchesStatus(PaymentCollection pc, String normalizedStatus) {
        if ("ALL".equals(normalizedStatus)) {
            return true;
        }
        if ("VOID".equals(normalizedStatus)) {
            return isVoided(pc);
        }
        return !isVoided(pc);
    }

    private boolean matchesDateRange(PaymentCollection pc, LocalDate startDate, LocalDate endDate) {
        if (startDate == null && endDate == null) {
            return true;
        }
        LocalDate date = toLocalDate(pc.getCollectionDate());
        if (date == null) {
            return false;
        }
        if (startDate != null && date.isBefore(startDate)) {
            return false;
        }
        if (endDate != null && date.isAfter(endDate)) {
            return false;
        }
        return true;
    }

    private Map<Long, Double> loadActiveTotalsForCollections(List<PaymentCollection> collections) {
        Set<Long> contractIds = new HashSet<>();
        for (PaymentCollection pc : collections) {
            if (pc.getProjectContract() != null && pc.getProjectContract().getId() != null) {
                contractIds.add(pc.getProjectContract().getId());
            }
        }
        return loadActiveTotalsByContractIds(contractIds);
    }

    private Map<Long, Double> loadActiveTotalsByContractIds(Collection<Long> contractIds) {
        Map<Long, Double> totals = new HashMap<>();
        if (contractIds == null || contractIds.isEmpty()) {
            return totals;
        }
        List<Object[]> rows = collectionRepository.sumActiveAmountsByContractIds(contractIds);
        if (rows != null) {
            for (Object[] row : rows) {
                if (row != null && row.length >= 2 && row[0] instanceof Number id && row[1] instanceof Number amount) {
                    totals.put(id.longValue(), amount.doubleValue());
                }
            }
        }
        return totals;
    }

    private PaymentCollectionResponseDTO toResponseDTO(PaymentCollection pc, Map<Long, Double> activeTotalsByContract) {
        PaymentCollectionResponseDTO dto = new PaymentCollectionResponseDTO();
        dto.setId(pc.getId());
        if (pc.getProject() != null) {
            dto.setProjectId(pc.getProject().getId());
            dto.setProjectName(pc.getProject().getName());
        }
        if (pc.getProjectContract() != null) {
            ProjectContract contract = pc.getProjectContract();
            dto.setContractId(contract.getId());
            dto.setContractName(contract.getName());
            dto.setContractClientName(contract.getClientName());
            dto.setContractAmount(contract.getAmount());
            dto.setContractStatus(contract.getStatus());
            dto.setLegacyUnlinked(false);
            double activeSum = activeTotalsByContract.getOrDefault(contract.getId(), 0.0);
            dto.setOverCollected(contract.getAmount() != null && activeSum > contract.getAmount() + 1e-6);
        } else {
            dto.setLegacyUnlinked(true);
            dto.setOverCollected(false);
        }
        dto.setAmount(pc.getAmount());
        dto.setCollectionDate(toLocalDate(pc.getCollectionDate()));
        dto.setCollectionMethod(pc.getCollectionMethod());
        dto.setPaymentReference(pc.getPaymentReference());
        dto.setStatus(pc.getStatus() != null ? pc.getStatus() : "RECORDED");
        dto.setVoided(isVoided(pc));
        dto.setRemarks(pc.getRemarks());
        if (pc.getRecordedBy() != null) {
            dto.setRecordedById(pc.getRecordedBy().getId());
            dto.setRecordedByName(displayName(pc.getRecordedBy()));
        }
        dto.setRecordTime(pc.getRecordTime());
        dto.setVoidReason(pc.getVoidReason());
        if (pc.getVoidedBy() != null) {
            dto.setVoidedById(pc.getVoidedBy().getId());
            dto.setVoidedByName(displayName(pc.getVoidedBy()));
        }
        dto.setVoidTime(pc.getVoidTime());
        return dto;
    }

    private String displayName(User user) {
        if (user.getRealName() != null && !user.getRealName().isBlank()) {
            return user.getRealName();
        }
        return user.getUsername();
    }

    private LocalDate toLocalDate(Date date) {
        if (date == null) {
            return null;
        }
        if (date instanceof java.sql.Date sqlDate) {
            return sqlDate.toLocalDate();
        }
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private YearMonth parseYearMonth(String value, YearMonth fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return YearMonth.parse(value.trim());
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record ValidatedCollectionInput(Project project, ProjectContract contract,
                                            Double amount, LocalDate collectionDate) {
    }

    // 回款记录管理
    @Override
    @Transactional
    public PaymentCollection createCollection(PaymentCollection collection) {
        if (collection.getProject() != null && collection.getProject().getId() != null) {
            Project project = projectRepository.findById(collection.getProject().getId())
                    .orElseThrow(() -> new EntityNotFoundException("Project not found"));
            collection.setProject(project);
        }
        
        if (collection.getStatus() == null) {
            collection.setStatus("已收款");
        }
        
        if (collection.getRecordTime() == null) {
            collection.setRecordTime(new Date());
        }
        
        return collectionRepository.save(collection);
    }

    @Override
    @Transactional
    public PaymentCollection updateCollection(PaymentCollection collection) {
        PaymentCollection existingCollection = collectionRepository.findById(collection.getId())
                .orElseThrow(() -> new EntityNotFoundException("Payment collection not found"));
        
        if (collection.getProject() != null && collection.getProject().getId() != null) {
            Project project = projectRepository.findById(collection.getProject().getId())
                    .orElseThrow(() -> new EntityNotFoundException("Project not found"));
            existingCollection.setProject(project);
        }
        
        existingCollection.setAmount(collection.getAmount());
        existingCollection.setCollectionDate(collection.getCollectionDate());
        existingCollection.setCollectionMethod(collection.getCollectionMethod());
        existingCollection.setPaymentReference(collection.getPaymentReference());
        existingCollection.setStatus(collection.getStatus());
        existingCollection.setRemarks(collection.getRemarks());
        existingCollection.setRecordedBy(collection.getRecordedBy());
        
        return collectionRepository.save(existingCollection);
    }

    @Override
    @Transactional
    public void deleteCollection(Long id) {
        throw new IllegalStateException("回款记录不允许物理删除，请使用作废功能");
    }

    @Override
    public PaymentCollection getCollectionById(Long id) {
        return collectionRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Payment collection not found"));
    }

    @Override
    public List<PaymentCollection> getAllCollections() {
        return collectionRepository.findAll();
    }

    @Override
    public List<PaymentCollection> getCollectionsByProject(Long projectId) {
        return collectionRepository.findByProjectId(projectId);
    }

    @Override
    public List<PaymentCollection> getCollectionsByStatus(String status) {
        return collectionRepository.findByStatus(status);
    }

    @Override
    public List<PaymentCollection> getCollectionsByDateRange(Date startDate, Date endDate) {
        return collectionRepository.findByCollectionDateBetween(startDate, endDate);
    }

    @Override
    public Double getTotalCollectionAmountByProject(Long projectId) {
        Double amount = collectionRepository.getTotalCollectionAmountByProject(projectId);
        return amount != null ? amount : 0.0;
    }

    @Override
    public Double getTotalCollectionAmountByProjectAndDateRange(Long projectId, Date startDate, Date endDate) {
        Double amount = collectionRepository.getTotalCollectionAmountByProjectAndDateRange(projectId, startDate, endDate);
        return amount != null ? amount : 0.0;
    }

    // 回款计划管理
    @Override
    @Transactional
    public PaymentCollectionPlan createPlan(PaymentCollectionPlan plan) {
        if (plan.getProject() != null && plan.getProject().getId() != null) {
            Project project = projectRepository.findById(plan.getProject().getId())
                    .orElseThrow(() -> new EntityNotFoundException("Project not found"));
            plan.setProject(project);
        }
        
        if (plan.getCollectedAmount() == null) {
            plan.setCollectedAmount(0.0);
        }
        
        if (plan.getStatus() == null) {
            plan.setStatus("进行中");
        }
        
        if (plan.getCreateTime() == null) {
            plan.setCreateTime(new Date());
        }
        
        return planRepository.save(plan);
    }

    @Override
    @Transactional
    public PaymentCollectionPlan updatePlan(PaymentCollectionPlan plan) {
        PaymentCollectionPlan existingPlan = planRepository.findById(plan.getId())
                .orElseThrow(() -> new EntityNotFoundException("Payment collection plan not found"));
        
        if (plan.getProject() != null && plan.getProject().getId() != null) {
            Project project = projectRepository.findById(plan.getProject().getId())
                    .orElseThrow(() -> new EntityNotFoundException("Project not found"));
            existingPlan.setProject(project);
        }
        
        existingPlan.setPlanName(plan.getPlanName());
        existingPlan.setTotalAmount(plan.getTotalAmount());
        existingPlan.setInstallments(plan.getInstallments());
        existingPlan.setStartDate(plan.getStartDate());
        existingPlan.setEndDate(plan.getEndDate());
        existingPlan.setCollectedAmount(plan.getCollectedAmount());
        existingPlan.setStatus(plan.getStatus());
        existingPlan.setDescription(plan.getDescription());
        
        return planRepository.save(existingPlan);
    }

    @Override
    @Transactional
    public void deletePlan(Long id) {
        PaymentCollectionPlan plan = planRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Payment collection plan not found"));
        
        // 删除计划项
        List<PaymentCollectionPlanItem> planItems = planItemRepository.findByPlanId(id);
        planItemRepository.deleteAll(planItems);
        
        planRepository.delete(plan);
    }

    @Override
    public PaymentCollectionPlan getPlanById(Long id) {
        return planRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Payment collection plan not found"));
    }

    @Override
    public List<PaymentCollectionPlan> getAllPlans() {
        return planRepository.findAll();
    }

    @Override
    public List<PaymentCollectionPlan> getPlansByProject(Long projectId) {
        return planRepository.findByProjectId(projectId);
    }

    @Override
    public List<PaymentCollectionPlan> getPlansByStatus(String status) {
        return planRepository.findByStatus(status);
    }

    @Override
    public List<PaymentCollectionPlan> getPlansByDateRange(Date startDate, Date endDate) {
        return planRepository.findByStartDateBetweenOrEndDateBetween(startDate, endDate, startDate, endDate);
    }

    @Override
    public Double getTotalPlannedAmountByProject(Long projectId) {
        Double amount = planRepository.getTotalPlannedAmountByProject(projectId);
        return amount != null ? amount : 0.0;
    }

    @Override
    public Double getTotalCollectedAmountByProject(Long projectId) {
        Double amount = planRepository.getTotalCollectedAmountByProject(projectId);
        return amount != null ? amount : 0.0;
    }

    // 回款计划明细管理
    @Override
    @Transactional
    public PaymentCollectionPlanItem createPlanItem(PaymentCollectionPlanItem item) {
        if (item.getPlan() != null && item.getPlan().getId() != null) {
            PaymentCollectionPlan plan = planRepository.findById(item.getPlan().getId())
                    .orElseThrow(() -> new EntityNotFoundException("Payment collection plan not found"));
            item.setPlan(plan);
        }
        
        if (item.getStatus() == null) {
            item.setStatus("未收款");
        }
        
        return planItemRepository.save(item);
    }

    @Override
    @Transactional
    public PaymentCollectionPlanItem updatePlanItem(PaymentCollectionPlanItem item) {
        PaymentCollectionPlanItem existingItem = planItemRepository.findById(item.getId())
                .orElseThrow(() -> new EntityNotFoundException("Payment collection plan item not found"));
        
        existingItem.setInstallmentNumber(item.getInstallmentNumber());
        existingItem.setAmount(item.getAmount());
        existingItem.setDueDate(item.getDueDate());
        existingItem.setMilestone(item.getMilestone());
        existingItem.setStatus(item.getStatus());
        
        if (item.getCollection() != null && item.getCollection().getId() != null) {
            PaymentCollection collection = collectionRepository.findById(item.getCollection().getId())
                    .orElseThrow(() -> new EntityNotFoundException("Payment collection not found"));
            existingItem.setCollection(collection);
        } else {
            existingItem.setCollection(null);
        }
        
        return planItemRepository.save(existingItem);
    }

    @Override
    @Transactional
    public void deletePlanItem(Long id) {
        PaymentCollectionPlanItem item = planItemRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Payment collection plan item not found"));
        planItemRepository.delete(item);
    }

    @Override
    public PaymentCollectionPlanItem getPlanItemById(Long id) {
        return planItemRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Payment collection plan item not found"));
    }

    @Override
    public List<PaymentCollectionPlanItem> getPlanItemsByPlan(Long planId) {
        return planItemRepository.findByPlanId(planId);
    }

    @Override
    public List<PaymentCollectionPlanItem> getPlanItemsByStatus(String status) {
        return planItemRepository.findByStatus(status);
    }

    @Override
    public List<PaymentCollectionPlanItem> getPlanItemsByDueDate(Date startDate, Date endDate) {
        return planItemRepository.findByDueDateBetween(startDate, endDate);
    }

    @Override
    public List<PaymentCollectionPlanItem> getPlanItemsByCollection(Long collectionId) {
        return planItemRepository.findByCollectionId(collectionId);
    }

    @Override
    public List<PaymentCollectionPlanItem> getPlanItemsByProjectAndStatus(Long projectId, String status) {
        return planItemRepository.findByProjectIdAndStatus(projectId, status);
    }

    @Override
    public List<PaymentCollectionPlanItem> getOverdueItemsByProject(Long projectId) {
        return planItemRepository.findOverdueItemsByProject(projectId, new Date());
    }

    // 回款记录与计划关联
    @Override
    @Transactional
    public PaymentCollectionPlanItem linkCollectionToPlanItem(Long planItemId, Long collectionId) {
        PaymentCollectionPlanItem item = planItemRepository.findById(planItemId)
                .orElseThrow(() -> new EntityNotFoundException("Payment collection plan item not found"));
        
        PaymentCollection collection = collectionRepository.findById(collectionId)
                .orElseThrow(() -> new EntityNotFoundException("Payment collection not found"));
        
        item.setCollection(collection);
        item.setStatus("已收款");
        
        // 更新计划的已收款金额
        PaymentCollectionPlan plan = item.getPlan();
        if (plan != null) {
            Double collectedAmount = 0.0;
            List<PaymentCollectionPlanItem> items = planItemRepository.findByPlanId(plan.getId());
            for (PaymentCollectionPlanItem planItem : items) {
                if ("已收款".equals(planItem.getStatus()) && planItem.getAmount() != null) {
                    collectedAmount += planItem.getAmount();
                }
            }
            
            plan.setCollectedAmount(collectedAmount);
            
            // 如果所有计划项都已收款，则更新计划状态为完成
            boolean allCollected = items.stream().allMatch(i -> "已收款".equals(i.getStatus()));
            if (allCollected) {
                plan.setStatus("已完成");
            }
            
            planRepository.save(plan);
        }
        
        return planItemRepository.save(item);
    }

    // 回款统计分析
    @Override
    public Map<String, Object> getCollectionStatsByProject(Long projectId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new EntityNotFoundException("Project not found"));
        
        Double totalPlannedAmount = getTotalPlannedAmountByProject(projectId);
        Double totalCollectedAmount = getTotalCollectionAmountByProject(projectId);
        
        List<PaymentCollectionPlan> plans = planRepository.findByProjectId(projectId);
        List<PaymentCollection> collections = collectionRepository.findByProjectId(projectId);
        
        // 计算逾期未收款金额
        List<PaymentCollectionPlanItem> overdueItems = getOverdueItemsByProject(projectId);
        Double overdueAmount = overdueItems.stream()
                .mapToDouble(PaymentCollectionPlanItem::getAmount)
                .sum();
        
        // 计算收款完成率
        Double completionRate = totalPlannedAmount > 0 ? (totalCollectedAmount / totalPlannedAmount) * 100 : 0;
        
        Map<String, Object> result = new HashMap<>();
        result.put("project", project);
        result.put("totalPlannedAmount", totalPlannedAmount);
        result.put("totalCollectedAmount", totalCollectedAmount);
        result.put("completionRate", completionRate);
        result.put("overdueAmount", overdueAmount);
        result.put("overdueCount", overdueItems.size());
        result.put("planCount", plans.size());
        result.put("collectionCount", collections.size());
        
        return result;
    }

    @Override
    public Map<String, Object> getCollectionStatsByDateRange(Date startDate, Date endDate) {
        List<PaymentCollection> collections = collectionRepository.findByCollectionDateBetween(startDate, endDate);
        
        // 按项目分组统计
        Map<Long, Double> amountByProject = new HashMap<>();
        for (PaymentCollection collection : collections) {
            Long projectId = collection.getProject().getId();
            Double amount = amountByProject.getOrDefault(projectId, 0.0);
            amount += collection.getAmount();
            amountByProject.put(projectId, amount);
        }
        
        // 计算总金额
        Double totalAmount = collections.stream()
                .mapToDouble(PaymentCollection::getAmount)
                .sum();
        
        // 按收款方式分组统计
        Map<String, Double> amountByMethod = new HashMap<>();
        for (PaymentCollection collection : collections) {
            String method = collection.getCollectionMethod();
            if (method != null) {
                Double amount = amountByMethod.getOrDefault(method, 0.0);
                amount += collection.getAmount();
                amountByMethod.put(method, amount);
            }
        }
        
        Map<String, Object> result = new HashMap<>();
        result.put("startDate", startDate);
        result.put("endDate", endDate);
        result.put("totalAmount", totalAmount);
        result.put("collectionCount", collections.size());
        result.put("amountByProject", amountByProject);
        result.put("amountByMethod", amountByMethod);
        
        return result;
    }

    @Override
    public Map<String, Object> getCollectionPerformanceStats() {
        List<Project> projects = projectRepository.findAll();
        Map<String, Object> projectStats = new HashMap<>();
        
        for (Project project : projects) {
            Long projectId = project.getId();
            Double plannedAmount = getTotalPlannedAmountByProject(projectId);
            Double collectedAmount = getTotalCollectionAmountByProject(projectId);
            Double completionRate = plannedAmount > 0 ? (collectedAmount / plannedAmount) * 100 : 0;
            
            Map<String, Object> stats = new HashMap<>();
            stats.put("project", project);
            stats.put("plannedAmount", plannedAmount);
            stats.put("collectedAmount", collectedAmount);
            stats.put("completionRate", completionRate);
            
            projectStats.put(project.getName(), stats);
        }
        
        // 计算总体统计
        Double totalPlannedAmount = projects.stream()
                .mapToDouble(p -> getTotalPlannedAmountByProject(p.getId()))
                .sum();
        
        Double totalCollectedAmount = projects.stream()
                .mapToDouble(p -> getTotalCollectionAmountByProject(p.getId()))
                .sum();
        
        Double overallCompletionRate = totalPlannedAmount > 0 ? (totalCollectedAmount / totalPlannedAmount) * 100 : 0;
        
        Map<String, Object> result = new HashMap<>();
        result.put("projectStats", projectStats);
        result.put("totalPlannedAmount", totalPlannedAmount);
        result.put("totalCollectedAmount", totalCollectedAmount);
        result.put("overallCompletionRate", overallCompletionRate);
        
        return result;
    }

    @Override
    public Map<String, Object> getCollectionTrend(int months) {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.DAY_OF_MONTH, 1);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        
        Map<String, Double> monthlyCollections = new LinkedHashMap<>();
        Map<String, Double> monthlyPlanned = new LinkedHashMap<>();
        
        // 从当前月份往前推指定的月数
        for (int i = 0; i < months; i++) {
            Date startDate = calendar.getTime();
            calendar.add(Calendar.MONTH, 1);
            calendar.add(Calendar.MILLISECOND, -1);
            Date endDate = calendar.getTime();
            
            String monthKey = String.format("%d-%02d", calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1);
            
            // 统计该月的实际收款
            List<PaymentCollection> collections = collectionRepository.findByCollectionDateBetween(startDate, endDate);
            Double monthlyAmount = collections.stream()
                    .mapToDouble(PaymentCollection::getAmount)
                    .sum();
            monthlyCollections.put(monthKey, monthlyAmount);
            
            // 统计该月的计划收款
            List<PaymentCollectionPlanItem> planItems = planItemRepository.findByDueDateBetween(startDate, endDate);
            Double plannedAmount = planItems.stream()
                    .mapToDouble(PaymentCollectionPlanItem::getAmount)
                    .sum();
            monthlyPlanned.put(monthKey, plannedAmount);
            
            // 重置为下个月的开始
            calendar.add(Calendar.MILLISECOND, 1);
        }
        
        Map<String, Object> result = new HashMap<>();
        result.put("monthlyCollections", monthlyCollections);
        result.put("monthlyPlanned", monthlyPlanned);
        
        return result;
    }
}

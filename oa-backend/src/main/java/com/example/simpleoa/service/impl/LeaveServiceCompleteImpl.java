package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.*;
import com.example.simpleoa.repository.ApprovalFlowRepository;
import com.example.simpleoa.repository.LeaveBalanceRepository;
import com.example.simpleoa.repository.LeaveRepository;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.repository.UserRepository;
import com.example.simpleoa.repository.HolidayRepository;
import com.example.simpleoa.service.LeaveService;
import com.example.simpleoa.service.ApprovalFlowService;
import com.example.simpleoa.service.AnnualLeaveRuleService;
import com.example.simpleoa.service.NotificationService;
import com.example.simpleoa.service.WorkdayService;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.sql.Date;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@Transactional
public class LeaveServiceCompleteImpl implements LeaveService {

    private final LeaveRepository leaveRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final UserRepository userRepository;
    private final ApprovalFlowRepository approvalFlowRepository;
    private final HolidayRepository holidayRepository;
    private final NotificationService notificationService;
    private final ApprovalFlowService approvalFlowService;
    private final AnnualLeaveRuleService annualLeaveRuleService;
    private final WorkdayService workdayService;
    private final ProjectRepository projectRepository;

    @Autowired(required = false)
    private LeaveApproverResolver leaveApproverResolver;

    @Autowired
    public LeaveServiceCompleteImpl(LeaveRepository leaveRepository,
                                   LeaveBalanceRepository leaveBalanceRepository,
                                   UserRepository userRepository,
                                   ApprovalFlowRepository approvalFlowRepository,
                                   HolidayRepository holidayRepository,
                                   NotificationService notificationService,
                                   ApprovalFlowService approvalFlowService,
                                   AnnualLeaveRuleService annualLeaveRuleService,
                                   WorkdayService workdayService,
                                   ProjectRepository projectRepository) {
        this.leaveRepository = leaveRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.userRepository = userRepository;
        this.approvalFlowRepository = approvalFlowRepository;
        this.holidayRepository = holidayRepository;
        this.notificationService = notificationService;
        this.approvalFlowService = approvalFlowService;
        this.annualLeaveRuleService = annualLeaveRuleService;
        this.workdayService = workdayService;
        this.projectRepository = projectRepository;
    }

    @Override
    public LeaveRequest createLeave(LeaveRequest leaveRequest) {
        return leaveRepository.save(leaveRequest);
    }

    @Override
    @Transactional
    public LeaveRequest createLeaveDraft(LeaveRequest draft) {
        if (draft == null) {
            throw new IllegalArgumentException("请假草稿内容不能为空");
        }
        User currentUser = getCurrentUser();
        if (currentUser == null) {
            throw new IllegalStateException("未找到当前登录用户");
        }
        if (draft.getLeaveType() == null || draft.getStartDate() == null || draft.getEndDate() == null ||
                draft.getEndDate().isBefore(draft.getStartDate()) || draft.getReason() == null ||
                draft.getReason().trim().isEmpty() || draft.getReason().trim().length() > 500) {
            throw new IllegalArgumentException("请假类型、有效日期范围和不超过500字的事由均为必填项");
        }
        if (hasLeaveConflict(currentUser.getId(), draft.getStartDate(), draft.getEndDate())) {
            throw new IllegalArgumentException("该时间段与已批准的请假记录重叠");
        }
        double leaveDays = calculateLeaveDays(draft.getStartDate(), draft.getEndDate());
        if (leaveDays <= 0) {
            throw new IllegalArgumentException("所选时间范围没有可计请假天数");
        }
        draft.setApplicant(currentUser);
        draft.setProject(resolveProject(draft.getProject()));
        draft.setStatus(LeaveStatus.DRAFT);
        draft.setReason(draft.getReason().trim());
        draft.setLeaveDays(leaveDays);
        return leaveRepository.save(draft);
    }

    @Override
    @Transactional
    public LeaveRequest updateLeave(LeaveRequest leaveRequest) {
        if (leaveRequest == null || leaveRequest.getId() == null) {
            throw new IllegalArgumentException("请假申请编号不能为空");
        }
        User currentUser = getCurrentUser();
        if (currentUser == null) {
            throw new IllegalStateException("未找到当前登录用户");
        }
        LeaveRequest existing = leaveRepository.findByIdForUpdate(leaveRequest.getId())
                .orElseThrow(() -> new IllegalArgumentException("请假申请不存在"));
        if (existing.getApplicant() == null || !Objects.equals(existing.getApplicant().getId(), currentUser.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("只能编辑自己的请假申请");
        }
        if (existing.getStatus() != LeaveStatus.DRAFT) {
            throw new IllegalStateException("仅草稿状态的请假申请可以编辑");
        }
        if (leaveRequest.getLeaveType() == null || leaveRequest.getStartDate() == null ||
                leaveRequest.getEndDate() == null || leaveRequest.getEndDate().isBefore(leaveRequest.getStartDate()) ||
                leaveRequest.getReason() == null || leaveRequest.getReason().trim().isEmpty() ||
                leaveRequest.getReason().trim().length() > 500) {
            throw new IllegalArgumentException("请假类型、有效日期范围和不超过500字的事由均为必填项");
        }
        if (hasLeaveConflict(currentUser.getId(), leaveRequest.getStartDate(), leaveRequest.getEndDate())) {
            throw new IllegalArgumentException("该时间段与已批准的请假记录重叠");
        }
        double leaveDays = calculateLeaveDays(leaveRequest.getStartDate(), leaveRequest.getEndDate());
        if (leaveDays <= 0) {
            throw new IllegalArgumentException("所选时间范围没有可计请假天数");
        }
        existing.setLeaveType(leaveRequest.getLeaveType());
        existing.setStartDate(leaveRequest.getStartDate());
        existing.setEndDate(leaveRequest.getEndDate());
        existing.setReason(leaveRequest.getReason().trim());
        existing.setProject(resolveProject(leaveRequest.getProject()));
        existing.setLeaveDays(leaveDays);
        return leaveRepository.save(existing);
    }

    @Override
    public void deleteLeave(Long id) {
        leaveRepository.deleteById(id);
    }

    @Override
    public LeaveRequest getLeaveById(Long id) {
        return leaveRepository.findById(id).orElse(null);
    }

    @Override
    public List<LeaveRequest> getAllLeaves() {
        return leaveRepository.findAll();
    }

    @Override
    public List<LeaveRequest> getLeavesByUser(Long userId) {
        return leaveRepository.findByApplicantId(userId);
    }

    @Override
    @Transactional
    public LeaveRequest applyLeave(LeaveRequest leaveRequest) {
        if (leaveRequest == null) {
            throw new IllegalArgumentException("请假申请内容不能为空");
        }
        User currentUser = getCurrentUser();
        if (currentUser == null) {
            throw new IllegalStateException("未找到当前登录用户");
        }
        if (leaveRequest.getLeaveType() == null) {
            throw new IllegalArgumentException("请假类型不能为空");
        }
        if (leaveRequest.getStartDate() == null || leaveRequest.getEndDate() == null) {
            throw new IllegalArgumentException("请假开始和结束时间不能为空");
        }
        if (leaveRequest.getEndDate().isBefore(leaveRequest.getStartDate())) {
            throw new IllegalArgumentException("请假结束时间不能早于开始时间");
        }
        if (isQuotaLimitedType(leaveRequest.getLeaveType()) &&
                leaveRequest.getStartDate().getYear() != leaveRequest.getEndDate().getYear()) {
            throw new IllegalArgumentException("跨年请假扣额规则尚未配置，请拆分申请或联系管理员");
        }
        if (leaveRequest.getReason() == null || leaveRequest.getReason().trim().isEmpty()) {
            throw new IllegalArgumentException("请假事由不能为空");
        }
        if (leaveRequest.getReason().trim().length() > 500) {
            throw new IllegalArgumentException("请假事由不能超过500个字符");
        }

        // 计算请假天数
        double leaveDays = calculateLeaveDays(leaveRequest.getStartDate(), leaveRequest.getEndDate());
        if (leaveDays <= 0) {
            throw new IllegalArgumentException("所选时间范围没有可计请假天数");
        }
        leaveRequest.setLeaveDays(leaveDays);

        // 先校验并绑定关联项目，再初始化余额
        leaveRequest.setApplicant(currentUser);
        leaveRequest.setProject(resolveProject(leaveRequest.getProject()));
        leaveRequest.setStatus(LeaveStatus.PENDING_MANAGER_APPROVAL);

        // 检查并初始化请假余额
        int year = leaveRequest.getStartDate().getYear();
        ensureLeaveBalanceInitialized(currentUser.getId(), year);

        // 只对有配额限制的请假类型检查余额
        if (isQuotaLimitedType(leaveRequest.getLeaveType())) {
            if (!checkLeaveBalance(currentUser.getId(), leaveRequest.getLeaveType(), year, leaveDays)) {
                Integer remainingDays = leaveBalanceRepository.getRemainingDays(
                    currentUser.getId(), year, leaveRequest.getLeaveType());
                throw new IllegalArgumentException(String.format("请假余额不足！%s剩余天数：%d天，申请天数：%.1f天",
                    leaveRequest.getLeaveType().getDisplayName(),
                    remainingDays != null ? remainingDays : 0,
                    leaveDays));
            }
        }

        // 检查请假冲突
        if (hasLeaveConflict(currentUser.getId(), leaveRequest.getStartDate(), leaveRequest.getEndDate())) {
            throw new IllegalArgumentException("该时间段已有请假记录");
        }

        User manager = getApproverResolver().resolveFirstStageApprover(currentUser, leaveRequest.getProject())
                .orElse(null);
        if (manager == null) {
            throw new IllegalStateException("未找到可处理该申请的审批人，请联系管理员配置审批角色");
        }

        // 保存请假申请
        LeaveRequest savedRequest = leaveRepository.save(leaveRequest);

        // 创建审批流程
        createApprovalFlow(savedRequest, manager);

        // 发送通知
        if (notificationService != null) {
            notificationService.sendLeaveApplicationNotification(savedRequest);
        }

        return savedRequest;
    }

    @Override
    @Transactional
    public LeaveRequest submitLeaveDraft(Long id) {
        User currentUser = getCurrentUser();
        if (currentUser == null) {
            throw new IllegalStateException("未找到当前登录用户");
        }
        LeaveRequest draft = leaveRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("请假草稿不存在"));
        if (draft.getApplicant() == null || !Objects.equals(draft.getApplicant().getId(), currentUser.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("只能提交自己的请假草稿");
        }
        if (draft.getStatus() != LeaveStatus.DRAFT) {
            throw new IllegalStateException("仅草稿状态的请假申请可以提交");
        }
        return applyLeave(draft);
    }

    @Override
    @Transactional
    public LeaveRequest approveLeave(Long id, String comment) {
        ApprovalFlow flow = findPendingApprovalFlow(id);
        approvalFlowService.updateApprovalFlowStatus(flow.getId(), "APPROVED", comment);
        return leaveRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("请假申请不存在"));
    }

    @Override
    @Transactional
    public LeaveRequest rejectLeave(Long id, String comment) {
        ApprovalFlow flow = findPendingApprovalFlow(id);
        approvalFlowService.updateApprovalFlowStatus(flow.getId(), "REJECTED", comment);
        return leaveRepository.findById(id).orElseThrow(() -> new IllegalArgumentException("请假申请不存在"));
    }

    @Override
    @Transactional
    public LeaveRequest cancelLeave(Long id) {
        ApprovalFlow flow = findPendingApprovalFlow(id);
        LeaveRequest leaveRequest = leaveRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new RuntimeException("请假申请不存在"));

        User currentUser = getCurrentUser();
        if (currentUser == null || leaveRequest.getApplicant() == null ||
                !leaveRequest.getApplicant().getId().equals(currentUser.getId())) {
            throw new org.springframework.security.access.AccessDeniedException("只能撤销自己的请假申请");
        }

        if (leaveRequest.getStatus() != LeaveStatus.PENDING_MANAGER_APPROVAL &&
                leaveRequest.getStatus() != LeaveStatus.PENDING_LEADER_APPROVAL &&
                leaveRequest.getStatus() != LeaveStatus.PENDING_HR_APPROVAL) {
            throw new IllegalStateException("只有待审批申请可以撤销");
        }

        flow.setStatus("CANCELLED");
        flow.setUpdateTime(new java.util.Date());
        approvalFlowRepository.save(flow);
        leaveRequest.setStatus(LeaveStatus.CANCELLED);
        return leaveRepository.save(leaveRequest);
    }

    @Override
    public List<LeaveRequest> getApprovalList() {
        User currentUser = getCurrentUser();
        if (currentUser == null) {
            throw new IllegalStateException("未找到当前登录用户");
        }
        return approvalFlowRepository.findByApproverIdAndRequestTypeAndStatus(
                currentUser.getId(), "LEAVE", "PENDING").stream()
            .map(ApprovalFlow::getLeaveRequest)
            .filter(Objects::nonNull)
            .collect(Collectors.toList());
    }

    @Override
    public List<LeaveRequest> getMyApplications() {
        User currentUser = getCurrentUser();
        return leaveRepository.findByApplicantId(currentUser.getId());
    }

    @Override
    public Page<LeaveRequest> getMyApplicationsPage(Pageable pageable) {
        User currentUser = getCurrentUser();
        return leaveRepository.findByApplicantId(currentUser.getId(), pageable);
    }

    @Override
    public List<LeaveRequest> getLeavesByStatus(LeaveStatus status) {
        User currentUser = getCurrentUser();
        if (currentUser == null) {
            throw new IllegalStateException("未找到当前登录用户");
        }
        if (hasLeaveAdministrationRole(currentUser)) {
            return leaveRepository.findByStatusIn(Collections.singletonList(status));
        }
        return leaveRepository.findByApplicantIdAndStatus(currentUser.getId(), status);
    }

    @Override
    public List<LeaveRequest> getLeavesByType(LeaveType type) {
        User currentUser = getCurrentUser();
        return leaveRepository.findByApplicantIdAndLeaveType(currentUser.getId(), type);
    }

    @Override
    public Map<String, Object> getLeaveStatistics(String startDate, String endDate) {
        User currentUser = getCurrentUser();
        LocalDateTime startDateTime = parseRangeStart(startDate);
        LocalDateTime endDateTime = parseRangeEnd(endDate);

        List<LeaveRequest> leaves = leaveRepository.findByApplicantIdAndDateRange(
            currentUser.getId(), startDateTime, endDateTime);

        Map<String, Object> statistics = new HashMap<>();

        // 汇总统计
        Map<String, Object> summary = new HashMap<>();
        summary.put("totalCount", leaves.size());
        summary.put("totalDays", leaves.stream().mapToDouble(
                leave -> leave.getLeaveDays() == null ? 0 : leave.getLeaveDays()).sum());
        summary.put("approvedCount", leaves.stream().filter(l -> l.getStatus() == LeaveStatus.APPROVED).count());
        summary.put("pendingCount", leaves.stream().filter(l ->
            l.getStatus() == LeaveStatus.PENDING_MANAGER_APPROVAL ||
            l.getStatus() == LeaveStatus.PENDING_LEADER_APPROVAL ||
            l.getStatus() == LeaveStatus.PENDING_HR_APPROVAL).count());

        // 按类型统计
        Map<LeaveType, DoubleSummaryStatistics> typeStats = leaves.stream()
            .filter(leave -> leave.getLeaveType() != null)
            .collect(Collectors.groupingBy(LeaveRequest::getLeaveType,
                    Collectors.summarizingDouble(leave -> leave.getLeaveDays() == null ? 0 : leave.getLeaveDays())));

        List<Map<String, Object>> typeDetails = new ArrayList<>();
        for (Map.Entry<LeaveType, DoubleSummaryStatistics> entry : typeStats.entrySet()) {
            Map<String, Object> detail = new HashMap<>();
            detail.put("type", entry.getKey().getDisplayName());
            detail.put("count", entry.getValue().getCount());
            detail.put("totalDays", entry.getValue().getSum());
            typeDetails.add(detail);
        }

        statistics.put("summary", summary);
        statistics.put("typeDetails", typeDetails);

        return statistics;
    }

    @Override
    public Map<String, Object> getDepartmentStatistics() {
        User currentUser = getCurrentUser();
        if (currentUser == null) {
            throw new IllegalStateException("未找到当前登录用户");
        }
        boolean organizationWide = hasLeaveAdministrationRole(currentUser);
        List<LeaveRequest> visibleLeaves = leaveRepository.findAll().stream()
            .filter(leave -> leave.getApplicant() != null)
            .filter(leave -> organizationWide || Objects.equals(
                    currentUser.getDepartment(), leave.getApplicant().getDepartment()))
            .collect(Collectors.toList());
        Map<String, Object> statistics = new HashMap<>();
        statistics.put("department", organizationWide ? null : currentUser.getDepartment());
        statistics.put("totalCount", visibleLeaves.size());
        statistics.put("totalDays", visibleLeaves.stream().mapToDouble(
                leave -> leave.getLeaveDays() == null ? 0 : leave.getLeaveDays()).sum());
        statistics.put("approvedCount", visibleLeaves.stream()
                .filter(leave -> leave.getStatus() == LeaveStatus.APPROVED).count());
        statistics.put("pendingCount", visibleLeaves.stream().filter(leave ->
                leave.getStatus() == LeaveStatus.PENDING_MANAGER_APPROVAL ||
                leave.getStatus() == LeaveStatus.PENDING_LEADER_APPROVAL ||
                leave.getStatus() == LeaveStatus.PENDING_HR_APPROVAL).count());
        statistics.put("rejectedCount", visibleLeaves.stream()
                .filter(leave -> leave.getStatus() == LeaveStatus.REJECTED).count());
        Map<String, Long> byType = visibleLeaves.stream().filter(leave -> leave.getLeaveType() != null)
                .collect(Collectors.groupingBy(leave -> leave.getLeaveType().name(), Collectors.counting()));
        statistics.put("byType", byType);
        return statistics;
    }

    @Override
    public Map<String, Object> getPersonalStatistics(Long userId, Integer year) {
        User currentUser = getCurrentUser();
        if (currentUser == null) {
            throw new IllegalStateException("未找到当前登录用户");
        }
        Long targetUserId = userId == null ? currentUser.getId() : userId;
        if (!targetUserId.equals(currentUser.getId()) && !hasLeaveAdministrationRole(currentUser)) {
            throw new org.springframework.security.access.AccessDeniedException("无权查看其他用户的请假统计");
        }
        ensureLeaveBalanceInitialized(targetUserId, year);
        List<LeaveBalance> balances = leaveBalanceRepository.findByUserIdAndYear(targetUserId, year);
        Map<String, Object> statistics = new HashMap<>();

        List<Map<String, Object>> balanceDetails = balances.stream().map(balance -> {
            Map<String, Object> detail = new HashMap<>();
            detail.put("type", balance.getLeaveType().getDisplayName());
            detail.put("total", balance.getTotalDays());
            detail.put("used", balance.getUsedDays());
            detail.put("remaining", balance.getRemainingDays());
            return detail;
        }).collect(Collectors.toList());

        statistics.put("year", year);
        statistics.put("balances", balanceDetails);

        return statistics;
    }

    @Override
    public List<LeaveBalance> getUserLeaveBalance(Long userId, Integer year) {
        User currentUser = getCurrentUser();
        if (currentUser == null) {
            throw new RuntimeException("未找到当前登录用户");
        }
        Long targetUserId = userId == null ? currentUser.getId() : userId;
        if (!targetUserId.equals(currentUser.getId()) && !hasLeaveAdministrationRole(currentUser)) {
            throw new org.springframework.security.access.AccessDeniedException("无权查看其他用户的请假余额");
        }
        ensureLeaveBalanceInitialized(targetUserId, year);
        return leaveBalanceRepository.findByUserIdAndYear(targetUserId, year);
    }

    @Override
    @Transactional
    public LeaveBalance updateLeaveBalance(Long userId, LeaveType leaveType, Integer year, Double usedDays) {
        Optional<LeaveBalance> balanceOpt = leaveBalanceRepository.findByUserIdAndYearAndLeaveType(userId, year, leaveType);

        if (!balanceOpt.isPresent()) {
            throw new RuntimeException("未找到对应的请假余额记录");
        }

        LeaveBalance balance = balanceOpt.get();
        balance.setUsedDays((int) Math.ceil(balance.getUsedDays() + usedDays));
        balance.calculateRemainingDays();

        return leaveBalanceRepository.save(balance);
    }

    @Override
    @Transactional
    public void initializeUserLeaveBalance(Long userId, Integer year) {
        User user = userRepository.findById(userId).orElseThrow(() -> new RuntimeException("用户不存在"));

        for (LeaveType type : LeaveType.values()) {
            if (!isQuotaLimitedType(type)) continue;

            Optional<LeaveBalance> existing = leaveBalanceRepository.findByUserIdAndYearAndLeaveType(userId, year, type);
            if (!existing.isPresent()) {
                LeaveBalance balance = new LeaveBalance();
                balance.setUser(user);
                balance.setLeaveType(type);
                balance.setYear(year);
                int totalDays = getInitialEntitlementDays(userId, year, type);
                balance.setTotalDays(totalDays);
                balance.setUsedDays(0);
                balance.setRemainingDays(totalDays);
                leaveBalanceRepository.save(balance);
            }
        }
    }

    // 确保用户请假余额已初始化
    private void ensureLeaveBalanceInitialized(Long userId, Integer year) {
        User user = userRepository.findById(userId).orElseThrow(() -> new RuntimeException("用户不存在"));

        for (LeaveType type : LeaveType.values()) {
            if (!isQuotaLimitedType(type)) continue;

            Optional<LeaveBalance> existing = leaveBalanceRepository.findByUserIdAndYearAndLeaveType(userId, year, type);
            if (!existing.isPresent()) {
                LeaveBalance balance = new LeaveBalance();
                balance.setUser(user);
                balance.setLeaveType(type);
                balance.setYear(year);
                int totalDays = getInitialEntitlementDays(userId, year, type);
                balance.setTotalDays(totalDays);
                balance.setUsedDays(0);
                balance.setRemainingDays(totalDays);
                leaveBalanceRepository.save(balance);
                log.info("初始化用户 {} 的 {} 年 {} 类型请假余额", user.getUsername(), year, type.getDisplayName());
            }
        }
    }

    @Override
    public boolean checkLeaveBalance(Long userId, LeaveType leaveType, Integer year, Double requestDays) {
        if (!isQuotaLimitedType(leaveType)) {
            return true; // 非配额限制类型不检查余额
        }

        Integer remainingDays = leaveBalanceRepository.getRemainingDays(userId, year, leaveType);
        return remainingDays != null && remainingDays >= requestDays;
    }

    @Override
    public boolean hasLeaveConflict(Long userId, LocalDateTime startDate, LocalDateTime endDate) {
        List<LeaveRequest> overlappingLeaves = leaveRepository.findOverlappingLeaves(
            startDate, endDate, LeaveStatus.APPROVED);

        return overlappingLeaves.stream()
            .anyMatch(leave -> leave.getApplicant() != null &&
                    Objects.equals(leave.getApplicant().getId(), userId));
    }

    @Override
    public byte[] exportLeaveRecords(Long userId, String startDate, String endDate) {
        try (Workbook workbook = new XSSFWorkbook()) {
            User currentUser = getCurrentUser();
            if (currentUser == null) {
                throw new IllegalStateException("未找到当前登录用户");
            }
            Long targetUserId = userId == null ? currentUser.getId() : userId;
            if (!Objects.equals(targetUserId, currentUser.getId()) && !hasLeaveAdministrationRole(currentUser)) {
                throw new org.springframework.security.access.AccessDeniedException("无权导出其他用户的请假记录");
            }
            Sheet sheet = workbook.createSheet("请假记录");

            // 创建表头
            Row headerRow = sheet.createRow(0);
            String[] headers = {"申请时间", "请假类型", "开始时间", "结束时间", "请假天数", "请假事由", "状态", "审批人", "审批时间"};

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            for (int i = 0; i < headers.length; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(headers[i]);
                cell.setCellStyle(headerStyle);
            }

            // 查询数据
            LocalDateTime start = parseRangeStart(startDate);
            LocalDateTime end = parseRangeEnd(endDate);
            List<LeaveRequest> leaves = leaveRepository.findByApplicantIdAndDateRange(targetUserId, start, end);

            // 填充数据
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
            int rowNum = 1;
            for (LeaveRequest leave : leaves) {
                Row row = sheet.createRow(rowNum++);
                row.createCell(0).setCellValue(leave.getCreateTime().format(formatter));
                row.createCell(1).setCellValue(leave.getLeaveType().getDisplayName());
                row.createCell(2).setCellValue(leave.getStartDate().format(formatter));
                row.createCell(3).setCellValue(leave.getEndDate().format(formatter));
                row.createCell(4).setCellValue(leave.getLeaveDays());
                row.createCell(5).setCellValue(leave.getReason());
                row.createCell(6).setCellValue(leave.getStatus().name());
                row.createCell(7).setCellValue(leave.getApprover() != null ? leave.getApprover().getRealName() : "");
                row.createCell(8).setCellValue(leave.getApproveTime() != null ? leave.getApproveTime().format(formatter) : "");
            }

            // 自动调整列宽
            for (int i = 0; i < headers.length; i++) {
                sheet.autoSizeColumn(i);
            }

            ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
            workbook.write(outputStream);
            return outputStream.toByteArray();

        } catch (org.springframework.security.access.AccessDeniedException e) {
            throw e;
        } catch (Exception e) {
            log.error("导出请假记录失败", e);
            throw new RuntimeException("导出失败：" + e.getMessage());
        }
    }

    // 辅助方法
    private User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getName() != null) {
            if (authentication.getPrincipal() instanceof User) {
                return (User) authentication.getPrincipal();
            }
            return userRepository.findByUsername(authentication.getName());
        }
        return null;
    }

    private ApprovalFlow findPendingApprovalFlow(Long leaveRequestId) {
        List<ApprovalFlow> pendingFlows = approvalFlowRepository.findPendingByLeaveRequestIdForUpdate(leaveRequestId);
        LeaveRequest leaveRequest = leaveRepository.findByIdForUpdate(leaveRequestId)
                .orElseThrow(() -> new IllegalArgumentException("请假申请不存在"));
        if (leaveRequest.getStatus() != LeaveStatus.PENDING_MANAGER_APPROVAL &&
                leaveRequest.getStatus() != LeaveStatus.PENDING_LEADER_APPROVAL &&
                leaveRequest.getStatus() != LeaveStatus.PENDING_HR_APPROVAL) {
            throw new IllegalStateException("请假申请当前状态不可审批: " + leaveRequest.getStatus());
        }
        if (pendingFlows.size() != 1) {
            throw new IllegalStateException("请假申请必须且只能有一个待处理审批节点");
        }
        return pendingFlows.get(0);
    }

    private int getInitialEntitlementDays(Long userId, Integer year, LeaveType leaveType) {
        if (leaveType == LeaveType.ANNUAL_LEAVE) {
            com.example.simpleoa.dto.leave.AnnualLeaveCalculation calculation =
                    annualLeaveRuleService.calculateAnnualLeave(userId, year);
            if (calculation == null || calculation.getTotalDays() == null) {
                throw new IllegalStateException("年假规则未返回有效额度");
            }
            try {
                return calculation.getTotalDays().intValueExact();
            } catch (ArithmeticException e) {
                throw new IllegalStateException("年假额度必须为整数天，当前小数额度规则尚未配置", e);
            }
        }
        return leaveType.getDefaultDays();
    }

    private boolean hasLeaveAdministrationRole(User user) {
        if (user == null || user.getRoles() == null) return false;
        return user.getRoles().stream().filter(Objects::nonNull).map(Role::getName)
                .anyMatch(name -> Arrays.asList("ROLE_ADMIN", "ADMIN", "ROLE_HR_MANAGER",
                        "HR_MANAGER", "ROLE_HR", "HR").contains(name));
    }

    private double calculateLeaveDays(LocalDateTime startDate, LocalDateTime endDate) {
        return calculateWorkingDays(startDate, endDate);
    }

    /**
     * 计算工作日天数（排除周末和法定节假日）
     */
    private double calculateWorkingDays(LocalDateTime startDateTime, LocalDateTime endDateTime) {
        if (startDateTime == null || endDateTime == null || endDateTime.isBefore(startDateTime)) {
            throw new IllegalArgumentException("请假开始和结束时间无效");
        }
        LocalDate startDate = startDateTime.toLocalDate();
        LocalDate endDate = endDateTime.toLocalDate();

        double workingDays = 0;
        LocalDate currentDate = startDate;

        while (!currentDate.isAfter(endDate)) {
            if (workdayService.isWorkday(currentDate)) {
                workingDays += 1;
            }
            currentDate = currentDate.plusDays(1);
        }

        return workingDays;
    }

    private LocalDateTime parseRangeStart(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) throw new IllegalArgumentException("开始日期不能为空");
        String value = dateStr.trim();
        if (value.length() == 7) return YearMonth.parse(value).atDay(1).atStartOfDay();
        if (value.length() == 10) return LocalDate.parse(value).atStartOfDay();
        return LocalDateTime.parse(value, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
    }

    private LocalDateTime parseRangeEnd(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) throw new IllegalArgumentException("结束日期不能为空");
        String value = dateStr.trim();
        if (value.length() == 7) return YearMonth.parse(value).atEndOfMonth().atTime(LocalTime.MAX);
        if (value.length() == 10) return LocalDate.parse(value).atTime(LocalTime.MAX);
        return LocalDateTime.parse(value, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
    }

    private void createApprovalFlow(LeaveRequest leaveRequest, User manager) {
        ApprovalFlow flow = new ApprovalFlow();
        flow.setLeaveRequest(leaveRequest);
        flow.setRequestType("LEAVE");
        flow.setStatus("PENDING");
        flow.setCreateTime(new java.util.Date());
        flow.setApprover(manager);

        approvalFlowRepository.save(flow);
    }

    private void updateApprovalFlow(Long leaveRequestId, String status, String comment) {
        // 更新审批流程状态
        List<ApprovalFlow> flows = approvalFlowRepository.findByLeaveRequestId(leaveRequestId);
        for (ApprovalFlow flow : flows) {
            if ("PENDING".equals(flow.getStatus())) {
                flow.setStatus(status);
                flow.setComment(comment);
                flow.setApprovalTime(java.sql.Date.valueOf(LocalDate.now()));
                approvalFlowRepository.save(flow);
                break;
            }
        }
    }

    private Project resolveProject(Project project) {
        if (project == null || project.getId() == null) {
            return null;
        }
        if (projectRepository == null) {
            return project;
        }
        return projectRepository.findById(project.getId())
                .orElseThrow(() -> new IllegalArgumentException("关联项目不存在"));
    }

    private LeaveApproverResolver getApproverResolver() {
        return leaveApproverResolver != null
                ? leaveApproverResolver
                : new LeaveApproverResolver(userRepository);
    }

    /**
     * 判断请假类型是否需要配额限制
     * 年假、病假、事假需要配额限制，其他类型按需申请
     */
    private boolean isQuotaLimitedType(LeaveType leaveType) {
        return leaveType == LeaveType.ANNUAL_LEAVE ||
               leaveType == LeaveType.SICK_LEAVE ||
               leaveType == LeaveType.PERSONAL_LEAVE;
    }
}

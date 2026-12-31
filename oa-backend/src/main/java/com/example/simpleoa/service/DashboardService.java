package com.example.simpleoa.service;

import com.example.simpleoa.dto.ApprovalListItemDTO;
import com.example.simpleoa.model.*;
import com.example.simpleoa.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
public class DashboardService {

    private static final Logger logger = LoggerFactory.getLogger(DashboardService.class);

    private static final int MIN_TREND_DAYS = 7;
    private static final int MAX_TREND_DAYS = 90;
    private static final int DEFAULT_PROJECT_DAYS = 30;
    private static final int MAX_PROJECT_SLICES = 6;
    private static final int WORKBENCH_LIMIT = 5;
    private static final double HOURS_PER_WORKDAY = 8.0;

    private static final List<LeaveStatus> PENDING_LEAVE_STATUSES = List.of(
            LeaveStatus.PENDING_MANAGER_APPROVAL,
            LeaveStatus.PENDING_LEADER_APPROVAL,
            LeaveStatus.PENDING_HR_APPROVAL
    );

    private static final List<ReimbursementStatus> PENDING_REIMBURSEMENT_STATUSES = List.of(
            ReimbursementStatus.PENDING_MANAGER_APPROVAL,
            ReimbursementStatus.PENDING_LEADER_APPROVAL,
            ReimbursementStatus.PENDING_FINANCE_REVIEW
    );

    private static final List<ReimbursementStatus> EXCLUDED_REIMBURSEMENT_STATUSES = List.of(
            ReimbursementStatus.DRAFT,
            ReimbursementStatus.REJECTED
    );

    private final UserRepository userRepository;
    private final ProjectRepository projectRepository;
    private final WorkTimeRecordRepository workTimeRecordRepository;
    private final BudgetRepository budgetRepository;
    private final ReimbursementRequestRepository reimbursementRequestRepository;
    private final LeaveRepository leaveRepository;
    private final TaskRepository taskRepository;
    private final ProjectService projectService;
    private final BudgetService budgetService;
    private final ApprovalFlowRepository approvalFlowRepository;
    private final BusinessTripRequestRepository businessTripRequestRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;
    private final WorkdayRepository workdayRepository;
    private final BudgetAlertRepository budgetAlertRepository;

    @Autowired
    public DashboardService(UserRepository userRepository,
                            ProjectRepository projectRepository,
                            WorkTimeRecordRepository workTimeRecordRepository,
                            BudgetRepository budgetRepository,
                            ReimbursementRequestRepository reimbursementRequestRepository,
                            LeaveRepository leaveRepository,
                            TaskRepository taskRepository,
                            ProjectService projectService,
                            BudgetService budgetService,
                            ApprovalFlowRepository approvalFlowRepository,
                            BusinessTripRequestRepository businessTripRequestRepository,
                            LeaveBalanceRepository leaveBalanceRepository,
                            WorkdayRepository workdayRepository,
                            BudgetAlertRepository budgetAlertRepository) {
        this.userRepository = userRepository;
        this.projectRepository = projectRepository;
        this.workTimeRecordRepository = workTimeRecordRepository;
        this.budgetRepository = budgetRepository;
        this.reimbursementRequestRepository = reimbursementRequestRepository;
        this.leaveRepository = leaveRepository;
        this.taskRepository = taskRepository;
        this.projectService = projectService;
        this.budgetService = budgetService;
        this.approvalFlowRepository = approvalFlowRepository;
        this.businessTripRequestRepository = businessTripRequestRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.workdayRepository = workdayRepository;
        this.budgetAlertRepository = budgetAlertRepository;
    }

    /**
     * 获取仪表盘基础统计数据（按登录用户与角色视角返回真实数据）
     */
    public Map<String, Object> getDashboardStats() {
        Map<String, Object> stats = new HashMap<>();
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = resolveCurrentUser(authentication);

        boolean admin = isAdmin(currentUser);
        boolean finance = isFinance(currentUser);
        boolean manager = isManager(currentUser);
        boolean budgetViewAll = hasBudgetViewAllPermission(authentication);
        boolean canViewAllBudget = admin || finance || budgetViewAll;
        boolean canViewBudget = canViewAllBudget || manager;
        boolean canViewTeamStats = admin || finance || manager;

        String roleScope = resolveRoleScope(admin, finance, manager);

        LocalDate today = LocalDate.now();
        LocalDate weekStart = today.minusDays(today.getDayOfWeek().getValue() - 1);
        LocalDate monthStart = today.withDayOfMonth(1);
        LocalDate monthEnd = today.withDayOfMonth(today.lengthOfMonth());
        LocalDateTime monthStartDateTime = monthStart.atStartOfDay();
        LocalDateTime monthEndDateTime = monthEnd.atTime(LocalTime.MAX);
        Date todayStartDate = Date.from(today.atStartOfDay(ZoneId.systemDefault()).toInstant());
        Date todayEndDate = Date.from(today.atTime(LocalTime.MAX).atZone(ZoneId.systemDefault()).toInstant());

        // 用户统计
        long userCount = userRepository.count();
        long activeUserCount = userRepository.countByEnabled(1);

        // 项目统计（保留全量兼容字段，同时返回个人/管辖维度）
        long totalProjectCount = projectRepository.count();
        long totalActiveProjectCount = countActiveProjects(projectRepository.countProjectsByStatus());
        long displayProjectCount = totalProjectCount;
        long displayActiveProjectCount = totalActiveProjectCount;

        if (currentUser != null && !admin && !finance) {
            List<Project> scopedProjects = manager
                    ? safeList(projectService.getProjectsByManagerId(currentUser.getId()))
                    : safeList(projectRepository.findByUserId(currentUser.getId()));
            displayProjectCount = scopedProjects.size();
            displayActiveProjectCount = scopedProjects.stream()
                    .filter(this::isProjectActive)
                    .count();
        }

        // 待审批统计（真实待我审批数量，覆盖全部审批流类型）
        long pendingApprovalCount = 0L;
        long todayApprovalCount = 0L;
        if (currentUser != null) {
            pendingApprovalCount = approvalFlowRepository.countByApproverIdAndStatus(currentUser.getId(), "PENDING");
            todayApprovalCount = approvalFlowRepository.countByApproverIdAndStatusAndCreateTimeBetween(
                    currentUser.getId(), "PENDING", todayStartDate, todayEndDate);
        }

        // 本人审批中的申请统计
        long myPendingLeaveCount = 0L;
        long myPendingReimbursementCount = 0L;
        long myPendingTripCount = 0L;
        if (currentUser != null) {
            myPendingLeaveCount = safeCount(() ->
                    leaveRepository.countByApplicantIdAndStatusIn(currentUser.getId(), PENDING_LEAVE_STATUSES));
            myPendingReimbursementCount = safeCount(() ->
                    reimbursementRequestRepository.countByApplicantIdAndStatusIn(
                            currentUser.getId(), PENDING_REIMBURSEMENT_STATUSES));
            myPendingTripCount = safeCount(() ->
                    businessTripRequestRepository.countByApplicantIdAndStatus(
                            currentUser.getId(), BusinessTripStatus.PENDING));
        }
        long myPendingRequestCount = myPendingLeaveCount + myPendingReimbursementCount + myPendingTripCount;

        // 预算统计（按权限控制）
        double totalBudget = 0.0;
        double totalExpenses = 0.0;
        double budgetUtilization = 0.0;
        long unresolvedBudgetAlertCount = 0L;
        if (currentUser != null && canViewBudget) {
            try {
                if (canViewAllBudget) {
                    totalBudget = defaultDouble(budgetRepository.sumTotalAmount());
                    totalExpenses = defaultDouble(budgetRepository.sumUsedAmount());
                    unresolvedBudgetAlertCount = defaultLong(budgetAlertRepository.countByStatus("未解决"));
                } else {
                    List<Project> managedProjects = safeList(projectService.getProjectsByManagerId(currentUser.getId()));
                    for (Project project : managedProjects) {
                        totalBudget += defaultDouble(budgetService.getTotalBudgetAmountByProject(project.getId()));
                        totalExpenses += defaultDouble(budgetService.getTotalUsedAmountByProject(project.getId()));
                        unresolvedBudgetAlertCount += defaultLong(
                                budgetAlertRepository.countByBudget_ProjectIdAndStatus(project.getId(), "未解决"));
                    }
                }
                budgetUtilization = totalBudget > 0
                        ? roundTwoDecimals((totalExpenses / totalBudget) * 100.0)
                        : 0.0;
            } catch (Exception e) {
                logger.warn("获取预算统计失败: {}", e.getMessage());
                totalBudget = 0.0;
                totalExpenses = 0.0;
                budgetUtilization = 0.0;
                unresolvedBudgetAlertCount = 0L;
            }
        }

        // 工时统计：默认返回当前用户个人工时
        double todayWorkHours = 0.0;
        double weekWorkHours = 0.0;
        double monthWorkHours = 0.0;
        if (currentUser != null) {
            todayWorkHours = roundOneDecimal(defaultDouble(
                    workTimeRecordRepository.sumHoursByUserAndDateBetween(currentUser, today, today)));
            weekWorkHours = roundOneDecimal(defaultDouble(
                    workTimeRecordRepository.sumHoursByUserAndDateBetween(currentUser, weekStart, today)));
            monthWorkHours = roundOneDecimal(defaultDouble(
                    workTimeRecordRepository.sumHoursByUserAndDateBetween(currentUser, monthStart, today)));
        }

        // 团队工时（仅管理/财务/项目经理视角提供）
        double teamTodayWorkHours = 0.0;
        double teamMonthWorkHours = 0.0;
        if (canViewTeamStats) {
            teamTodayWorkHours = roundOneDecimal(defaultDouble(
                    workTimeRecordRepository.sumHoursByDateRange(today, today)));
            teamMonthWorkHours = roundOneDecimal(defaultDouble(
                    workTimeRecordRepository.sumHoursByDateRange(monthStart, today)));
        }

        // 本月实际工作日与个人工时目标
        int monthWorkdayCount = calculateMonthWorkdayCount(today.getYear(), today.getMonthValue());
        double monthTargetHours = monthWorkdayCount * HOURS_PER_WORKDAY;

        // 本月有效报销统计（排除草稿与已拒绝）
        long monthReimbursementCount = 0L;
        double monthReimbursementAmount = 0.0;
        if (canViewBudget) {
            try {
                List<Object[]> aggRows = reimbursementRequestRepository
                        .sumAndCountByCreateTimeBetweenExcludingStatuses(
                                monthStartDateTime, monthEndDateTime, EXCLUDED_REIMBURSEMENT_STATUSES);
                if (aggRows != null && !aggRows.isEmpty() && aggRows.get(0) != null) {
                    Object[] row = aggRows.get(0);
                    monthReimbursementCount = toLong(row[0]);
                    monthReimbursementAmount = roundTwoDecimals(toDouble(row[1]));
                }
            } catch (Exception e) {
                logger.warn("获取本月报销统计失败: {}", e.getMessage());
            }
        }

        // 本月请假统计
        long monthLeaveCount = safeCount(() ->
                leaveRepository.countByCreateTimeBetween(monthStartDateTime, monthEndDateTime));

        // 任务统计
        long myTaskCount = 0L;
        long pendingTaskCount = 0L;
        if (currentUser != null) {
            myTaskCount = safeCount(() -> taskRepository.countByAssignee(currentUser));
            pendingTaskCount = safeCount(() -> taskRepository.countPendingTasksByAssignee(currentUser));
        }

        // 个人当年年假余额
        Integer annualLeaveRemaining = null;
        Integer annualLeaveUsed = null;
        if (currentUser != null) {
            try {
                Optional<LeaveBalance> annualOpt = leaveBalanceRepository
                        .findByUserIdAndYearAndLeaveType(
                                currentUser.getId(), today.getYear(), LeaveType.ANNUAL_LEAVE);
                if (annualOpt.isPresent()) {
                    LeaveBalance lb = annualOpt.get();
                    annualLeaveRemaining = lb.getRemainingDays();
                    annualLeaveUsed = lb.getUsedDays();
                }
            } catch (Exception e) {
                logger.warn("获取年假余额失败: {}", e.getMessage());
            }
        }

        stats.put("userCount", userCount);
        stats.put("activeUserCount", activeUserCount);
        stats.put("projectCount", totalProjectCount);
        stats.put("activeProjectCount", totalActiveProjectCount);
        stats.put("myProjectCount", displayProjectCount);
        stats.put("myActiveProjectCount", displayActiveProjectCount);
        stats.put("pendingApprovalCount", pendingApprovalCount);
        stats.put("todayApprovalCount", todayApprovalCount);
        stats.put("myPendingRequestCount", myPendingRequestCount);
        stats.put("myPendingLeaveCount", myPendingLeaveCount);
        stats.put("myPendingReimbursementCount", myPendingReimbursementCount);
        stats.put("myPendingTripCount", myPendingTripCount);
        stats.put("budgetUtilization", budgetUtilization);
        stats.put("totalBudget", roundTwoDecimals(totalBudget));
        stats.put("totalExpenses", roundTwoDecimals(totalExpenses));
        stats.put("unresolvedBudgetAlertCount", unresolvedBudgetAlertCount);
        stats.put("todayWorkHours", todayWorkHours);
        stats.put("weekWorkHours", weekWorkHours);
        stats.put("monthWorkHours", monthWorkHours);
        stats.put("monthWorkdayCount", monthWorkdayCount);
        stats.put("monthTargetHours", monthTargetHours);
        stats.put("teamTodayWorkHours", teamTodayWorkHours);
        stats.put("teamMonthWorkHours", teamMonthWorkHours);
        stats.put("monthReimbursementAmount", monthReimbursementAmount);
        stats.put("monthReimbursementCount", monthReimbursementCount);
        stats.put("monthLeaveCount", monthLeaveCount);
        stats.put("myTaskCount", myTaskCount);
        stats.put("pendingTaskCount", pendingTaskCount);
        stats.put("annualLeaveRemaining", annualLeaveRemaining);
        stats.put("annualLeaveUsed", annualLeaveUsed);
        stats.put("canViewTeamStats", canViewTeamStats);
        stats.put("canViewBudget", canViewBudget);
        stats.put("roleScope", roleScope);

        return stats;
    }

    /**
     * 获取工时趋势数据（兼容单参调用）
     */
    public Map<String, Object> getWorktimeTrends(int days) {
        return getWorktimeTrends(days, "personal");
    }

    /**
     * 获取工时趋势数据（单次 GROUP BY 查询 + 内存补齐缺失日期）
     */
    public Map<String, Object> getWorktimeTrends(int days, String requestedScope) {
        int safeDays = Math.max(MIN_TREND_DAYS, Math.min(MAX_TREND_DAYS, days));
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = resolveCurrentUser(authentication);
        String scope = resolveEffectiveScope(requestedScope, authentication, currentUser);

        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(safeDays - 1L);

        List<Object[]> rows;
        if ("team".equals(scope)) {
            rows = safeList(workTimeRecordRepository.sumDailyHoursByDateRange(startDate, endDate));
        } else if (currentUser != null) {
            rows = safeList(workTimeRecordRepository.sumDailyHoursByUserAndDateRange(
                    currentUser.getId(), startDate, endDate));
        } else {
            rows = Collections.emptyList();
        }

        Map<LocalDate, Double> hoursByDate = new HashMap<>();
        for (Object[] row : rows) {
            if (row == null || row.length < 2 || row[0] == null) continue;
            LocalDate date = toLocalDate(row[0]);
            if (date != null) {
                hoursByDate.put(date, toDouble(row[1]));
            }
        }

        List<Map<String, Object>> dailyTrends = new ArrayList<>();
        double totalHours = 0.0;
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            double hours = roundOneDecimal(hoursByDate.getOrDefault(date, 0.0));
            totalHours += hours;

            Map<String, Object> item = new HashMap<>();
            item.put("date", date.getMonthValue() + "/" + date.getDayOfMonth());
            item.put("fullDate", date.toString());
            item.put("hours", hours);
            dailyTrends.add(item);
        }

        double avgHours = safeDays > 0 ? roundOneDecimal(totalHours / safeDays) : 0.0;

        Map<String, Object> result = new HashMap<>();
        result.put("dailyTrends", dailyTrends);
        result.put("scope", scope);
        result.put("totalHours", roundOneDecimal(totalHours));
        result.put("avgHours", avgHours);
        return result;
    }

    /**
     * 获取项目工时分布数据（兼容无参调用）
     */
    public Map<String, Object> getProjectStats() {
        return getProjectStats("personal", DEFAULT_PROJECT_DAYS);
    }

    /**
     * 获取项目工时分布数据（单次 GROUP BY 查询，超过 6 个项目归并“其他项目”）
     */
    public Map<String, Object> getProjectStats(String requestedScope, int days) {
        int safeDays = days <= 0 ? DEFAULT_PROJECT_DAYS : Math.max(MIN_TREND_DAYS, Math.min(365, days));
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = resolveCurrentUser(authentication);
        String scope = resolveEffectiveScope(requestedScope, authentication, currentUser);

        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(safeDays - 1L);

        List<Object[]> rows;
        if ("team".equals(scope)) {
            rows = safeList(workTimeRecordRepository.sumProjectHoursByDateRange(startDate, endDate));
        } else if (currentUser != null) {
            rows = safeList(workTimeRecordRepository.sumProjectHoursByUserAndDateRange(
                    currentUser.getId(), startDate, endDate));
        } else {
            rows = Collections.emptyList();
        }

        List<Map<String, Object>> projectWorkHours = new ArrayList<>();
        double totalHours = 0.0;
        double otherHours = 0.0;
        int index = 0;

        for (Object[] row : rows) {
            if (row == null || row.length < 2) continue;
            double value = roundOneDecimal(toDouble(row[1]));
            if (value <= 0) continue;

            totalHours += value;
            String name = row[0] != null ? row[0].toString() : "未命名项目";
            if (index < MAX_PROJECT_SLICES) {
                Map<String, Object> item = new HashMap<>();
                item.put("name", name);
                item.put("value", value);
                projectWorkHours.add(item);
            } else {
                otherHours += value;
            }
            index++;
        }

        if (otherHours > 0) {
            Map<String, Object> other = new HashMap<>();
            other.put("name", "其他项目");
            other.put("value", roundOneDecimal(otherHours));
            projectWorkHours.add(other);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("projectWorkHours", projectWorkHours);
        result.put("totalHours", roundOneDecimal(totalHours));
        result.put("scope", scope);
        result.put("days", safeDays);
        return result;
    }

    /**
     * 获取待办审批类型分布（兼容无参调用）
     */
    public Map<String, Object> getApprovalStats() {
        return getApprovalStats("personal");
    }

    /**
     * 获取真实待审批分布（仅统计 status = PENDING）
     */
    public Map<String, Object> getApprovalStats(String requestedScope) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = resolveCurrentUser(authentication);
        String scope = resolveEffectiveScope(requestedScope, authentication, currentUser);

        List<Object[]> rows;
        if ("team".equals(scope)) {
            rows = safeList(approvalFlowRepository.countByStatusGroupByRequestType("PENDING"));
        } else if (currentUser != null) {
            rows = safeList(approvalFlowRepository.countByApproverIdAndStatusGroupByRequestType(
                    currentUser.getId(), "PENDING"));
        } else {
            rows = Collections.emptyList();
        }

        Map<String, Long> grouped = new LinkedHashMap<>();
        long totalCount = 0L;
        for (Object[] row : rows) {
            if (row == null || row.length < 2) continue;
            long count = toLong(row[1]);
            if (count <= 0) continue;
            String label = mapApprovalTypeLabel(row[0] != null ? row[0].toString() : null);
            grouped.merge(label, count, Long::sum);
            totalCount += count;
        }

        List<Map<String, Object>> approvalTypeDistribution = new ArrayList<>();
        for (Map.Entry<String, Long> entry : grouped.entrySet()) {
            Map<String, Object> item = new HashMap<>();
            item.put("name", entry.getKey());
            item.put("value", entry.getValue());
            approvalTypeDistribution.add(item);
        }

        Map<String, Object> result = new HashMap<>();
        result.put("approvalTypeDistribution", approvalTypeDistribution);
        result.put("totalCount", totalCount);
        result.put("scope", scope);
        return result;
    }

    /**
     * 获取工作台明细数据：待我审批、我的近期申请、我的假期余额、我的待办任务
     */
    public Map<String, Object> getWorkbenchData() {
        Map<String, Object> workbench = new HashMap<>();
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        User currentUser = resolveCurrentUser(authentication);

        if (currentUser == null) {
            workbench.put("pendingApprovals", Collections.emptyList());
            workbench.put("myRecentRequests", Collections.emptyList());
            workbench.put("leaveBalances", Collections.emptyList());
            workbench.put("myPendingTasks", Collections.emptyList());
            return workbench;
        }

        workbench.put("pendingApprovals", buildPendingApprovalItems(currentUser.getId()));
        workbench.put("myRecentRequests", buildMyRecentRequests(currentUser.getId()));
        workbench.put("leaveBalances", buildLeaveBalanceItems(currentUser.getId(), LocalDate.now().getYear()));
        workbench.put("myPendingTasks", buildMyPendingTaskItems(currentUser));
        return workbench;
    }

    private List<Map<String, Object>> buildPendingApprovalItems(Long userId) {
        List<Map<String, Object>> items = new ArrayList<>();
        try {
            Page<ApprovalListItemDTO> page = approvalFlowRepository.findApprovalListItemsPaged(
                    userId, null, null, null, "PENDING", null, PageRequest.of(0, WORKBENCH_LIMIT));
            if (page == null || page.getContent() == null) {
                return items;
            }
            for (ApprovalListItemDTO dto : page.getContent()) {
                Map<String, Object> item = new HashMap<>();
                item.put("id", dto.getId());
                item.put("requestType", dto.getRequestType());
                item.put("typeLabel", mapApprovalTypeLabel(dto.getRequestType()));
                item.put("applicantName", resolveApprovalApplicantName(dto));
                item.put("title", resolveApprovalTitle(dto));
                item.put("summary", resolveApprovalSummary(dto));
                item.put("createTime", dto.getCreateTime());
                items.add(item);
            }
        } catch (Exception e) {
            logger.warn("获取待审批明细失败: {}", e.getMessage());
        }
        return items;
    }

    private List<Map<String, Object>> buildMyRecentRequests(Long userId) {
        List<Map<String, Object>> all = new ArrayList<>();

        try {
            for (LeaveRequest lr : safeList(leaveRepository.findTop5ByApplicantIdOrderByCreateTimeDesc(userId))) {
                Map<String, Object> item = new HashMap<>();
                String typeName = lr.getLeaveType() != null ? lr.getLeaveType().getDisplayName() : "请假";
                double days = lr.getLeaveDays() != null ? lr.getLeaveDays() : 0.0;
                item.put("id", lr.getId());
                item.put("category", "LEAVE");
                item.put("categoryLabel", "请假");
                item.put("title", typeName);
                item.put("summary", days > 0 ? formatDays(days) + "天" : defaultString(lr.getReason(), "请假申请"));
                String statusName = lr.getStatus() != null ? lr.getStatus().name() : "";
                item.put("status", statusName);
                item.put("statusLabel", mapLeaveStatusLabel(lr.getStatus()));
                item.put("statusTone", mapLeaveStatusTone(lr.getStatus()));
                item.put("createTime", lr.getCreateTime());
                item.put("route", "/leave-management");
                all.add(item);
            }
        } catch (Exception e) {
            logger.warn("获取近期请假申请失败: {}", e.getMessage());
        }

        try {
            for (BusinessTripRequest btr : safeList(
                    businessTripRequestRepository.findTop5ByApplicantIdOrderByCreateTimeDesc(userId))) {
                Map<String, Object> item = new HashMap<>();
                String destination = defaultString(btr.getDestination(), "未填写目的地");
                String daysText = btr.getDays() != null ? btr.getDays() + "天" : "";
                item.put("id", btr.getId());
                item.put("category", "BUSINESS_TRIP");
                item.put("categoryLabel", "出差");
                item.put("title", "出差 · " + destination);
                item.put("summary", !daysText.isEmpty() ? daysText : defaultString(btr.getPurpose(), "出差申请"));
                String statusName = btr.getStatus() != null ? btr.getStatus().name() : "";
                item.put("status", statusName);
                item.put("statusLabel", mapTripStatusLabel(btr.getStatus()));
                item.put("statusTone", mapTripStatusTone(btr.getStatus()));
                item.put("createTime", btr.getCreateTime());
                item.put("route", "/travel-management");
                all.add(item);
            }
        } catch (Exception e) {
            logger.warn("获取近期出差申请失败: {}", e.getMessage());
        }

        try {
            for (ReimbursementRequest rr : safeList(
                    reimbursementRequestRepository.findTop5ByApplicantIdOrderByCreateTimeDesc(userId))) {
                Map<String, Object> item = new HashMap<>();
                BigDecimal amount = rr.getTotalAmount() != null ? rr.getTotalAmount() : BigDecimal.ZERO;
                item.put("id", rr.getId());
                item.put("category", "REIMBURSEMENT");
                item.put("categoryLabel", "报销");
                item.put("title", defaultString(rr.getTitle(), "报销申请"));
                item.put("summary", "¥" + String.format(Locale.CHINA, "%,.2f", amount));
                String statusName = rr.getStatus() != null ? rr.getStatus().name() : "";
                item.put("status", statusName);
                item.put("statusLabel", mapReimbursementStatusLabel(rr.getStatus()));
                item.put("statusTone", mapReimbursementStatusTone(rr.getStatus()));
                item.put("createTime", rr.getCreateTime());
                item.put("route", "/reimbursement");
                all.add(item);
            }
        } catch (Exception e) {
            logger.warn("获取近期报销申请失败: {}", e.getMessage());
        }

        all.sort((a, b) -> compareTimeDesc(a.get("createTime"), b.get("createTime")));
        return all.size() > WORKBENCH_LIMIT ? new ArrayList<>(all.subList(0, WORKBENCH_LIMIT)) : all;
    }

    private List<Map<String, Object>> buildLeaveBalanceItems(Long userId, int year) {
        List<Map<String, Object>> items = new ArrayList<>();
        try {
            List<LeaveBalance> balances = safeList(leaveBalanceRepository.findByUserIdAndYear(userId, year));
            for (LeaveBalance lb : balances) {
                if (lb == null || lb.getLeaveType() == null) continue;
                Map<String, Object> item = new HashMap<>();
                item.put("leaveType", lb.getLeaveType().name());
                item.put("label", lb.getLeaveType().getDisplayName());
                item.put("totalDays", lb.getTotalDays());
                item.put("usedDays", lb.getUsedDays());
                item.put("remainingDays", lb.getRemainingDays());
                items.add(item);
            }
        } catch (Exception e) {
            logger.warn("获取假期余额失败: {}", e.getMessage());
        }
        return items;
    }

    private List<Map<String, Object>> buildMyPendingTaskItems(User currentUser) {
        List<Map<String, Object>> items = new ArrayList<>();
        try {
            List<Task> tasks = safeList(taskRepository.findPendingTasksByAssignee(
                    currentUser, PageRequest.of(0, WORKBENCH_LIMIT)));
            for (Task task : tasks) {
                if (task == null) continue;
                Map<String, Object> item = new HashMap<>();
                item.put("id", task.getId());
                item.put("name", defaultString(task.getName(), "未命名任务"));
                item.put("projectName", task.getProject() != null ? task.getProject().getName() : "");
                item.put("status", task.getStatus());
                item.put("priority", task.getPriority());
                item.put("dueDate", task.getDueDate() != null ? task.getDueDate().toString() : null);
                items.add(item);
            }
        } catch (Exception e) {
            logger.warn("获取待办任务失败: {}", e.getMessage());
        }
        return items;
    }

    private int calculateMonthWorkdayCount(int year, int month) {
        try {
            List<Workday> configuredWorkdays = safeList(workdayRepository.findByYearAndMonth(year, month));
            if (!configuredWorkdays.isEmpty()) {
                return configuredWorkdays.size();
            }
        } catch (Exception e) {
            logger.warn("读取工作日配置失败，回退至自然工作日估算: {}", e.getMessage());
        }

        YearMonth ym = YearMonth.of(year, month);
        int count = 0;
        for (int day = 1; day <= ym.lengthOfMonth(); day++) {
            DayOfWeek dow = ym.atDay(day).getDayOfWeek();
            if (dow != DayOfWeek.SATURDAY && dow != DayOfWeek.SUNDAY) {
                count++;
            }
        }
        return count;
    }

    private User resolveCurrentUser(Authentication authentication) {
        if (authentication != null && authentication.getPrincipal() instanceof User user) {
            return user;
        }
        return null;
    }

    private String resolveEffectiveScope(String requestedScope, Authentication authentication, User currentUser) {
        if (!"team".equalsIgnoreCase(requestedScope)) {
            return "personal";
        }
        return canViewTeamStats(currentUser) ? "team" : "personal";
    }

    private boolean canViewTeamStats(User user) {
        return isAdmin(user) || isFinance(user) || isManager(user);
    }

    private boolean isAdmin(User user) {
        if (user == null) return false;
        if ("admin".equalsIgnoreCase(user.getUsername())) return true;
        return hasRoleMatching(user, name ->
                "ROLE_ADMIN".equalsIgnoreCase(name)
                        || "ADMIN".equalsIgnoreCase(name)
                        || name.contains("管理员"));
    }

    private boolean isFinance(User user) {
        return hasRoleMatching(user, name ->
                "ROLE_FINANCE".equalsIgnoreCase(name)
                        || "FINANCE".equalsIgnoreCase(name)
                        || name.contains("财务"));
    }

    private boolean isManager(User user) {
        return hasRoleMatching(user, name ->
                "ROLE_MANAGER".equalsIgnoreCase(name)
                        || "MANAGER".equalsIgnoreCase(name)
                        || "ROLE_PROJECT_MANAGER".equalsIgnoreCase(name)
                        || "PROJECT_MANAGER".equalsIgnoreCase(name)
                        || "ROLE_HR_MANAGER".equalsIgnoreCase(name)
                        || "HR_MANAGER".equalsIgnoreCase(name)
                        || "项目经理".equals(name));
    }

    private boolean hasRoleMatching(User user, java.util.function.Predicate<String> matcher) {
        if (user == null || user.getRoles() == null) return false;
        return user.getRoles().stream()
                .map(Role::getName)
                .filter(Objects::nonNull)
                .anyMatch(matcher);
    }

    private boolean hasBudgetViewAllPermission(Authentication authentication) {
        if (authentication == null || authentication.getAuthorities() == null) return false;
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> "budget:view:all".equals(authority.getAuthority()));
    }

    private String resolveRoleScope(boolean admin, boolean finance, boolean manager) {
        if (admin) return "ADMIN";
        if (finance) return "FINANCE";
        if (manager) return "MANAGER";
        return "EMPLOYEE";
    }

    private long countActiveProjects(List<Object[]> statusCounts) {
        long active = 0L;
        for (Object[] row : safeList(statusCounts)) {
            if (row == null || row.length < 2 || row[0] == null) continue;
            String status = row[0].toString().toUpperCase(Locale.ROOT);
            if (!"COMPLETED".equals(status) && !"CLOSED".equals(status) && !"CANCELLED".equals(status)) {
                active += toLong(row[1]);
            }
        }
        return active;
    }

    private boolean isProjectActive(Project project) {
        if (project == null || project.getStatus() == null) return true;
        String status = project.getStatus().name();
        return !"COMPLETED".equals(status) && !"CLOSED".equals(status) && !"CANCELLED".equals(status);
    }

    private String mapApprovalTypeLabel(String requestType) {
        if (requestType == null) return "其他审批";
        return switch (requestType.toUpperCase(Locale.ROOT)) {
            case "WORKTIME" -> "工时审批";
            case "LEAVE" -> "请假申请";
            case "BUSINESS_TRIP" -> "出差申请";
            case "REIMBURSEMENT" -> "报销申请";
            case "BUDGET_APPROVAL", "BUDGET_CHANGE" -> "预算审批";
            default -> "其他审批";
        };
    }

    private String resolveApprovalApplicantName(ApprovalListItemDTO dto) {
        ApprovalListItemDTO.UserItem user = null;
        if (dto.getWorkTimeRecord() != null) user = dto.getWorkTimeRecord().getUser();
        else if (dto.getLeaveRequest() != null) user = dto.getLeaveRequest().getApplicant();
        else if (dto.getBusinessTripRequest() != null) user = dto.getBusinessTripRequest().getApplicant();
        else if (dto.getReimbursementRequest() != null) user = dto.getReimbursementRequest().getApplicant();
        else if (dto.getBudget() != null) user = dto.getBudget().getCreatedBy();
        if (user == null) return "未知申请人";
        return defaultString(user.getRealName(), defaultString(user.getUsername(), "未知申请人"));
    }

    private String resolveApprovalTitle(ApprovalListItemDTO dto) {
        if (dto.getWorkTimeRecord() != null) {
            String projectName = dto.getWorkTimeRecord().getProject() != null
                    ? dto.getWorkTimeRecord().getProject().getName() : "工时记录";
            return defaultString(projectName, "工时记录");
        }
        if (dto.getLeaveRequest() != null) {
            LeaveType type = dto.getLeaveRequest().getLeaveType();
            return type != null ? type.getDisplayName() : "请假申请";
        }
        if (dto.getBusinessTripRequest() != null) {
            return "出差 · " + defaultString(dto.getBusinessTripRequest().getDestination(), "未填写目的地");
        }
        if (dto.getReimbursementRequest() != null) {
            return defaultString(dto.getReimbursementRequest().getTitle(), "报销申请");
        }
        if (dto.getBudget() != null) {
            return defaultString(dto.getBudget().getName(), "预算审批");
        }
        return mapApprovalTypeLabel(dto.getRequestType());
    }

    private String resolveApprovalSummary(ApprovalListItemDTO dto) {
        if (dto.getWorkTimeRecord() != null) {
            Double hours = dto.getWorkTimeRecord().getHours();
            LocalDate date = dto.getWorkTimeRecord().getDate();
            return (date != null ? date + " · " : "") + (hours != null ? formatDays(hours) + "h" : "");
        }
        if (dto.getLeaveRequest() != null) {
            Double days = dto.getLeaveRequest().getLeaveDays();
            return days != null ? formatDays(days) + "天" : defaultString(dto.getLeaveRequest().getReason(), "");
        }
        if (dto.getBusinessTripRequest() != null) {
            Integer days = dto.getBusinessTripRequest().getDays();
            return days != null ? days + "天" : defaultString(dto.getBusinessTripRequest().getReason(), "");
        }
        if (dto.getReimbursementRequest() != null && dto.getReimbursementRequest().getTotalAmount() != null) {
            return "¥" + String.format(Locale.CHINA, "%,.2f", dto.getReimbursementRequest().getTotalAmount());
        }
        if (dto.getBudget() != null && dto.getBudget().getTotalAmount() != null) {
            return "¥" + String.format(Locale.CHINA, "%,.0f", dto.getBudget().getTotalAmount());
        }
        return "";
    }

    private String mapLeaveStatusLabel(LeaveStatus status) {
        if (status == null) return "未知";
        return switch (status) {
            case DRAFT -> "草稿";
            case PENDING_MANAGER_APPROVAL -> "待经理审批";
            case PENDING_LEADER_APPROVAL -> "待领导审批";
            case PENDING_HR_APPROVAL -> "待人事审批";
            case APPROVED -> "已通过";
            case REJECTED -> "已驳回";
            case CANCELLED -> "已撤销";
        };
    }

    private String mapLeaveStatusTone(LeaveStatus status) {
        if (status == null) return "info";
        return switch (status) {
            case APPROVED -> "success";
            case REJECTED -> "danger";
            case PENDING_MANAGER_APPROVAL, PENDING_LEADER_APPROVAL, PENDING_HR_APPROVAL -> "warning";
            default -> "info";
        };
    }

    private String mapTripStatusLabel(BusinessTripStatus status) {
        if (status == null) return "未知";
        return switch (status) {
            case DRAFT -> "草稿";
            case PENDING -> "审批中";
            case APPROVED -> "已通过";
            case REJECTED -> "已驳回";
        };
    }

    private String mapTripStatusTone(BusinessTripStatus status) {
        if (status == null) return "info";
        return switch (status) {
            case APPROVED -> "success";
            case REJECTED -> "danger";
            case PENDING -> "warning";
            default -> "info";
        };
    }

    private String mapReimbursementStatusLabel(ReimbursementStatus status) {
        if (status == null) return "未知";
        return switch (status) {
            case DRAFT -> "草稿";
            case PENDING_MANAGER_APPROVAL -> "待经理审批";
            case PENDING_LEADER_APPROVAL -> "待领导审批";
            case PENDING_FINANCE_REVIEW -> "待财务审查";
            case APPROVED -> "已通过";
            case RETURNED -> "待修改";
            case REJECTED -> "已拒绝";
        };
    }

    private String mapReimbursementStatusTone(ReimbursementStatus status) {
        if (status == null) return "info";
        return switch (status) {
            case APPROVED -> "success";
            case REJECTED -> "danger";
            case RETURNED -> "warning";
            case PENDING_MANAGER_APPROVAL, PENDING_LEADER_APPROVAL, PENDING_FINANCE_REVIEW -> "warning";
            default -> "info";
        };
    }

    private int compareTimeDesc(Object a, Object b) {
        Instant ia = toInstant(a);
        Instant ib = toInstant(b);
        if (ia == null && ib == null) return 0;
        if (ia == null) return 1;
        if (ib == null) return -1;
        return ib.compareTo(ia);
    }

    private Instant toInstant(Object value) {
        if (value == null) return null;
        if (value instanceof LocalDateTime ldt) return ldt.atZone(ZoneId.systemDefault()).toInstant();
        if (value instanceof Date d) return d.toInstant();
        if (value instanceof LocalDate ld) return ld.atStartOfDay(ZoneId.systemDefault()).toInstant();
        return null;
    }

    private LocalDate toLocalDate(Object value) {
        if (value == null) return null;
        if (value instanceof LocalDate ld) return ld;
        if (value instanceof java.sql.Date sqlDate) return sqlDate.toLocalDate();
        if (value instanceof Date d) return d.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        try {
            return LocalDate.parse(value.toString().substring(0, 10));
        } catch (Exception e) {
            return null;
        }
    }

    private double toDouble(Object value) {
        if (value == null) return 0.0;
        if (value instanceof Number n) return n.doubleValue();
        try {
            return Double.parseDouble(value.toString());
        } catch (Exception e) {
            return 0.0;
        }
    }

    private long toLong(Object value) {
        if (value == null) return 0L;
        if (value instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(value.toString());
        } catch (Exception e) {
            return 0L;
        }
    }

    private double defaultDouble(Double value) {
        return value != null ? value : 0.0;
    }

    private long defaultLong(Long value) {
        return value != null ? value : 0L;
    }

    private String defaultString(String value, String fallback) {
        return (value != null && !value.trim().isEmpty()) ? value.trim() : fallback;
    }

    private String formatDays(double value) {
        if (Math.floor(value) == value) {
            return String.valueOf((long) value);
        }
        return String.valueOf(roundOneDecimal(value));
    }

    private double roundOneDecimal(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private double roundTwoDecimals(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private <T> List<T> safeList(List<T> list) {
        return list != null ? list : Collections.emptyList();
    }

    private long safeCount(java.util.function.LongSupplier supplier) {
        try {
            return supplier.getAsLong();
        } catch (Exception e) {
            logger.warn("统计计数失败: {}", e.getMessage());
            return 0L;
        }
    }
}

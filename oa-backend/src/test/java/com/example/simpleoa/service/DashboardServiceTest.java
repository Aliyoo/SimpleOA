package com.example.simpleoa.service;

import com.example.simpleoa.dto.ApprovalListItemDTO;
import com.example.simpleoa.model.*;
import com.example.simpleoa.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private ProjectRepository projectRepository;
    @Mock private WorkTimeRecordRepository workTimeRecordRepository;
    @Mock private BudgetRepository budgetRepository;
    @Mock private ReimbursementRequestRepository reimbursementRequestRepository;
    @Mock private LeaveRepository leaveRepository;
    @Mock private TaskRepository taskRepository;
    @Mock private ProjectService projectService;
    @Mock private BudgetService budgetService;
    @Mock private ApprovalFlowRepository approvalFlowRepository;
    @Mock private BusinessTripRequestRepository businessTripRequestRepository;
    @Mock private LeaveBalanceRepository leaveBalanceRepository;
    @Mock private WorkdayRepository workdayRepository;
    @Mock private BudgetAlertRepository budgetAlertRepository;

    private DashboardService dashboardService;

    @BeforeEach
    void setUp() {
        dashboardService = new DashboardService(
                userRepository,
                projectRepository,
                workTimeRecordRepository,
                budgetRepository,
                reimbursementRequestRepository,
                leaveRepository,
                taskRepository,
                projectService,
                budgetService,
                approvalFlowRepository,
                businessTripRequestRepository,
                leaveBalanceRepository,
                workdayRepository,
                budgetAlertRepository
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private User createUser(Long id, String username, String roleName) {
        Role role = new Role();
        role.setName(roleName);
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setRealName(username + "_real");
        user.setRoles(List.of(role));
        return user;
    }

    private void authenticate(User user, String... authorities) {
        List<SimpleGrantedAuthority> auths = Arrays.stream(authorities)
                .map(SimpleGrantedAuthority::new)
                .toList();
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, auths));
    }

    @Test
    void employeeStatsUsePersonalWorktimeApprovalsAndZeroBudget() {
        User emp = createUser(10L, "alice", "ROLE_USER");
        authenticate(emp);

        when(userRepository.count()).thenReturn(50L);
        when(userRepository.countByEnabled(1)).thenReturn(45L);
        when(projectRepository.count()).thenReturn(10L);
        when(projectRepository.countProjectsByStatus()).thenReturn(List.of(
                new Object[]{ProjectStatus.DEVELOPMENT, 4L},
                new Object[]{ProjectStatus.COMPLETED, 6L}
        ));
        Project p = new Project();
        p.setId(1L);
        p.setStatus(ProjectStatus.DEVELOPMENT);
        when(projectRepository.findByUserId(10L)).thenReturn(List.of(p));

        when(approvalFlowRepository.countByApproverIdAndStatus(10L, "PENDING")).thenReturn(2L);
        when(approvalFlowRepository.countByApproverIdAndStatusAndCreateTimeBetween(eq(10L), eq("PENDING"), any(), any()))
                .thenReturn(1L);
        when(leaveRepository.countByApplicantIdAndStatusIn(eq(10L), anyList())).thenReturn(1L);
        when(reimbursementRequestRepository.countByApplicantIdAndStatusIn(eq(10L), anyList())).thenReturn(2L);
        when(businessTripRequestRepository.countByApplicantIdAndStatus(10L, BusinessTripStatus.PENDING)).thenReturn(0L);

        when(workTimeRecordRepository.sumHoursByUserAndDateBetween(eq(emp), any(), any()))
                .thenReturn(6.5, 32.0, 120.5);
        when(workdayRepository.findByYearAndMonth(anyInt(), anyInt()))
                .thenReturn(Collections.nCopies(21, new Workday()));
        when(taskRepository.countByAssignee(emp)).thenReturn(8L);
        when(taskRepository.countPendingTasksByAssignee(emp)).thenReturn(3L);

        LeaveBalance lb = new LeaveBalance();
        lb.setLeaveType(LeaveType.ANNUAL_LEAVE);
        lb.setRemainingDays(7);
        lb.setUsedDays(3);
        when(leaveBalanceRepository.findByUserIdAndYearAndLeaveType(eq(10L), anyInt(), eq(LeaveType.ANNUAL_LEAVE)))
                .thenReturn(Optional.of(lb));

        Map<String, Object> stats = dashboardService.getDashboardStats();

        assertEquals("EMPLOYEE", stats.get("roleScope"));
        assertEquals(false, stats.get("canViewBudget"));
        assertEquals(0.0, stats.get("totalBudget"));
        assertEquals(2L, stats.get("pendingApprovalCount"));
        assertEquals(3L, stats.get("myPendingRequestCount"));
        assertEquals(1L, stats.get("myProjectCount"));
        assertEquals(1L, stats.get("myActiveProjectCount"));
        assertEquals(6.5, stats.get("todayWorkHours"));
        assertEquals(32.0, stats.get("weekWorkHours"));
        assertEquals(120.5, stats.get("monthWorkHours"));
        assertEquals(21, stats.get("monthWorkdayCount"));
        assertEquals(168.0, stats.get("monthTargetHours"));
        assertEquals(7, stats.get("annualLeaveRemaining"));
        assertEquals(3, stats.get("annualLeaveUsed"));
        verifyNoInteractions(budgetRepository);
    }

    @Test
    void employeeWithBudgetPermissionStillCannotAccessTeamView() {
        User emp = createUser(11L, "bob", "ROLE_USER");
        authenticate(emp, "budget:view:all");

        when(workdayRepository.findByYearAndMonth(anyInt(), anyInt())).thenReturn(Collections.emptyList());

        Map<String, Object> stats = dashboardService.getDashboardStats();
        assertEquals(false, stats.get("canViewTeamStats"));

        Map<String, Object> trends = dashboardService.getWorktimeTrends(7, "team");
        assertEquals("personal", trends.get("scope"));
        verify(workTimeRecordRepository, never()).sumDailyHoursByDateRange(any(), any());
    }

    @Test
    void employeeRequestingTeamTrendFallsBackToPersonalScope() {
        User emp = createUser(10L, "alice", "ROLE_USER");
        authenticate(emp);

        LocalDate today = LocalDate.now();
        List<Object[]> rows = Collections.singletonList(new Object[]{today, 7.5});
        when(workTimeRecordRepository.sumDailyHoursByUserAndDateRange(eq(10L), any(), any()))
                .thenReturn(rows);

        Map<String, Object> trends = dashboardService.getWorktimeTrends(7, "team");

        assertEquals("personal", trends.get("scope"));
        assertEquals(7.5, trends.get("totalHours"));
        List<?> daily = (List<?>) trends.get("dailyTrends");
        assertEquals(7, daily.size());
        verify(workTimeRecordRepository, never()).sumDailyHoursByDateRange(any(), any());
    }

    @Test
    void adminProjectStatsGroupOverflowIntoOtherProjects() {
        User admin = createUser(1L, "admin", "ROLE_ADMIN");
        authenticate(admin, "budget:view:all");

        List<Object[]> rows = List.of(
                new Object[]{"项目1", 100.0},
                new Object[]{"项目2", 90.0},
                new Object[]{"项目3", 80.0},
                new Object[]{"项目4", 70.0},
                new Object[]{"项目5", 60.0},
                new Object[]{"项目6", 50.0},
                new Object[]{"项目7", 40.0},
                new Object[]{"项目8", 10.0}
        );
        when(workTimeRecordRepository.sumProjectHoursByDateRange(any(), any())).thenReturn(rows);

        Map<String, Object> result = dashboardService.getProjectStats("team", 30);

        assertEquals("team", result.get("scope"));
        assertEquals(500.0, result.get("totalHours"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> slices = (List<Map<String, Object>>) result.get("projectWorkHours");
        assertEquals(7, slices.size());
        assertEquals("其他项目", slices.get(6).get("name"));
        assertEquals(50.0, slices.get(6).get("value"));
    }

    @Test
    void adminStatsIncludeRealMonthlyReimbursementAndBudgetAlerts() {
        User admin = createUser(1L, "admin", "ROLE_ADMIN");
        authenticate(admin, "budget:view:all");

        when(budgetRepository.sumTotalAmount()).thenReturn(100000.0);
        when(budgetRepository.sumUsedAmount()).thenReturn(45000.0);
        when(budgetAlertRepository.countByStatus("未解决")).thenReturn(3L);
        when(reimbursementRequestRepository.sumAndCountByCreateTimeBetweenExcludingStatuses(any(), any(), anyList()))
                .thenReturn(Collections.singletonList(new Object[]{5L, new BigDecimal("12345.67")}));
        when(workdayRepository.findByYearAndMonth(anyInt(), anyInt())).thenReturn(Collections.emptyList());

        Map<String, Object> stats = dashboardService.getDashboardStats();

        assertEquals("ADMIN", stats.get("roleScope"));
        assertEquals(true, stats.get("canViewBudget"));
        assertEquals(45.0, stats.get("budgetUtilization"));
        assertEquals(3L, stats.get("unresolvedBudgetAlertCount"));
        assertEquals(5L, stats.get("monthReimbursementCount"));
        assertEquals(12345.67, stats.get("monthReimbursementAmount"));
    }

    @Test
    void workbenchAggregatesApprovalsRecentRequestsBalancesAndTasks() {
        User user = createUser(10L, "alice", "ROLE_USER");
        authenticate(user);

        ApprovalListItemDTO approval = new ApprovalListItemDTO(
                101L,
                "LEAVE",
                "PENDING",
                null,
                new Date(),
                new Date(),
                null,
                null,
                new ApprovalListItemDTO.LeaveRequestItem(
                        55L, LeaveStatus.PENDING_MANAGER_APPROVAL, LeaveType.ANNUAL_LEAVE,
                        LocalDateTime.now(), LocalDateTime.now().plusDays(1),
                        "休假", 1.0, null, null, null,
                        new ApprovalListItemDTO.UserItem(20L, "张三", "zhangsan")
                ),
                null,
                null,
                null
        );
        when(approvalFlowRepository.findApprovalListItemsPaged(
                eq(10L), isNull(), isNull(), isNull(), eq("PENDING"), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(approval)));

        LeaveRequest lr = new LeaveRequest();
        lr.setId(1L);
        lr.setLeaveType(LeaveType.ANNUAL_LEAVE);
        lr.setLeaveDays(2.0);
        lr.setStatus(LeaveStatus.APPROVED);
        lr.setCreateTime(LocalDateTime.now().minusHours(2));
        when(leaveRepository.findTop5ByApplicantIdOrderByCreateTimeDesc(10L)).thenReturn(List.of(lr));

        ReimbursementRequest rr = new ReimbursementRequest();
        rr.setId(2L);
        rr.setTitle("差旅报销");
        rr.setTotalAmount(new BigDecimal("880.50"));
        rr.setStatus(ReimbursementStatus.PENDING_FINANCE_REVIEW);
        rr.setCreateTime(LocalDateTime.now().minusMinutes(30));
        when(reimbursementRequestRepository.findTop5ByApplicantIdOrderByCreateTimeDesc(10L)).thenReturn(List.of(rr));

        when(businessTripRequestRepository.findTop5ByApplicantIdOrderByCreateTimeDesc(10L))
                .thenReturn(Collections.emptyList());

        LeaveBalance lb = new LeaveBalance();
        lb.setLeaveType(LeaveType.ANNUAL_LEAVE);
        lb.setTotalDays(10);
        lb.setUsedDays(2);
        lb.setRemainingDays(8);
        when(leaveBalanceRepository.findByUserIdAndYear(eq(10L), anyInt())).thenReturn(List.of(lb));

        Task task = new Task();
        task.setId(9L);
        task.setName("完善接口文档");
        task.setPriority("HIGH");
        task.setStatus("TODO");
        when(taskRepository.findPendingTasksByAssignee(eq(user), any(Pageable.class))).thenReturn(List.of(task));

        Map<String, Object> workbench = dashboardService.getWorkbenchData();

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> pendingApprovals = (List<Map<String, Object>>) workbench.get("pendingApprovals");
        assertEquals(1, pendingApprovals.size());
        assertEquals("请假申请", pendingApprovals.get(0).get("typeLabel"));
        assertEquals("张三", pendingApprovals.get(0).get("applicantName"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> recent = (List<Map<String, Object>>) workbench.get("myRecentRequests");
        assertEquals(2, recent.size());
        assertEquals("REIMBURSEMENT", recent.get(0).get("category"));
        assertEquals("LEAVE", recent.get(1).get("category"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> balances = (List<Map<String, Object>>) workbench.get("leaveBalances");
        assertEquals(1, balances.size());
        assertEquals(8, balances.get(0).get("remainingDays"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> tasks = (List<Map<String, Object>>) workbench.get("myPendingTasks");
        assertEquals(1, tasks.size());
        assertEquals("完善接口文档", tasks.get(0).get("name"));
    }
}

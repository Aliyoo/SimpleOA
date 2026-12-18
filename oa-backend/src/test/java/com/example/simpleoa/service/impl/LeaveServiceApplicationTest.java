package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.ApprovalFlow;
import com.example.simpleoa.model.LeaveBalance;
import com.example.simpleoa.model.LeaveRequest;
import com.example.simpleoa.model.LeaveStatus;
import com.example.simpleoa.model.LeaveType;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.ApprovalFlowRepository;
import com.example.simpleoa.repository.HolidayRepository;
import com.example.simpleoa.repository.LeaveBalanceRepository;
import com.example.simpleoa.repository.LeaveRepository;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.repository.UserRepository;
import com.example.simpleoa.service.AnnualLeaveRuleService;
import com.example.simpleoa.service.ApprovalFlowService;
import com.example.simpleoa.service.NotificationService;
import com.example.simpleoa.service.WorkdayService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LeaveServiceApplicationTest {
    @Mock private LeaveRepository leaveRepository;
    @Mock private LeaveBalanceRepository leaveBalanceRepository;
    @Mock private UserRepository userRepository;
    @Mock private ProjectRepository projectRepository;
    @Mock private ApprovalFlowRepository approvalFlowRepository;
    @Mock private HolidayRepository holidayRepository;
    @Mock private NotificationService notificationService;
    @Mock private ApprovalFlowService approvalFlowService;
    @Mock private AnnualLeaveRuleService annualLeaveRuleService;
    @Mock private WorkdayService workdayService;

    @InjectMocks private LeaveServiceCompleteImpl service;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void applicationUsesAuthenticatedApplicantWorkdaysAndDepartmentManager() {
        User applicant = user(1L, "staff", "R&D");
        User manager = user(2L, "manager", "R&D");
        authenticate(applicant);
        stubQuotaBalances(1L, 2026);
        when(workdayService.isWorkday(any(LocalDate.class))).thenAnswer(call -> {
            LocalDate date = call.getArgument(0);
            return date.getDayOfWeek() != DayOfWeek.SATURDAY &&
                    date.getDayOfWeek() != DayOfWeek.SUNDAY && !date.equals(LocalDate.of(2026, 6, 8));
        });
        when(leaveRepository.findOverlappingLeaves(any(), any(), eq(LeaveStatus.APPROVED))).thenReturn(List.of());
        when(userRepository.findByDepartmentAndRoles_Name("R&D", "ROLE_MANAGER")).thenReturn(List.of(manager));
        when(leaveRepository.save(any(LeaveRequest.class))).thenAnswer(call -> call.getArgument(0));
        when(approvalFlowRepository.save(any(ApprovalFlow.class))).thenAnswer(call -> call.getArgument(0));

        LeaveRequest request = new LeaveRequest();
        request.setLeaveType(LeaveType.ANNUAL_LEAVE);
        request.setStartDate(LocalDateTime.of(2026, 6, 5, 9, 0)); // Friday
        request.setEndDate(LocalDateTime.of(2026, 6, 8, 18, 0)); // Monday holiday in this test
        request.setReason("个人事务");

        LeaveRequest created = service.applyLeave(request);

        assertSame(applicant, created.getApplicant());
        assertEquals(LeaveStatus.PENDING_MANAGER_APPROVAL, created.getStatus());
        assertEquals(1.0, created.getLeaveDays());
        verify(approvalFlowRepository).save(argThat(flow -> "LEAVE".equals(flow.getRequestType()) &&
                "PENDING".equals(flow.getStatus()) && flow.getApprover().getId().equals(2L)));
    }

    @Test
    void applicationRejectsEndBeforeStart() {
        User applicant = user(1L, "staff", "R&D");
        authenticate(applicant);
        LeaveRequest request = new LeaveRequest();
        request.setLeaveType(LeaveType.ANNUAL_LEAVE);
        request.setStartDate(LocalDateTime.of(2026, 6, 2, 9, 0));
        request.setEndDate(LocalDateTime.of(2026, 6, 1, 18, 0));
        request.setReason("个人事务");

        assertThrows(IllegalArgumentException.class, () -> service.applyLeave(request));
        verifyNoInteractions(leaveRepository, approvalFlowRepository);
    }

    @Test
    void quotaLimitedCrossYearApplicationIsRejectedBeforeCreatingPendingApproval() {
        User applicant = user(1L, "staff", "R&D");
        authenticate(applicant);
        LeaveRequest request = new LeaveRequest();
        request.setLeaveType(LeaveType.ANNUAL_LEAVE);
        request.setStartDate(LocalDateTime.of(2026, 12, 31, 9, 0));
        request.setEndDate(LocalDateTime.of(2027, 1, 1, 18, 0));
        request.setReason("跨年请假");

        assertThrows(IllegalArgumentException.class, () -> service.applyLeave(request));
        verifyNoInteractions(leaveRepository, approvalFlowRepository, leaveBalanceRepository);
    }

    @Test
    void applicationDoesNotSaveWhenDepartmentManagerIsMissing() {
        User applicant = user(1L, "staff", "R&D");
        authenticate(applicant);
        stubQuotaBalances(1L, 2026);
        when(workdayService.isWorkday(any(LocalDate.class))).thenReturn(true);
        when(leaveRepository.findOverlappingLeaves(any(), any(), eq(LeaveStatus.APPROVED))).thenReturn(List.of());
        when(userRepository.findByDepartmentAndRoles_Name("R&D", "ROLE_MANAGER")).thenReturn(List.of());
        when(userRepository.findByDepartmentAndRoles_Name("R&D", "MANAGER")).thenReturn(List.of());

        LeaveRequest request = new LeaveRequest();
        request.setLeaveType(LeaveType.ANNUAL_LEAVE);
        request.setStartDate(LocalDateTime.of(2026, 6, 1, 9, 0));
        request.setEndDate(LocalDateTime.of(2026, 6, 1, 18, 0));
        request.setReason("个人事务");

        assertThrows(IllegalStateException.class, () -> service.applyLeave(request));
        verify(leaveRepository, never()).save(any(LeaveRequest.class));
        verify(approvalFlowRepository, never()).save(any(ApprovalFlow.class));
    }

    @Test
    void draftCanBeSavedWithoutCreatingApprovalOrReservingBalance() {
        User applicant = user(1L, "staff", "R&D");
        authenticate(applicant);
        when(workdayService.isWorkday(any(LocalDate.class))).thenReturn(true);
        when(leaveRepository.findOverlappingLeaves(any(), any(), eq(LeaveStatus.APPROVED))).thenReturn(List.of());
        when(leaveRepository.save(any(LeaveRequest.class))).thenAnswer(call -> call.getArgument(0));

        LeaveRequest draft = new LeaveRequest();
        draft.setLeaveType(LeaveType.ANNUAL_LEAVE);
        draft.setStartDate(LocalDateTime.of(2026, 6, 1, 9, 0));
        draft.setEndDate(LocalDateTime.of(2026, 6, 1, 18, 0));
        draft.setReason("先保存后确认");

        LeaveRequest created = service.createLeaveDraft(draft);

        assertSame(applicant, created.getApplicant());
        assertEquals(LeaveStatus.DRAFT, created.getStatus());
        assertEquals(1.0, created.getLeaveDays());
        verifyNoInteractions(approvalFlowRepository, leaveBalanceRepository);
    }

    @Test
    void submittingDraftRunsNormalQuotaAndManagerApprovalChecks() {
        User applicant = user(1L, "staff", "R&D");
        User manager = user(2L, "manager", "R&D");
        authenticate(applicant);
        stubQuotaBalances(1L, 2026);
        LeaveRequest draft = new LeaveRequest();
        draft.setId(30L);
        draft.setApplicant(applicant);
        draft.setStatus(LeaveStatus.DRAFT);
        draft.setLeaveType(LeaveType.ANNUAL_LEAVE);
        draft.setStartDate(LocalDateTime.of(2026, 6, 1, 9, 0));
        draft.setEndDate(LocalDateTime.of(2026, 6, 1, 18, 0));
        draft.setReason("提交草稿");

        when(leaveRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(draft));
        when(workdayService.isWorkday(any(LocalDate.class))).thenReturn(true);
        when(leaveRepository.findOverlappingLeaves(any(), any(), eq(LeaveStatus.APPROVED))).thenReturn(List.of());
        when(userRepository.findByDepartmentAndRoles_Name("R&D", "ROLE_MANAGER")).thenReturn(List.of(manager));
        when(leaveRepository.save(any(LeaveRequest.class))).thenAnswer(call -> call.getArgument(0));
        when(approvalFlowRepository.save(any(ApprovalFlow.class))).thenAnswer(call -> call.getArgument(0));

        LeaveRequest submitted = service.submitLeaveDraft(30L);

        assertSame(draft, submitted);
        assertEquals(LeaveStatus.PENDING_MANAGER_APPROVAL, submitted.getStatus());
        verify(approvalFlowRepository).save(argThat(flow -> flow.getLeaveRequest() == draft &&
                flow.getApprover().getId().equals(2L) && "PENDING".equals(flow.getStatus())));
    }

    @Test
    void applicationRejectsInsufficientBalanceWithoutSaving() {
        User applicant = user(1L, "staff", "R&D");
        authenticate(applicant);
        when(workdayService.isWorkday(any(LocalDate.class))).thenReturn(true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(applicant));
        when(leaveBalanceRepository.findByUserIdAndYearAndLeaveType(eq(1L), eq(2026), any()))
                .thenAnswer(call -> {
                    LeaveBalance low = balance(1L, 2026, call.getArgument(2));
                    low.setTotalDays(1);
                    low.setRemainingDays(1);
                    return Optional.of(low);
                });
        when(leaveBalanceRepository.getRemainingDays(1L, 2026, LeaveType.ANNUAL_LEAVE)).thenReturn(1);

        LeaveRequest request = new LeaveRequest();
        request.setLeaveType(LeaveType.ANNUAL_LEAVE);
        request.setStartDate(LocalDateTime.of(2026, 6, 1, 9, 0));
        request.setEndDate(LocalDateTime.of(2026, 6, 2, 18, 0));
        request.setReason("年假出游");

        assertThrows(IllegalArgumentException.class, () -> service.applyLeave(request));
        verify(leaveRepository, never()).save(any());
        verify(approvalFlowRepository, never()).save(any());
    }

    @Test
    void applicationRejectsOverlappingApprovedLeaveWithoutSaving() {
        User applicant = user(1L, "staff", "R&D");
        authenticate(applicant);
        stubQuotaBalances(1L, 2026);
        when(workdayService.isWorkday(any(LocalDate.class))).thenReturn(true);

        LeaveRequest existing = new LeaveRequest();
        existing.setId(99L);
        existing.setApplicant(applicant);
        existing.setStatus(LeaveStatus.APPROVED);
        when(leaveRepository.findOverlappingLeaves(any(), any(), eq(LeaveStatus.APPROVED)))
                .thenReturn(List.of(existing));

        LeaveRequest request = new LeaveRequest();
        request.setLeaveType(LeaveType.ANNUAL_LEAVE);
        request.setStartDate(LocalDateTime.of(2026, 6, 1, 9, 0));
        request.setEndDate(LocalDateTime.of(2026, 6, 1, 18, 0));
        request.setReason("重复请假");

        assertThrows(IllegalArgumentException.class, () -> service.applyLeave(request));
        verify(leaveRepository, never()).save(any());
        verify(approvalFlowRepository, never()).save(any());
    }

    @Test
    void nonQuotaMarriageLeaveAllowsCrossYearApplication() {
        User applicant = user(1L, "staff", "R&D");
        User manager = user(2L, "manager", "R&D");
        authenticate(applicant);
        when(workdayService.isWorkday(any(LocalDate.class))).thenReturn(true);
        when(userRepository.findById(1L)).thenReturn(Optional.of(applicant));
        when(leaveBalanceRepository.findByUserIdAndYearAndLeaveType(eq(1L), eq(2026), any()))
                .thenAnswer(call -> Optional.of(balance(1L, 2026, call.getArgument(2))));
        when(leaveRepository.findOverlappingLeaves(any(), any(), eq(LeaveStatus.APPROVED))).thenReturn(List.of());
        when(userRepository.findByDepartmentAndRoles_Name("R&D", "ROLE_MANAGER")).thenReturn(List.of(manager));
        when(leaveRepository.save(any(LeaveRequest.class))).thenAnswer(call -> call.getArgument(0));
        when(approvalFlowRepository.save(any(ApprovalFlow.class))).thenAnswer(call -> call.getArgument(0));

        LeaveRequest request = new LeaveRequest();
        request.setLeaveType(LeaveType.MARRIAGE_LEAVE);
        request.setStartDate(LocalDateTime.of(2026, 12, 31, 9, 0));
        request.setEndDate(LocalDateTime.of(2027, 1, 1, 18, 0));
        request.setReason("跨年婚假");

        LeaveRequest created = service.applyLeave(request);

        assertEquals(LeaveStatus.PENDING_MANAGER_APPROVAL, created.getStatus());
        assertEquals(2.0, created.getLeaveDays());
    }

    @Test
    void updateLeaveAllowsOwnerDraftAndRejectsNonOwnerOrNonDraft() {
        User owner = user(1L, "staff", "R&D");
        User other = user(2L, "other", "R&D");

        LeaveRequest draft = new LeaveRequest();
        draft.setId(50L);
        draft.setApplicant(owner);
        draft.setStatus(LeaveStatus.DRAFT);

        LeaveRequest updatePayload = new LeaveRequest();
        updatePayload.setId(50L);
        updatePayload.setLeaveType(LeaveType.SICK_LEAVE);
        updatePayload.setStartDate(LocalDateTime.of(2026, 7, 1, 9, 0));
        updatePayload.setEndDate(LocalDateTime.of(2026, 7, 2, 18, 0));
        updatePayload.setReason("调整请假日期");

        authenticate(owner);
        when(leaveRepository.findByIdForUpdate(50L)).thenReturn(Optional.of(draft));
        when(workdayService.isWorkday(any(LocalDate.class))).thenReturn(true);
        when(leaveRepository.findOverlappingLeaves(any(), any(), eq(LeaveStatus.APPROVED))).thenReturn(List.of());
        when(leaveRepository.save(any(LeaveRequest.class))).thenAnswer(call -> call.getArgument(0));

        LeaveRequest updated = service.updateLeave(updatePayload);
        assertEquals(LeaveType.SICK_LEAVE, updated.getLeaveType());
        assertEquals(2.0, updated.getLeaveDays());

        authenticate(other);
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> service.updateLeave(updatePayload));

        authenticate(owner);
        draft.setStatus(LeaveStatus.PENDING_MANAGER_APPROVAL);
        assertThrows(IllegalStateException.class, () -> service.updateLeave(updatePayload));
    }

    @Test
    void cancelLeaveUpdatesFlowAndLeaveStatusAndEnforcesOwnerAndPendingState() {
        User owner = user(1L, "staff", "R&D");
        User other = user(2L, "other", "R&D");

        LeaveRequest pendingLeave = new LeaveRequest();
        pendingLeave.setId(60L);
        pendingLeave.setApplicant(owner);
        pendingLeave.setStatus(LeaveStatus.PENDING_MANAGER_APPROVAL);

        ApprovalFlow pendingFlow = new ApprovalFlow();
        pendingFlow.setId(600L);
        pendingFlow.setLeaveRequest(pendingLeave);
        pendingFlow.setStatus("PENDING");

        when(approvalFlowRepository.findPendingByLeaveRequestIdForUpdate(60L)).thenReturn(List.of(pendingFlow));
        when(leaveRepository.findByIdForUpdate(60L)).thenReturn(Optional.of(pendingLeave));
        when(approvalFlowRepository.save(any(ApprovalFlow.class))).thenAnswer(call -> call.getArgument(0));
        when(leaveRepository.save(any(LeaveRequest.class))).thenAnswer(call -> call.getArgument(0));

        authenticate(other);
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> service.cancelLeave(60L));

        authenticate(owner);
        LeaveRequest cancelled = service.cancelLeave(60L);
        assertEquals(LeaveStatus.CANCELLED, cancelled.getStatus());
        assertEquals("CANCELLED", pendingFlow.getStatus());

        pendingLeave.setStatus(LeaveStatus.APPROVED);
        assertThrows(IllegalStateException.class, () -> service.cancelLeave(60L));
    }

    @Test
    void balancePersonalStatsAndExportEnforceAccessControlAndReturnData() {
        User staff = user(1L, "staff", "R&D");
        User hr = user(3L, "hr", "HR");
        com.example.simpleoa.model.Role hrRole = new com.example.simpleoa.model.Role();
        hrRole.setName("ROLE_HR");
        hr.setRoles(List.of(hrRole));

        authenticate(staff);
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> service.getUserLeaveBalance(2L, 2026));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> service.getPersonalStatistics(2L, 2026));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> service.exportLeaveRecords(2L, "2026-06-01", "2026-06-30"));

        authenticate(hr);
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2L, "dev", "R&D")));
        when(leaveBalanceRepository.findByUserIdAndYearAndLeaveType(eq(2L), eq(2026), any()))
                .thenAnswer(call -> Optional.of(balance(2L, 2026, call.getArgument(2))));
        when(leaveBalanceRepository.findByUserIdAndYear(2L, 2026))
                .thenReturn(List.of(balance(2L, 2026, LeaveType.ANNUAL_LEAVE)));

        assertEquals(1, service.getUserLeaveBalance(2L, 2026).size());
        assertEquals(2026, service.getPersonalStatistics(2L, 2026).get("year"));

        LeaveRequest record = new LeaveRequest();
        record.setLeaveType(LeaveType.ANNUAL_LEAVE);
        record.setCreateTime(LocalDateTime.of(2026, 6, 1, 8, 30));
        record.setStartDate(LocalDateTime.of(2026, 6, 2, 9, 0));
        record.setEndDate(LocalDateTime.of(2026, 6, 2, 18, 0));
        record.setLeaveDays(1.0);
        record.setReason("测试导出");
        record.setStatus(LeaveStatus.APPROVED);
        when(leaveRepository.findByApplicantIdAndDateRange(eq(2L), any(), any())).thenReturn(List.of(record));

        byte[] xlsx = service.exportLeaveRecords(2L, "2026-06-01", "2026-06-30");
        assertTrue(xlsx.length > 0);
    }

    @Test
    void getLeaveStatisticsParsesSupportedDateFormatsAndAggregatesSummary() {
        User staff = user(1L, "staff", "R&D");
        authenticate(staff);

        LeaveRequest r1 = new LeaveRequest();
        r1.setLeaveType(LeaveType.ANNUAL_LEAVE);
        r1.setLeaveDays(2.0);
        r1.setStatus(LeaveStatus.APPROVED);

        LeaveRequest r2 = new LeaveRequest();
        r2.setLeaveType(LeaveType.SICK_LEAVE);
        r2.setLeaveDays(1.0);
        r2.setStatus(LeaveStatus.PENDING_HR_APPROVAL);

        when(leaveRepository.findByApplicantIdAndDateRange(eq(1L), any(), any())).thenReturn(List.of(r1, r2));

        java.util.Map<String, Object> monthStats = service.getLeaveStatistics("2026-06", "2026-07");
        @SuppressWarnings("unchecked")
        java.util.Map<String, Object> summary = (java.util.Map<String, Object>) monthStats.get("summary");
        assertEquals(2, summary.get("totalCount"));
        assertEquals(3.0, summary.get("totalDays"));
        assertEquals(1L, summary.get("approvedCount"));
        assertEquals(1L, summary.get("pendingCount"));

        service.getLeaveStatistics("2026-06-01", "2026-06-30");
        service.getLeaveStatistics("2026-06-01 09:00", "2026-06-30 18:00");
        verify(leaveRepository, times(3)).findByApplicantIdAndDateRange(eq(1L), any(), any());
    }

    @Test
    void applicationRoutesToProjectManagerAndSupportsPmSelfLeaveFallback() {
        User applicant = user(1L, "staff", "R&D");
        User projectManager = user(10L, "pm", "PMO");
        User softwareLeader = user(11L, "sw-leader", "Tech");
        Role pmRole = new Role();
        pmRole.setName("ROLE_PROJECT_MANAGER");
        projectManager.setRoles(List.of(pmRole));

        Project project = new Project();
        project.setId(50L);
        project.setName("核心研发项目");
        project.setManager(projectManager);

        authenticate(applicant);
        stubQuotaBalances(1L, 2026);
        when(workdayService.isWorkday(any(LocalDate.class))).thenReturn(true);
        when(leaveRepository.findOverlappingLeaves(any(), any(), eq(LeaveStatus.APPROVED))).thenReturn(List.of());
        when(projectRepository.findById(50L)).thenReturn(Optional.of(project));
        when(leaveRepository.save(any(LeaveRequest.class))).thenAnswer(call -> call.getArgument(0));
        when(approvalFlowRepository.save(any(ApprovalFlow.class))).thenAnswer(call -> call.getArgument(0));

        LeaveRequest request = new LeaveRequest();
        Project projectRef = new Project();
        projectRef.setId(50L);
        request.setProject(projectRef);
        request.setLeaveType(LeaveType.ANNUAL_LEAVE);
        request.setStartDate(LocalDateTime.of(2026, 6, 1, 9, 0));
        request.setEndDate(LocalDateTime.of(2026, 6, 1, 18, 0));
        request.setReason("项目制请假");

        LeaveRequest created = service.applyLeave(request);
        assertSame(project, created.getProject());
        verify(approvalFlowRepository).save(argThat(flow -> flow.getApprover().getId().equals(10L)));

        // PM submits leave on own project -> falls back to software leader
        authenticate(projectManager);
        stubQuotaBalances(10L, 2026);
        when(userRepository.findByRoles_Name("ROLE_SOFTWARE_LEADER")).thenReturn(List.of(softwareLeader));

        LeaveRequest pmRequest = new LeaveRequest();
        Project pmProjectRef = new Project();
        pmProjectRef.setId(50L);
        pmRequest.setProject(pmProjectRef);
        pmRequest.setLeaveType(LeaveType.ANNUAL_LEAVE);
        pmRequest.setStartDate(LocalDateTime.of(2026, 6, 2, 9, 0));
        pmRequest.setEndDate(LocalDateTime.of(2026, 6, 2, 18, 0));
        pmRequest.setReason("项目经理本人请假");

        service.applyLeave(pmRequest);
        verify(approvalFlowRepository).save(argThat(flow -> flow.getApprover().getId().equals(11L)));
    }

    @Test
    void applicationRejectsUnknownProjectIdAndDraftPreservesProject() {
        User applicant = user(1L, "staff", "R&D");
        authenticate(applicant);
        when(workdayService.isWorkday(any(LocalDate.class))).thenReturn(true);
        when(projectRepository.findById(999L)).thenReturn(Optional.empty());

        LeaveRequest invalidProjectReq = new LeaveRequest();
        Project badRef = new Project();
        badRef.setId(999L);
        invalidProjectReq.setProject(badRef);
        invalidProjectReq.setLeaveType(LeaveType.ANNUAL_LEAVE);
        invalidProjectReq.setStartDate(LocalDateTime.of(2026, 6, 1, 9, 0));
        invalidProjectReq.setEndDate(LocalDateTime.of(2026, 6, 1, 18, 0));
        invalidProjectReq.setReason("无效项目");

        assertThrows(IllegalArgumentException.class, () -> service.applyLeave(invalidProjectReq));

        Project validProject = new Project();
        validProject.setId(60L);
        validProject.setName("门户重构");
        when(projectRepository.findById(60L)).thenReturn(Optional.of(validProject));
        when(leaveRepository.findOverlappingLeaves(any(), any(), eq(LeaveStatus.APPROVED))).thenReturn(List.of());
        when(leaveRepository.save(any(LeaveRequest.class))).thenAnswer(call -> call.getArgument(0));

        LeaveRequest draftReq = new LeaveRequest();
        Project validRef = new Project();
        validRef.setId(60L);
        draftReq.setProject(validRef);
        draftReq.setLeaveType(LeaveType.ANNUAL_LEAVE);
        draftReq.setStartDate(LocalDateTime.of(2026, 6, 1, 9, 0));
        draftReq.setEndDate(LocalDateTime.of(2026, 6, 1, 18, 0));
        draftReq.setReason("草稿关联项目");

        LeaveRequest savedDraft = service.createLeaveDraft(draftReq);
        assertSame(validProject, savedDraft.getProject());
    }

    private void stubQuotaBalances(Long userId, int year) {
        when(userRepository.findById(userId)).thenReturn(Optional.of(user(userId, "staff", "R&D")));
        when(leaveBalanceRepository.findByUserIdAndYearAndLeaveType(eq(userId), eq(year), any()))
                .thenAnswer(call -> Optional.of(balance(userId, year, call.getArgument(2))));
        when(leaveBalanceRepository.getRemainingDays(userId, year, LeaveType.ANNUAL_LEAVE)).thenReturn(10);
    }

    private static LeaveBalance balance(Long userId, int year, LeaveType type) {
        User user = user(userId, "staff", "R&D");
        LeaveBalance balance = new LeaveBalance();
        balance.setUser(user);
        balance.setYear(year);
        balance.setLeaveType(type);
        balance.setTotalDays(10);
        balance.setUsedDays(0);
        balance.setRemainingDays(10);
        return balance;
    }

    private static User user(Long id, String username, String department) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setDepartment(department);
        user.setEnabled(1);
        return user;
    }

    private static void authenticate(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, "test", user.getAuthorities()));
    }
}

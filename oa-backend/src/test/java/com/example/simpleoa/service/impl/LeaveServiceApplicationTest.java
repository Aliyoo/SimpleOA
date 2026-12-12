package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.ApprovalFlow;
import com.example.simpleoa.model.LeaveBalance;
import com.example.simpleoa.model.LeaveRequest;
import com.example.simpleoa.model.LeaveStatus;
import com.example.simpleoa.model.LeaveType;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.ApprovalFlowRepository;
import com.example.simpleoa.repository.HolidayRepository;
import com.example.simpleoa.repository.LeaveBalanceRepository;
import com.example.simpleoa.repository.LeaveRepository;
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

package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.ApprovalFlow;
import com.example.simpleoa.model.LeaveBalance;
import com.example.simpleoa.model.LeaveRequest;
import com.example.simpleoa.model.LeaveStatus;
import com.example.simpleoa.model.LeaveType;
import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.User;
import com.example.simpleoa.model.WorkTimeRecord;
import com.example.simpleoa.repository.ApprovalFlowRepository;
import com.example.simpleoa.repository.LeaveBalanceRepository;
import com.example.simpleoa.repository.LeaveRepository;
import com.example.simpleoa.repository.ReimbursementRequestRepository;
import com.example.simpleoa.repository.UserRepository;
import com.example.simpleoa.service.WorkTimeService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ApprovalFlowLeaveWorkflowTest {
    @Mock private ApprovalFlowRepository approvalFlowRepository;
    @Mock private ReimbursementRequestRepository reimbursementRequestRepository;
    @Mock private UserRepository userRepository;
    @Mock private LeaveRepository leaveRepository;
    @Mock private LeaveBalanceRepository leaveBalanceRepository;
    @Mock private WorkTimeService workTimeService;

    @InjectMocks private ApprovalFlowServiceImpl service;

    @org.junit.jupiter.api.BeforeEach
    void injectLeaveRepositories() {
        ReflectionTestUtils.setField(service, "leaveRepository", leaveRepository);
        ReflectionTestUtils.setField(service, "leaveBalanceRepository", leaveBalanceRepository);
        ReflectionTestUtils.setField(service, "workTimeService", workTimeService);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void managerApprovalMovesLeaveToHrAndCreatesNextPendingFlow() {
        User applicant = user(1L);
        User manager = user(2L);
        User hr = user(3L);
        authenticate(manager);

        LeaveRequest leave = leave(applicant, LeaveStatus.PENDING_MANAGER_APPROVAL);
        ApprovalFlow flow = flow(10L, leave, manager);
        when(approvalFlowRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(flow));
        when(approvalFlowRepository.findPendingByLeaveRequestIdForUpdate(20L)).thenReturn(List.of(flow));
        when(leaveRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(leave));
        when(userRepository.findByRoles_Name("ROLE_HR_MANAGER")).thenReturn(List.of(hr));
        when(approvalFlowRepository.save(any(ApprovalFlow.class))).thenAnswer(call -> call.getArgument(0));

        assertEquals(1, service.batchUpdateApprovalStatus(List.of(10L), "APPROVED", "经理同意"));

        assertEquals(LeaveStatus.PENDING_HR_APPROVAL, leave.getStatus());
        assertEquals("APPROVED", flow.getStatus());
        verify(approvalFlowRepository, times(2)).save(any(ApprovalFlow.class));
        verify(approvalFlowRepository).save(argThat(next -> next != flow && next.getApprover().getId().equals(3L)
                && "PENDING".equals(next.getStatus()) && "LEAVE".equals(next.getRequestType())));
        verify(leaveBalanceRepository, never()).save(any());
    }

    @Test
    void onlyAssignedApproverCanProcessLeaveFlow() {
        User applicant = user(1L);
        User assignedManager = user(2L);
        User otherManager = user(4L);
        authenticate(otherManager);
        LeaveRequest leave = leave(applicant, LeaveStatus.PENDING_MANAGER_APPROVAL);
        ApprovalFlow flow = flow(10L, leave, assignedManager);
        when(approvalFlowRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(flow));

        assertThrows(AccessDeniedException.class,
                () -> service.batchUpdateApprovalStatus(List.of(10L), "APPROVED", null));
        assertEquals("PENDING", flow.getStatus());
        verifyNoInteractions(leaveRepository);
    }

    @Test
    void rejectsStaleFlowWhenItIsNotTheUniquePendingNodeForLeave() {
        User applicant = user(1L);
        User manager = user(2L);
        authenticate(manager);
        LeaveRequest leave = leave(applicant, LeaveStatus.PENDING_MANAGER_APPROVAL);
        ApprovalFlow flow = flow(10L, leave, manager);
        ApprovalFlow otherPendingFlow = flow(11L, leave, manager);
        when(approvalFlowRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(flow));
        when(approvalFlowRepository.findPendingByLeaveRequestIdForUpdate(20L))
                .thenReturn(List.of(flow, otherPendingFlow));

        assertThrows(IllegalStateException.class,
                () -> service.batchUpdateApprovalStatus(List.of(10L), "APPROVED", null));
        assertEquals("PENDING", flow.getStatus());
        verifyNoInteractions(leaveRepository);
    }

    @Test
    void batchApprovalRunsWorkTimeApprovalSideEffect() {
        WorkTimeRecord record = new WorkTimeRecord();
        record.setId(30L);
        ApprovalFlow flow = workTimeFlow(12L, record);
        when(approvalFlowRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(flow));
        when(approvalFlowRepository.save(any(ApprovalFlow.class))).thenAnswer(call -> call.getArgument(0));

        assertEquals(1, service.batchUpdateApprovalStatus(List.of(12L), "APPROVED", "工时确认"));

        verify(workTimeService).approveWorkTime(30L);
        assertTrue(record.isApproved());
    }

    @Test
    void batchRejectionRunsWorkTimeRejectionSideEffect() {
        WorkTimeRecord record = new WorkTimeRecord();
        record.setId(31L);
        ApprovalFlow flow = workTimeFlow(13L, record);
        when(approvalFlowRepository.findByIdForUpdate(13L)).thenReturn(Optional.of(flow));
        when(approvalFlowRepository.save(any(ApprovalFlow.class))).thenAnswer(call -> call.getArgument(0));

        assertEquals(1, service.batchUpdateApprovalStatus(List.of(13L), "REJECTED", null));

        verify(workTimeService).rejectWorkTime(31L, "批量拒绝");
        assertFalse(record.isApproved());
    }

    @Test
    void hrApprovalDebitsLockedBalanceAndApprovesLeave() {
        User applicant = user(1L);
        User hr = user(3L);
        authenticate(hr);
        LeaveRequest leave = leave(applicant, LeaveStatus.PENDING_HR_APPROVAL);
        leave.setLeaveType(LeaveType.ANNUAL_LEAVE);
        leave.setLeaveDays(2.0);
        ApprovalFlow flow = flow(11L, leave, hr);
        LeaveBalance balance = new LeaveBalance();
        balance.setUser(applicant);
        balance.setYear(2026);
        balance.setLeaveType(LeaveType.ANNUAL_LEAVE);
        balance.setTotalDays(10);
        balance.setUsedDays(1);
        balance.setRemainingDays(9);

        when(approvalFlowRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(flow));
        when(approvalFlowRepository.findPendingByLeaveRequestIdForUpdate(20L)).thenReturn(List.of(flow));
        when(leaveRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(leave));
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(applicant));
        when(leaveRepository.findOverlappingLeaves(any(), any(), eq(LeaveStatus.APPROVED))).thenReturn(List.of());
        when(leaveBalanceRepository.findByUserIdAndYearAndLeaveTypeForUpdate(1L, 2026, LeaveType.ANNUAL_LEAVE))
                .thenReturn(Optional.of(balance));
        when(approvalFlowRepository.save(any(ApprovalFlow.class))).thenAnswer(call -> call.getArgument(0));
        when(leaveRepository.save(any(LeaveRequest.class))).thenAnswer(call -> call.getArgument(0));
        when(leaveBalanceRepository.save(any(LeaveBalance.class))).thenAnswer(call -> call.getArgument(0));

        assertEquals(1, service.batchUpdateApprovalStatus(List.of(11L), "APPROVED", "人事同意"));

        assertEquals(LeaveStatus.APPROVED, leave.getStatus());
        assertEquals(3, balance.getUsedDays());
        assertEquals(7, balance.getRemainingDays());
        verify(userRepository).findByIdForUpdate(1L);
        verify(leaveBalanceRepository).findByUserIdAndYearAndLeaveTypeForUpdate(1L, 2026, LeaveType.ANNUAL_LEAVE);
        verify(leaveBalanceRepository).save(balance);
    }

    @Test
    void finalApprovalRejectsInsufficientBalanceWithoutSavingBalance() {
        User applicant = user(1L);
        User hr = user(3L);
        authenticate(hr);
        LeaveRequest leave = leave(applicant, LeaveStatus.PENDING_HR_APPROVAL);
        leave.setLeaveType(LeaveType.ANNUAL_LEAVE);
        leave.setLeaveDays(2.0);
        ApprovalFlow flow = flow(12L, leave, hr);
        LeaveBalance balance = new LeaveBalance();
        balance.setUser(applicant);
        balance.setYear(2026);
        balance.setLeaveType(LeaveType.ANNUAL_LEAVE);
        balance.setTotalDays(1);
        balance.setUsedDays(0);
        balance.setRemainingDays(1);

        when(approvalFlowRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(flow));
        when(approvalFlowRepository.findPendingByLeaveRequestIdForUpdate(20L)).thenReturn(List.of(flow));
        when(leaveRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(leave));
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(applicant));
        when(leaveRepository.findOverlappingLeaves(any(), any(), eq(LeaveStatus.APPROVED))).thenReturn(List.of());
        when(leaveBalanceRepository.findByUserIdAndYearAndLeaveTypeForUpdate(1L, 2026, LeaveType.ANNUAL_LEAVE))
                .thenReturn(Optional.of(balance));

        assertThrows(IllegalStateException.class,
                () -> service.batchUpdateApprovalStatus(List.of(12L), "APPROVED", null));
        verify(leaveBalanceRepository, never()).save(any());
    }

    @Test
    void managerAndHrRejectionSetsRejectedWithoutNextFlowOrBalanceDebit() {
        User applicant = user(1L);
        User manager = user(2L);
        User hr = user(3L);

        authenticate(manager);
        LeaveRequest managerStageLeave = leave(applicant, LeaveStatus.PENDING_MANAGER_APPROVAL);
        ApprovalFlow managerFlow = flow(14L, managerStageLeave, manager);
        when(approvalFlowRepository.findByIdForUpdate(14L)).thenReturn(Optional.of(managerFlow));
        when(approvalFlowRepository.findPendingByLeaveRequestIdForUpdate(20L)).thenReturn(List.of(managerFlow));
        when(leaveRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(managerStageLeave));
        when(leaveRepository.save(any(LeaveRequest.class))).thenAnswer(call -> call.getArgument(0));
        when(approvalFlowRepository.save(any(ApprovalFlow.class))).thenAnswer(call -> call.getArgument(0));

        service.updateApprovalFlowStatus(14L, "REJECTED", "经理不同意");
        assertEquals(LeaveStatus.REJECTED, managerStageLeave.getStatus());
        assertEquals("REJECTED", managerFlow.getStatus());

        authenticate(hr);
        LeaveRequest hrStageLeave = leave(applicant, LeaveStatus.PENDING_HR_APPROVAL);
        ApprovalFlow hrFlow = flow(15L, hrStageLeave, hr);
        when(approvalFlowRepository.findByIdForUpdate(15L)).thenReturn(Optional.of(hrFlow));
        when(approvalFlowRepository.findPendingByLeaveRequestIdForUpdate(20L)).thenReturn(List.of(hrFlow));
        when(leaveRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(hrStageLeave));

        service.updateApprovalFlowStatus(15L, "REJECTED", "人事不同意");
        assertEquals(LeaveStatus.REJECTED, hrStageLeave.getStatus());
        assertEquals("REJECTED", hrFlow.getStatus());

        verify(approvalFlowRepository, times(2)).save(any(ApprovalFlow.class));
        verifyNoInteractions(leaveBalanceRepository);
    }

    @Test
    void managerApprovalFailsClosedWhenNoEligibleActiveHrApproverExists() {
        User applicant = user(1L);
        User manager = user(2L);
        authenticate(manager);

        User disabledHr = user(10L);
        disabledHr.setEnabled(0);
        User resignedHr = user(11L);
        resignedHr.setPersonnelStatus(PersonnelStatus.RESIGNED);
        User selfHr = applicant;
        User sameManagerHr = manager;

        LeaveRequest leave = leave(applicant, LeaveStatus.PENDING_MANAGER_APPROVAL);
        ApprovalFlow flow = flow(16L, leave, manager);
        when(approvalFlowRepository.findByIdForUpdate(16L)).thenReturn(Optional.of(flow));
        when(approvalFlowRepository.findPendingByLeaveRequestIdForUpdate(20L)).thenReturn(List.of(flow));
        when(leaveRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(leave));
        when(userRepository.findByRoles_Name("ROLE_HR_MANAGER"))
                .thenReturn(List.of(disabledHr, resignedHr, selfHr, sameManagerHr));
        when(userRepository.findByRoles_Name("HR_MANAGER")).thenReturn(List.of());
        when(userRepository.findByRoles_Name("ROLE_HR")).thenReturn(List.of());
        when(userRepository.findByRoles_Name("HR")).thenReturn(List.of());

        assertThrows(IllegalStateException.class,
                () -> service.updateApprovalFlowStatus(16L, "APPROVED", "经理同意"));
        assertEquals(LeaveStatus.PENDING_MANAGER_APPROVAL, leave.getStatus());
        verify(leaveRepository, never()).save(any());
        verify(approvalFlowRepository, never()).save(any());
    }

    @Test
    void hrFinalApprovalRejectsOverlappingApprovedLeaveWithoutDebitingBalance() {
        User applicant = user(1L);
        User hr = user(3L);
        authenticate(hr);

        LeaveRequest leave = leave(applicant, LeaveStatus.PENDING_HR_APPROVAL);
        leave.setLeaveType(LeaveType.ANNUAL_LEAVE);
        leave.setLeaveDays(2.0);
        ApprovalFlow flow = flow(17L, leave, hr);

        LeaveRequest overlapping = leave(applicant, LeaveStatus.APPROVED);
        overlapping.setId(99L);

        when(approvalFlowRepository.findByIdForUpdate(17L)).thenReturn(Optional.of(flow));
        when(approvalFlowRepository.findPendingByLeaveRequestIdForUpdate(20L)).thenReturn(List.of(flow));
        when(leaveRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(leave));
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(applicant));
        when(leaveRepository.findOverlappingLeaves(any(), any(), eq(LeaveStatus.APPROVED)))
                .thenReturn(List.of(overlapping));

        assertThrows(IllegalStateException.class,
                () -> service.updateApprovalFlowStatus(17L, "APPROVED", "同意"));
        verifyNoInteractions(leaveBalanceRepository);
        verify(leaveRepository, never()).save(any());
    }

    @Test
    void hrFinalApprovalApprovesNonQuotaMarriageLeaveWithoutTouchingBalance() {
        User applicant = user(1L);
        User hr = user(3L);
        authenticate(hr);

        LeaveRequest leave = leave(applicant, LeaveStatus.PENDING_HR_APPROVAL);
        leave.setLeaveType(LeaveType.MARRIAGE_LEAVE);
        leave.setLeaveDays(3.0);
        ApprovalFlow flow = flow(18L, leave, hr);

        when(approvalFlowRepository.findByIdForUpdate(18L)).thenReturn(Optional.of(flow));
        when(approvalFlowRepository.findPendingByLeaveRequestIdForUpdate(20L)).thenReturn(List.of(flow));
        when(leaveRepository.findByIdForUpdate(20L)).thenReturn(Optional.of(leave));
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(applicant));
        when(leaveRepository.findOverlappingLeaves(any(), any(), eq(LeaveStatus.APPROVED))).thenReturn(List.of());
        when(leaveRepository.save(any(LeaveRequest.class))).thenAnswer(call -> call.getArgument(0));
        when(approvalFlowRepository.save(any(ApprovalFlow.class))).thenAnswer(call -> call.getArgument(0));

        service.updateApprovalFlowStatus(18L, "APPROVED", "恭喜");
        assertEquals(LeaveStatus.APPROVED, leave.getStatus());
        assertEquals("APPROVED", flow.getStatus());
        verifyNoInteractions(leaveBalanceRepository);
    }

    @Test
    void leaveFlowRejectsInvalidApprovalStatus() {
        User applicant = user(1L);
        User manager = user(2L);
        authenticate(manager);

        LeaveRequest leave = leave(applicant, LeaveStatus.PENDING_MANAGER_APPROVAL);
        ApprovalFlow flow = flow(19L, leave, manager);
        when(approvalFlowRepository.findByIdForUpdate(19L)).thenReturn(Optional.of(flow));

        assertThrows(IllegalArgumentException.class,
                () -> service.updateApprovalFlowStatus(19L, "PENDING", "无效状态"));
        assertThrows(IllegalArgumentException.class,
                () -> service.updateApprovalFlowStatus(19L, "UNKNOWN", "无效状态"));
        verify(approvalFlowRepository, never()).save(any());
    }

    private static LeaveRequest leave(User applicant, LeaveStatus status) {
        LeaveRequest leave = new LeaveRequest();
        leave.setId(20L);
        leave.setApplicant(applicant);
        leave.setStatus(status);
        leave.setStartDate(LocalDateTime.of(2026, 6, 1, 9, 0));
        leave.setEndDate(LocalDateTime.of(2026, 6, 2, 18, 0));
        return leave;
    }

    private static ApprovalFlow flow(Long id, LeaveRequest leave, User approver) {
        ApprovalFlow flow = new ApprovalFlow();
        flow.setId(id);
        flow.setLeaveRequest(leave);
        flow.setApprover(approver);
        flow.setRequestType("LEAVE");
        flow.setStatus("PENDING");
        return flow;
    }

    private static ApprovalFlow workTimeFlow(Long id, WorkTimeRecord record) {
        ApprovalFlow flow = new ApprovalFlow();
        flow.setId(id);
        flow.setRequestType("WORKTIME");
        flow.setStatus("PENDING");
        flow.setWorkTimeRecord(record);
        return flow;
    }

    private static User user(Long id) {
        User user = new User();
        user.setId(id);
        user.setUsername("user-" + id);
        user.setEnabled(1);
        user.setPersonnelStatus(PersonnelStatus.ACTIVE);
        return user;
    }

    private static void authenticate(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, "test", user.getAuthorities()));
    }
}

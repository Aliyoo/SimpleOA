package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.ApprovalFlow;
import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.ReimbursementRequest;
import com.example.simpleoa.model.ReimbursementStatus;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.ApprovalFlowRepository;
import com.example.simpleoa.repository.LeaveBalanceRepository;
import com.example.simpleoa.repository.LeaveRepository;
import com.example.simpleoa.repository.ReimbursementRequestRepository;
import com.example.simpleoa.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApprovalFlowReimbursementWorkflowTest {
    @Mock private ApprovalFlowRepository approvalFlowRepository;
    @Mock private ReimbursementRequestRepository reimbursementRequestRepository;
    @Mock private UserRepository userRepository;
    @Mock private LeaveRepository leaveRepository;
    @Mock private LeaveBalanceRepository leaveBalanceRepository;
    @InjectMocks private ApprovalFlowServiceImpl service;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void assignedManagerApprovalAdvancesRequestAndCreatesLeaderFlow() {
        User applicant = user(1L, "applicant");
        applicant.setRoles(List.of(role("ROLE_SOFTWARE_STAFF")));
        User manager = user(2L, "manager");
        User leader = user(3L, "leader");
        authenticate(manager);
        ReimbursementRequest request = request(applicant, ReimbursementStatus.PENDING_MANAGER_APPROVAL);
        ApprovalFlow flow = flow(10L, request, manager);

        when(approvalFlowRepository.findByIdForUpdate(10L)).thenReturn(Optional.of(flow));
        when(reimbursementRequestRepository.findById(20L)).thenReturn(Optional.of(request));
        when(userRepository.findById(1L)).thenReturn(Optional.of(applicant));
        when(userRepository.findFirstByRoles_Name("ROLE_SOFTWARE_LEADER")).thenReturn(leader);
        when(reimbursementRequestRepository.save(any(ReimbursementRequest.class)))
                .thenAnswer(call -> call.getArgument(0));
        when(approvalFlowRepository.save(any(ApprovalFlow.class)))
                .thenAnswer(call -> call.getArgument(0));

        ApprovalFlow updated = service.updateApprovalFlowStatus(10L, "APPROVED", "项目经理同意");

        assertEquals("APPROVED", updated.getStatus());
        assertEquals(ReimbursementStatus.PENDING_LEADER_APPROVAL, request.getStatus());
        verify(approvalFlowRepository).save(argThat(next -> next != flow &&
                next.getApprover() != null && next.getApprover().getId().equals(3L) &&
                "REIMBURSEMENT".equals(next.getRequestType()) && "PENDING".equals(next.getStatus())));
    }

    @Test
    void assignedLeaderApprovalAdvancesRequestToFinanceReview() {
        User applicant = user(1L, "applicant");
        User leader = user(3L, "leader");
        authenticate(leader);
        ReimbursementRequest request = request(applicant, ReimbursementStatus.PENDING_LEADER_APPROVAL);
        ApprovalFlow flow = flow(11L, request, leader);

        when(approvalFlowRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(flow));
        when(reimbursementRequestRepository.findById(20L)).thenReturn(Optional.of(request));
        when(reimbursementRequestRepository.save(any(ReimbursementRequest.class)))
                .thenAnswer(call -> call.getArgument(0));
        when(approvalFlowRepository.save(any(ApprovalFlow.class)))
                .thenAnswer(call -> call.getArgument(0));

        ApprovalFlow updated = service.updateApprovalFlowStatus(11L, "APPROVED", "领导同意");

        assertEquals("APPROVED", updated.getStatus());
        assertEquals(ReimbursementStatus.PENDING_FINANCE_REVIEW, request.getStatus());
        verify(reimbursementRequestRepository).save(request);
    }

    @Test
    void nonAssignedUserCannotApproveReimbursementOrChangeRequest() {
        User assignedManager = user(2L, "assigned-manager");
        User otherUser = user(4L, "other-user");
        authenticate(otherUser);
        ReimbursementRequest request = request(user(1L, "applicant"),
                ReimbursementStatus.PENDING_MANAGER_APPROVAL);
        ApprovalFlow flow = flow(12L, request, assignedManager);
        when(approvalFlowRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(flow));

        assertThrows(AccessDeniedException.class,
                () -> service.updateApprovalFlowStatus(12L, "APPROVED", "越权尝试"));

        assertEquals("PENDING", flow.getStatus());
        assertEquals(ReimbursementStatus.PENDING_MANAGER_APPROVAL, request.getStatus());
        verifyNoInteractions(reimbursementRequestRepository);
        verify(approvalFlowRepository, never()).save(any(ApprovalFlow.class));
    }

    @Test
    void assignedApproverCannotProcessFlowWhenRequestIsNoLongerPending() {
        User manager = user(2L, "manager");
        authenticate(manager);
        ReimbursementRequest request = request(user(1L, "applicant"), ReimbursementStatus.APPROVED);
        ApprovalFlow flow = flow(13L, request, manager);
        when(approvalFlowRepository.findByIdForUpdate(13L)).thenReturn(Optional.of(flow));
        when(reimbursementRequestRepository.findById(20L)).thenReturn(Optional.of(request));

        assertThrows(IllegalStateException.class,
                () -> service.updateApprovalFlowStatus(13L, "APPROVED", "重复审批"));

        assertEquals("PENDING", flow.getStatus());
        assertEquals(ReimbursementStatus.APPROVED, request.getStatus());
        verify(reimbursementRequestRepository, never()).save(any(ReimbursementRequest.class));
        verify(approvalFlowRepository, never()).save(any(ApprovalFlow.class));
    }

    @Test
    void assignedApproverCanReturnRequestAndSynchronizeFlowAndRequest() {
        User manager = user(2L, "manager");
        authenticate(manager);
        ReimbursementRequest request = request(user(1L, "applicant"),
                ReimbursementStatus.PENDING_MANAGER_APPROVAL);
        ApprovalFlow flow = flow(14L, request, manager);
        when(approvalFlowRepository.findByIdForUpdate(14L)).thenReturn(Optional.of(flow));
        when(reimbursementRequestRepository.findById(20L)).thenReturn(Optional.of(request));
        when(reimbursementRequestRepository.save(any(ReimbursementRequest.class)))
                .thenAnswer(call -> call.getArgument(0));
        when(approvalFlowRepository.save(any(ApprovalFlow.class)))
                .thenAnswer(call -> call.getArgument(0));

        ApprovalFlow updated = service.updateApprovalFlowStatus(14L, "REJECTED", "RETURN: 请补充凭证");

        assertEquals("REJECTED", updated.getStatus());
        assertEquals(ReimbursementStatus.RETURNED, request.getStatus());
        assertEquals("请补充凭证", request.getComment());
        verify(reimbursementRequestRepository).save(request);
    }

    @Test
    void financeApprovalFailsClosedWhenBudgetProcessingServiceIsUnavailable() {
        User finance = user(5L, "finance");
        authenticate(finance);
        ReimbursementRequest request = request(user(1L, "applicant"),
                ReimbursementStatus.PENDING_FINANCE_REVIEW);
        ApprovalFlow flow = flow(15L, request, finance);
        when(approvalFlowRepository.findByIdForUpdate(15L)).thenReturn(Optional.of(flow));
        when(reimbursementRequestRepository.findById(20L)).thenReturn(Optional.of(request));

        assertThrows(IllegalStateException.class,
                () -> service.updateApprovalFlowStatus(15L, "APPROVED", "财务通过"));

        assertEquals("PENDING", flow.getStatus());
        assertEquals(ReimbursementStatus.PENDING_FINANCE_REVIEW, request.getStatus());
        verify(reimbursementRequestRepository, never()).save(any(ReimbursementRequest.class));
        verify(approvalFlowRepository, never()).save(any(ApprovalFlow.class));
    }

    @Test
    void financeApprovalCallsProcessApprovedReimbursementAndSavesFlow() {
        User finance = user(5L, "finance");
        authenticate(finance);
        ReimbursementServiceImpl reimbursementService = org.mockito.Mockito.mock(ReimbursementServiceImpl.class);
        service.setReimbursementService(reimbursementService);

        ReimbursementRequest request = request(user(1L, "applicant"),
                ReimbursementStatus.PENDING_FINANCE_REVIEW);
        ApprovalFlow flow = flow(16L, request, finance);
        when(approvalFlowRepository.findByIdForUpdate(16L)).thenReturn(Optional.of(flow));
        when(reimbursementRequestRepository.findById(20L)).thenReturn(Optional.of(request));
        when(approvalFlowRepository.save(any(ApprovalFlow.class))).thenAnswer(call -> call.getArgument(0));

        ApprovalFlow updated = service.updateApprovalFlowStatus(16L, "APPROVED", "财务同意");

        verify(reimbursementService).processApprovedReimbursement(20L);
        assertEquals("APPROVED", updated.getStatus());
        verify(approvalFlowRepository).save(flow);
    }

    @Test
    void financeApprovalBudgetFailureThrowsAndDoesNotSaveFlow() {
        User finance = user(5L, "finance");
        authenticate(finance);
        ReimbursementServiceImpl reimbursementService = org.mockito.Mockito.mock(ReimbursementServiceImpl.class);
        org.mockito.Mockito.doThrow(new RuntimeException("budget exceeded"))
                .when(reimbursementService).processApprovedReimbursement(20L);
        service.setReimbursementService(reimbursementService);

        ReimbursementRequest request = request(user(1L, "applicant"),
                ReimbursementStatus.PENDING_FINANCE_REVIEW);
        ApprovalFlow flow = flow(17L, request, finance);
        when(approvalFlowRepository.findByIdForUpdate(17L)).thenReturn(Optional.of(flow));
        when(reimbursementRequestRepository.findById(20L)).thenReturn(Optional.of(request));

        assertThrows(RuntimeException.class,
                () -> service.updateApprovalFlowStatus(17L, "APPROVED", "财务同意"));
        verify(approvalFlowRepository, never()).save(any(ApprovalFlow.class));
    }

    @Test
    void directRejectionWithoutReturnPrefixSetsRejectedAndPreservesComment() {
        User leader = user(3L, "leader");
        authenticate(leader);
        ReimbursementRequest request = request(user(1L, "applicant"),
                ReimbursementStatus.PENDING_LEADER_APPROVAL);
        ApprovalFlow flow = flow(18L, request, leader);
        when(approvalFlowRepository.findByIdForUpdate(18L)).thenReturn(Optional.of(flow));
        when(reimbursementRequestRepository.findById(20L)).thenReturn(Optional.of(request));
        when(reimbursementRequestRepository.save(any(ReimbursementRequest.class)))
                .thenAnswer(call -> call.getArgument(0));
        when(approvalFlowRepository.save(any(ApprovalFlow.class)))
                .thenAnswer(call -> call.getArgument(0));

        ApprovalFlow updated = service.updateApprovalFlowStatus(18L, "REJECTED", "不符合报销标准");

        assertEquals("REJECTED", updated.getStatus());
        assertEquals(ReimbursementStatus.REJECTED, request.getStatus());
        assertEquals("不符合报销标准", request.getComment());
    }

    @Test
    void reimbursementFlowRejectsInvalidStatus() {
        User manager = user(2L, "manager");
        authenticate(manager);
        ReimbursementRequest request = request(user(1L, "applicant"),
                ReimbursementStatus.PENDING_MANAGER_APPROVAL);
        ApprovalFlow flow = flow(19L, request, manager);
        when(approvalFlowRepository.findByIdForUpdate(19L)).thenReturn(Optional.of(flow));

        assertThrows(IllegalArgumentException.class,
                () -> service.updateApprovalFlowStatus(19L, "PENDING", "无效状态"));
        assertThrows(IllegalArgumentException.class,
                () -> service.updateApprovalFlowStatus(19L, "CANCELLED", "无效状态"));
        verify(reimbursementRequestRepository, never()).save(any(ReimbursementRequest.class));
        verify(approvalFlowRepository, never()).save(any(ApprovalFlow.class));
    }

    @Test
    void batchUpdateApprovalStatusEnforcesAssignedApproverOnReimbursement() {
        User applicant = user(1L, "applicant");
        User assignedLeader = user(3L, "leader");
        User otherUser = user(9L, "intruder");
        ReimbursementRequest request = request(applicant, ReimbursementStatus.PENDING_LEADER_APPROVAL);
        ApprovalFlow flow = flow(21L, request, assignedLeader);
        when(approvalFlowRepository.findByIdForUpdate(21L)).thenReturn(Optional.of(flow));

        authenticate(otherUser);
        assertThrows(AccessDeniedException.class,
                () -> service.batchUpdateApprovalStatus(List.of(21L), "APPROVED", "越权"));
        assertEquals("PENDING", flow.getStatus());

        authenticate(assignedLeader);
        when(reimbursementRequestRepository.findById(20L)).thenReturn(Optional.of(request));
        when(reimbursementRequestRepository.save(any(ReimbursementRequest.class)))
                .thenAnswer(call -> call.getArgument(0));
        when(approvalFlowRepository.save(any(ApprovalFlow.class)))
                .thenAnswer(call -> call.getArgument(0));

        assertEquals(1, service.batchUpdateApprovalStatus(List.of(21L), "APPROVED", "批量通过"));
        assertEquals("APPROVED", flow.getStatus());
        assertEquals(ReimbursementStatus.PENDING_FINANCE_REVIEW, request.getStatus());
    }

    private static ReimbursementRequest request(User applicant, ReimbursementStatus status) {
        ReimbursementRequest request = new ReimbursementRequest();
        request.setId(20L);
        request.setApplicant(applicant);
        request.setStatus(status);
        return request;
    }

    private static ApprovalFlow flow(Long id, ReimbursementRequest request, User approver) {
        ApprovalFlow flow = new ApprovalFlow();
        flow.setId(id);
        flow.setReimbursementRequest(request);
        flow.setApprover(approver);
        flow.setRequestType("REIMBURSEMENT");
        flow.setStatus("PENDING");
        return flow;
    }

    private static User user(Long id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setEnabled(1);
        user.setPersonnelStatus(PersonnelStatus.ACTIVE);
        user.setRoles(new ArrayList<>());
        return user;
    }

    private static Role role(String name) {
        Role role = new Role();
        role.setName(name);
        return role;
    }

    private static void authenticate(User user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, "test", user.getAuthorities()));
    }
}

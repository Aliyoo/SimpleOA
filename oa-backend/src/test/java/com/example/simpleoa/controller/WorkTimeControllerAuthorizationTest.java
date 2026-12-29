package com.example.simpleoa.controller;

import com.example.simpleoa.model.ApprovalFlow;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.model.WorkTimeRecord;
import com.example.simpleoa.repository.ApprovalFlowRepository;
import com.example.simpleoa.repository.WorkTimeRecordRepository;
import com.example.simpleoa.service.ProjectPermissionEvaluator;
import com.example.simpleoa.service.WorkTimeService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WorkTimeControllerAuthorizationTest {

    private final WorkTimeRecordRepository workTimeRecordRepository = mock(WorkTimeRecordRepository.class);
    private final ApprovalFlowRepository approvalFlowRepository = mock(ApprovalFlowRepository.class);
    private final WorkTimeService workTimeService = new WorkTimeService(workTimeRecordRepository);
    private final WorkTimeController workTimeController = new WorkTimeController(workTimeService);

    @BeforeEach
    void wireDependencies() {
        ReflectionTestUtils.setField(workTimeService, "approvalFlowRepository", approvalFlowRepository);
        ReflectionTestUtils.setField(workTimeService, "projectPermissionEvaluator", new ProjectPermissionEvaluator());
        when(workTimeRecordRepository.save(any(WorkTimeRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void regularEmployeeCannotApproveRejectBatchApproveOrDeleteOthersRecord() {
        User owner = user(10L, "ROLE_USER");
        User otherEmployee = user(99L, "ROLE_USER");
        WorkTimeRecord record = record(1L, owner, project(7L, user(42L, "ROLE_MANAGER")), false, "PENDING");
        when(workTimeRecordRepository.findById(1L)).thenReturn(Optional.of(record));
        when(approvalFlowRepository.findByWorkTimeRecordId(1L)).thenReturn(List.of());
        authenticate(otherEmployee);

        assertThrows(AccessDeniedException.class, () -> workTimeController.approveWorkTime(1L));
        assertThrows(AccessDeniedException.class, () -> workTimeController.rejectWorkTime(1L, Map.of("reason", "nope")));
        assertThrows(AccessDeniedException.class, () -> workTimeController.batchApproveWorkTime(List.of(1L)));
        assertThrows(AccessDeniedException.class, () -> workTimeController.deleteWorkTime(1L));

        verify(workTimeRecordRepository, never()).save(any(WorkTimeRecord.class));
        verify(workTimeRecordRepository, never()).deleteById(1L);
    }

    @Test
    void ownerCanDeleteUnapprovedRecordButCannotDeleteApprovedRecord() {
        User owner = user(10L, "ROLE_USER");
        Project project = project(7L, user(42L, "ROLE_MANAGER"));
        WorkTimeRecord pending = record(1L, owner, project, false, "PENDING");
        WorkTimeRecord approved = record(2L, owner, project, true, "APPROVED");
        when(workTimeRecordRepository.findById(1L)).thenReturn(Optional.of(pending));
        when(workTimeRecordRepository.findById(2L)).thenReturn(Optional.of(approved));
        authenticate(owner);

        workTimeController.deleteWorkTime(1L);
        verify(workTimeRecordRepository).deleteById(1L);

        assertThrows(AccessDeniedException.class, () -> workTimeController.deleteWorkTime(2L));
        verify(workTimeRecordRepository, never()).deleteById(2L);
    }

    @Test
    void projectManagerAssignedApproverAndAdminCanApproveOrReject() {
        User owner = user(10L, "ROLE_USER");
        User projectManager = user(42L, "ROLE_USER");
        User assignedApprover = user(55L, "ROLE_USER");
        User admin = user(1L, "ROLE_ADMIN");
        Project project = project(7L, projectManager);
        WorkTimeRecord record = record(1L, owner, project, false, "PENDING");
        ApprovalFlow flow = new ApprovalFlow();
        flow.setApprover(assignedApprover);

        when(workTimeRecordRepository.findById(1L)).thenReturn(Optional.of(record));
        when(approvalFlowRepository.findByWorkTimeRecordId(1L)).thenReturn(List.of(flow));

        authenticate(projectManager);
        assertEquals("APPROVED", workTimeController.approveWorkTime(1L).getStatus());

        authenticate(assignedApprover);
        assertEquals("REJECTED: bad hours", workTimeController.rejectWorkTime(1L, Map.of("reason", "bad hours")).getStatus());

        authenticate(admin);
        assertEquals("APPROVED", workTimeController.approveWorkTime(1L).getStatus());
    }

    private User user(Long id, String roleName) {
        Role role = new Role();
        role.setName(roleName);
        User user = new User();
        user.setId(id);
        user.setRoles(List.of(role));
        return user;
    }

    private Project project(Long id, User manager) {
        Project project = new Project();
        project.setId(id);
        project.setManager(manager);
        return project;
    }

    private WorkTimeRecord record(Long id, User owner, Project project, Boolean approved, String status) {
        WorkTimeRecord record = new WorkTimeRecord();
        record.setId(id);
        record.setUser(owner);
        record.setProject(project);
        record.setApproved(approved);
        record.setStatus(status);
        return record;
    }

    private void authenticate(User user) {
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}

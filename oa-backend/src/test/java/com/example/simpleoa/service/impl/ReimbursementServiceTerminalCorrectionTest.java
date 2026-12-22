package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ProjectStatus;
import com.example.simpleoa.model.ReimbursementRequest;
import com.example.simpleoa.model.ReimbursementRequestDTO;
import com.example.simpleoa.model.ReimbursementStatus;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.BudgetItemRepository;
import com.example.simpleoa.repository.BudgetRepository;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.repository.ReimbursementItemRepository;
import com.example.simpleoa.repository.ReimbursementRequestRepository;
import com.example.simpleoa.repository.UserRepository;
import com.example.simpleoa.service.ApprovalFlowService;
import com.example.simpleoa.service.BudgetService;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReimbursementServiceTerminalCorrectionTest {

    private final ReimbursementRequestRepository reimbursementRequestRepository = mock(ReimbursementRequestRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final ProjectRepository projectRepository = mock(ProjectRepository.class);
    private final ReimbursementServiceImpl reimbursementService = new ReimbursementServiceImpl(
            reimbursementRequestRepository,
            mock(ReimbursementItemRepository.class),
            userRepository,
            projectRepository,
            mock(BudgetRepository.class),
            mock(BudgetItemRepository.class),
            mock(BudgetService.class),
            mock(ApprovalFlowService.class)
    );

    @Test
    void completedProjectRejectsOrdinaryReimbursementCreation() {
        User user = ordinaryUser();
        Project project = projectWithStatus(ProjectStatus.COMPLETED);
        ReimbursementRequestDTO dto = dtoForProject(project.getId());
        when(userRepository.findById(11L)).thenReturn(Optional.of(user));
        when(projectRepository.findById(7L)).thenReturn(Optional.of(project));

        assertThrows(RuntimeException.class, () -> reimbursementService.createReimbursement(dto, 11L));

        verify(reimbursementRequestRepository, never()).save(any(ReimbursementRequest.class));
    }

    @Test
    void nonAdminCannotForgeHistoricalCorrection() {
        User user = ordinaryUser();
        Project project = projectWithStatus(ProjectStatus.IN_PROGRESS);
        ReimbursementRequestDTO dto = dtoForProject(project.getId());
        dto.setHistoricalCorrection(true);
        dto.setCorrectionReason("补录遗漏报销");
        when(userRepository.findById(11L)).thenReturn(Optional.of(user));

        assertThrows(AccessDeniedException.class, () -> reimbursementService.createReimbursement(dto, 11L));

        verify(reimbursementRequestRepository, never()).save(any(ReimbursementRequest.class));
    }

    @Test
    void adminCannotMarkActiveProjectReimbursementAsHistoricalCorrection() {
        User admin = adminUser();
        Project project = projectWithStatus(ProjectStatus.IN_PROGRESS);
        ReimbursementRequestDTO dto = dtoForProject(project.getId());
        dto.setHistoricalCorrection(true);
        dto.setCorrectionReason("误用补录标识");
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(projectRepository.findById(7L)).thenReturn(Optional.of(project));

        assertThrows(IllegalArgumentException.class, () -> reimbursementService.createReimbursement(dto, 1L));

        verify(reimbursementRequestRepository, never()).save(any(ReimbursementRequest.class));
    }

    @Test
    void adminCannotMarkUnassociatedReimbursementAsHistoricalCorrection() {
        User admin = adminUser();
        ReimbursementRequestDTO dto = dtoForProject(null);
        dto.setHistoricalCorrection(true);
        dto.setCorrectionReason("无项目补录");
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));

        assertThrows(IllegalArgumentException.class, () -> reimbursementService.createReimbursement(dto, 1L));

        verify(reimbursementRequestRepository, never()).save(any(ReimbursementRequest.class));
    }

    @Test
    void adminCanBackfillTerminalProjectReimbursementWithExplicitReason() {
        User admin = adminUser();
        Project project = projectWithStatus(ProjectStatus.CLOSED);
        ReimbursementRequestDTO dto = dtoForProject(project.getId());
        dto.setHistoricalCorrection(true);
        dto.setCorrectionReason("  项目关闭前遗漏报销补录  ");
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(projectRepository.findById(7L)).thenReturn(Optional.of(project));
        when(reimbursementRequestRepository.save(any(ReimbursementRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ReimbursementRequest saved = reimbursementService.createReimbursement(dto, 1L);

        assertEquals(true, saved.getHistoricalCorrection());
        assertEquals("项目关闭前遗漏报销补录", saved.getCorrectionReason());
    }

    @Test
    void updateOfExistingTerminalProjectReimbursementIsBlockedWithoutCorrection() {
        User user = ordinaryUser();
        Project project = projectWithStatus(ProjectStatus.COMPLETED);
        ReimbursementRequest existing = existingDraftInProject(project);
        ReimbursementRequestDTO dto = dtoForProject(null);
        when(userRepository.findById(11L)).thenReturn(Optional.of(user));
        when(reimbursementRequestRepository.findById(99L)).thenReturn(Optional.of(existing));

        assertThrows(RuntimeException.class, () -> reimbursementService.updateReimbursement(99L, dto, 11L));

        verify(reimbursementRequestRepository, never()).save(any(ReimbursementRequest.class));
    }

    @Test
    void terminalProjectDraftWithoutCorrectionCannotBeSubmittedForApproval() {
        User user = ordinaryUser();
        Project project = projectWithStatus(ProjectStatus.COMPLETED);
        ReimbursementRequest existing = existingDraftInProject(project);
        existing.setApplicant(user);
        when(userRepository.findById(11L)).thenReturn(Optional.of(user));
        when(reimbursementRequestRepository.findById(99L)).thenReturn(Optional.of(existing));

        assertThrows(RuntimeException.class, () -> reimbursementService.submitForApproval(99L, 11L));

        verify(reimbursementRequestRepository, never()).save(any(ReimbursementRequest.class));
    }

    @Test
    void ordinaryUserCannotMoveTerminalProjectReimbursementToActiveProject() {
        User user = ordinaryUser();
        Project terminalProject = projectWithStatus(ProjectStatus.COMPLETED);
        Project activeProject = projectWithStatus(ProjectStatus.IN_PROGRESS);
        activeProject.setId(8L);
        ReimbursementRequest existing = existingDraftInProject(terminalProject);
        ReimbursementRequestDTO dto = dtoForProject(8L);
        when(userRepository.findById(11L)).thenReturn(Optional.of(user));
        when(reimbursementRequestRepository.findById(99L)).thenReturn(Optional.of(existing));
        when(projectRepository.findById(8L)).thenReturn(Optional.of(activeProject));

        assertThrows(RuntimeException.class, () -> reimbursementService.updateReimbursement(99L, dto, 11L));

        verify(reimbursementRequestRepository, never()).save(any(ReimbursementRequest.class));
    }

    @Test
    void adminCanCorrectExistingTerminalProjectReimbursementWithReason() {
        User admin = adminUser();
        Project project = projectWithStatus(ProjectStatus.COMPLETED);
        ReimbursementRequest existing = existingDraftInProject(project);
        ReimbursementRequestDTO dto = dtoForProject(null);
        dto.setHistoricalCorrection(true);
        dto.setCorrectionReason("补录审批前遗漏明细");
        when(userRepository.findById(1L)).thenReturn(Optional.of(admin));
        when(reimbursementRequestRepository.findById(99L)).thenReturn(Optional.of(existing));
        when(reimbursementRequestRepository.save(any(ReimbursementRequest.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ReimbursementRequest saved = reimbursementService.updateReimbursement(99L, dto, 1L);

        assertEquals(true, saved.getHistoricalCorrection());
        assertEquals("补录审批前遗漏明细", saved.getCorrectionReason());
    }

    private ReimbursementRequestDTO dtoForProject(Long projectId) {
        ReimbursementRequestDTO dto = new ReimbursementRequestDTO();
        dto.setTitle("测试报销");
        dto.setProjectId(projectId);
        return dto;
    }

    private ReimbursementRequest existingDraftInProject(Project project) {
        ReimbursementRequest request = new ReimbursementRequest();
        request.setId(99L);
        request.setProject(project);
        request.setStatus(ReimbursementStatus.DRAFT);
        request.setItems(new ArrayList<>());
        return request;
    }

    private Project projectWithStatus(ProjectStatus status) {
        Project project = new Project();
        project.setId(7L);
        project.setName("测试项目");
        project.setStatus(status);
        return project;
    }

    private User ordinaryUser() {
        User user = new User();
        user.setId(11L);
        user.setUsername("employee");
        user.setRoles(List.of());
        return user;
    }

    private User adminUser() {
        User user = new User();
        user.setId(1L);
        user.setUsername("admin");
        Role role = new Role();
        role.setName("ROLE_ADMIN");
        user.setRoles(List.of(role));
        return user;
    }
}

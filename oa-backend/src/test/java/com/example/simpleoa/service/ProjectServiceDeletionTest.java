package com.example.simpleoa.service;

import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ProjectStatus;
import com.example.simpleoa.repository.BudgetRepository;
import com.example.simpleoa.repository.LeaveRequestRepository;
import com.example.simpleoa.repository.PaymentCollectionRepository;
import com.example.simpleoa.repository.ProjectContractRepository;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.repository.ReimbursementRequestRepository;
import com.example.simpleoa.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProjectServiceDeletionTest {

    private final ProjectRepository projectRepository = mock(ProjectRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final WorkTimeService workTimeService = mock(WorkTimeService.class);
    private final ProjectMemberHistoryService memberHistoryService = mock(ProjectMemberHistoryService.class);
    private final ProjectContractRepository contractRepository = mock(ProjectContractRepository.class);
    private final PaymentCollectionRepository paymentCollectionRepository = mock(PaymentCollectionRepository.class);
    private final BudgetRepository budgetRepository = mock(BudgetRepository.class);
    private final ReimbursementRequestRepository reimbursementRequestRepository = mock(ReimbursementRequestRepository.class);
    private final LeaveRequestRepository leaveRequestRepository = mock(LeaveRequestRepository.class);
    private final ProjectService projectService = new ProjectService(
            projectRepository,
            userRepository,
            workTimeService,
            memberHistoryService,
            contractRepository,
            paymentCollectionRepository,
            budgetRepository,
            reimbursementRequestRepository,
            leaveRequestRepository
    );

    @Test
    void deleteProjectSoftCancelsWhenContractsExist() {
        Project project = project(7L);
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));
        when(contractRepository.countByProjectId(7L)).thenReturn(1L);

        projectService.deleteProject(7L);

        assertEquals(ProjectStatus.CANCELLED, project.getStatus());
        verify(projectRepository).findByIdForUpdate(7L);
        verify(projectRepository).save(project);
        verify(projectRepository, never()).delete(project);
    }

    @Test
    void deleteProjectSoftCancelsWhenPaymentCollectionsExist() {
        Project project = project(7L);
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));
        when(paymentCollectionRepository.countByProjectId(7L)).thenReturn(1L);

        projectService.deleteProject(7L);

        assertEquals(ProjectStatus.CANCELLED, project.getStatus());
        verify(projectRepository).save(project);
        verify(projectRepository, never()).delete(project);
    }

    @Test
    void deleteProjectSoftCancelsWhenBudgetsExist() {
        Project project = project(7L);
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));
        when(budgetRepository.countByProjectId(7L)).thenReturn(1L);

        projectService.deleteProject(7L);

        assertEquals(ProjectStatus.CANCELLED, project.getStatus());
        verify(projectRepository).save(project);
        verify(projectRepository, never()).delete(project);
    }

    @Test
    void deleteProjectSoftCancelsWhenReimbursementsExist() {
        Project project = project(7L);
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));
        when(reimbursementRequestRepository.countByProjectId(7L)).thenReturn(1L);

        projectService.deleteProject(7L);

        assertEquals(ProjectStatus.CANCELLED, project.getStatus());
        verify(projectRepository).save(project);
        verify(projectRepository, never()).delete(project);
    }

    @Test
    void deleteProjectSoftCancelsWhenLeaveRequestsExist() {
        Project project = project(7L);
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));
        when(leaveRequestRepository.countByProjectId(7L)).thenReturn(1L);

        projectService.deleteProject(7L);

        assertEquals(ProjectStatus.CANCELLED, project.getStatus());
        verify(projectRepository).save(project);
        verify(projectRepository, never()).delete(project);
    }

    @Test
    void deleteProjectStillHardDeletesWhenNoAssociatedDataExists() {
        Project project = project(7L);
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));

        projectService.deleteProject(7L);

        verify(projectRepository).delete(project);
        verify(projectRepository, never()).save(any(Project.class));
    }

    private Project project(Long id) {
        Project project = new Project();
        project.setId(id);
        project.setName("删除测试项目");
        return project;
    }
}

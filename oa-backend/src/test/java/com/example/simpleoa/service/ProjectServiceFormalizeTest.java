package com.example.simpleoa.service;

import com.example.simpleoa.dto.ProjectFormalizeRequestDTO;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ProjectStatus;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.ProjectContractRepository;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProjectServiceFormalizeTest {

    private final ProjectRepository projectRepository = mock(ProjectRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final WorkTimeService workTimeService = mock(WorkTimeService.class);
    private final ProjectMemberHistoryService memberHistoryService = mock(ProjectMemberHistoryService.class);
    private final ProjectContractRepository contractRepository = mock(ProjectContractRepository.class);
    private final ProjectService projectService = new ProjectService(
            projectRepository,
            userRepository,
            workTimeService,
            memberHistoryService,
            contractRepository
    );

    @Test
    void formalizeTemporaryProjectAppliesBasicChangesAndRecordsChangeTime() {
        Project project = temporaryProject();
        User manager = new User();
        manager.setId(42L);
        ProjectFormalizeRequestDTO request = new ProjectFormalizeRequestDTO();
        request.setName("正式项目名称");
        request.setDescription("签订正式合同");
        request.setPriority("1");
        request.setType("software");
        request.setTotalBudget(120000.0);
        request.setManagerId(42L);
        request.setStartDate(new Date(1735689600000L));
        request.setEndDate(new Date(1767225600000L));

        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));
        when(userRepository.findById(42L)).thenReturn(Optional.of(manager));
        when(projectRepository.save(any(Project.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Project saved = projectService.formalizeProject(7L, request);

        assertTrue(saved.getIsFormal());
        assertNotNull(saved.getChangeTime());
        assertEquals("正式项目名称", saved.getName());
        assertEquals("签订正式合同", saved.getDescription());
        assertEquals("1", saved.getPriority());
        assertEquals("software", saved.getType());
        assertEquals(120000.0, saved.getTotalBudget());
        assertEquals(manager, saved.getManager());
        verify(projectRepository).findByIdForUpdate(7L);
    }

    @Test
    void formalizeAllowsBudgetToRemainEmptyForLaterBackfill() {
        Project project = temporaryProject();
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));
        when(projectRepository.save(any(Project.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Project saved = projectService.formalizeProject(7L, null);

        assertTrue(saved.getIsFormal());
        assertNotNull(saved.getChangeTime());
        assertNull(saved.getTotalBudget());
    }

    @Test
    void formalizeRejectsAlreadyFormalProject() {
        Project project = temporaryProject();
        project.setIsFormal(true);
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));

        assertThrows(IllegalStateException.class,
                () -> projectService.formalizeProject(7L, new ProjectFormalizeRequestDTO()));

        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void formalizeRejectsClosedProject() {
        Project project = temporaryProject();
        project.setStatus(ProjectStatus.CLOSED);
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));

        assertThrows(IllegalStateException.class,
                () -> projectService.formalizeProject(7L, new ProjectFormalizeRequestDTO()));

        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void formalizeRejectsCancelledProject() {
        Project project = temporaryProject();
        project.setStatus(ProjectStatus.CANCELLED);
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));

        assertThrows(IllegalStateException.class,
                () -> projectService.formalizeProject(7L, new ProjectFormalizeRequestDTO()));

        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void formalizeRejectsNegativeTotalBudget() {
        Project project = temporaryProject();
        ProjectFormalizeRequestDTO request = new ProjectFormalizeRequestDTO();
        request.setTotalBudget(-1.0);
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));

        assertThrows(IllegalArgumentException.class, () -> projectService.formalizeProject(7L, request));

        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void formalizeRejectsStartDateAfterEndDate() {
        Project project = temporaryProject();
        ProjectFormalizeRequestDTO request = new ProjectFormalizeRequestDTO();
        request.setStartDate(new Date(1767225600000L));
        request.setEndDate(new Date(1735689600000L));
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));

        assertThrows(IllegalArgumentException.class, () -> projectService.formalizeProject(7L, request));

        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void formalizeRejectsLegacyProjectWithoutEffectiveDates() {
        Project project = temporaryProject();
        project.setStartDate(null);
        project.setEndDate(null);
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));

        assertThrows(IllegalArgumentException.class,
                () -> projectService.formalizeProject(7L, new ProjectFormalizeRequestDTO()));

        verify(projectRepository, never()).save(any(Project.class));
    }

    private Project temporaryProject() {
        Project project = new Project();
        project.setId(7L);
        project.setName("临时项目");
        project.setStatus(ProjectStatus.IN_PROGRESS);
        project.setIsFormal(false);
        project.setStartDate(new Date(1735689600000L));
        project.setEndDate(new Date(1767225600000L));
        return project;
    }
}

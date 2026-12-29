package com.example.simpleoa.service;

import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ProjectStatus;
import com.example.simpleoa.model.User;
import com.example.simpleoa.model.Task;
import com.example.simpleoa.repository.ProjectContractRepository;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.repository.UserRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Date;
import java.util.Optional;

class ProjectServiceSecurityTest {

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
    void createProjectRejectsPresetIdSoCreateCannotOverwriteExistingProject() {
        Project project = new Project();
        project.setId(7L);

        assertThrows(IllegalArgumentException.class, () -> projectService.createProject(project));

        verifyNoInteractions(projectRepository);
    }


    @Test
    void createProjectRejectsExistingTaskReferences() {
        Project project = new Project();
        Task existingTask = new Task();
        existingTask.setId(99L);
        project.getTasks().add(existingTask);

        assertThrows(IllegalArgumentException.class, () -> projectService.createProject(project));

        verifyNoInteractions(projectRepository);
    }

    @Test
    void updateProjectKeepsExistingTasksInsteadOfTrustingRequestPayload() {
        Task existingTask = new Task();
        existingTask.setId(11L);
        Task foreignTask = new Task();
        foreignTask.setId(99L);

        Project existingProject = new Project();
        existingProject.setId(7L);
        existingProject.getTasks().add(existingTask);

        Project updateRequest = new Project();
        updateRequest.setId(7L);
        updateRequest.getTasks().add(foreignTask);

        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(existingProject));
        when(projectRepository.save(any(Project.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Project saved = projectService.updateProject(updateRequest);

        assertEquals(1, saved.getTasks().size());
        assertTrue(saved.getTasks().stream().anyMatch(task -> task.getId().equals(11L)));
        assertTrue(saved.getTasks().stream().noneMatch(task -> task.getId().equals(99L)));
    }

    @Test
    void createProjectNormalizesServerControlledFormalLifecycleFields() {
        Project project = new Project();
        project.setIsFormal(true);
        project.setChangeTime(new Date());
        when(projectRepository.save(any(Project.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Project saved = projectService.createProject(project);

        assertEquals(false, saved.getIsFormal());
        assertNull(saved.getChangeTime());
    }

    @Test
    void updateProjectPreservesFormalLifecycleAndBudgetFields() {
        Date changeTime = new Date();
        Project existingProject = new Project();
        existingProject.setId(7L);
        existingProject.setIsFormal(true);
        existingProject.setChangeTime(changeTime);
        existingProject.setTotalBudget(120000.0);

        Project updateRequest = new Project();
        updateRequest.setId(7L);

        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(existingProject));
        when(projectRepository.save(any(Project.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Project saved = projectService.updateProject(updateRequest);

        assertEquals(true, saved.getIsFormal());
        assertEquals(changeTime, saved.getChangeTime());
        assertEquals(120000.0, saved.getTotalBudget());
    }

    @Test
    void updateProjectAllowsExplicitTotalBudgetBackfill() {
        Project existingProject = new Project();
        existingProject.setId(7L);
        existingProject.setIsFormal(true);
        existingProject.setTotalBudget(null);

        Project updateRequest = new Project();
        updateRequest.setId(7L);
        updateRequest.setTotalBudget(88000.0);

        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(existingProject));
        when(projectRepository.save(any(Project.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Project saved = projectService.updateProject(updateRequest);

        assertEquals(88000.0, saved.getTotalBudget());
    }

    @Test
    void updateProjectRejectsNegativeTotalBudget() {
        Project existingProject = new Project();
        existingProject.setId(7L);

        Project updateRequest = new Project();
        updateRequest.setId(7L);
        updateRequest.setTotalBudget(-1.0);

        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(existingProject));

        assertThrows(IllegalArgumentException.class, () -> projectService.updateProject(updateRequest));

        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void updateStatusRejectsLeavingCompletedTerminalState() {
        Project project = new Project();
        project.setId(7L);
        project.setStatus(ProjectStatus.COMPLETED);
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));

        assertThrows(RuntimeException.class, () -> projectService.updateStatus(7L, "IN_PROGRESS"));

        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void updateStatusRejectsLeavingClosedTerminalState() {
        Project project = new Project();
        project.setId(7L);
        project.setStatus(ProjectStatus.CLOSED);
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));

        assertThrows(RuntimeException.class, () -> projectService.updateStatus(7L, "IN_PROGRESS"));

        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void updateProjectRejectsMemberChangesAfterNormalCompletion() {
        User oldMember = new User();
        oldMember.setId(1L);
        User newMember = new User();
        newMember.setId(2L);

        Project existingProject = new Project();
        existingProject.setId(7L);
        existingProject.setStatus(ProjectStatus.COMPLETED);
        existingProject.getMembers().add(oldMember);

        Project updateRequest = new Project();
        updateRequest.setId(7L);
        updateRequest.setStatus(ProjectStatus.COMPLETED);
        updateRequest.getMembers().add(newMember);

        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(existingProject));
        when(userRepository.findById(2L)).thenReturn(Optional.of(newMember));

        assertThrows(RuntimeException.class, () -> projectService.updateProject(updateRequest));

        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void updateProjectRejectsMemberChangesInSameRequestThatCompletesProject() {
        User oldMember = new User();
        oldMember.setId(1L);
        User newMember = new User();
        newMember.setId(2L);

        Project existingProject = new Project();
        existingProject.setId(7L);
        existingProject.setStatus(ProjectStatus.IN_PROGRESS);
        existingProject.getMembers().add(oldMember);

        Project updateRequest = new Project();
        updateRequest.setId(7L);
        updateRequest.setStatus(ProjectStatus.COMPLETED);
        updateRequest.getMembers().add(newMember);

        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(existingProject));
        when(userRepository.findById(2L)).thenReturn(Optional.of(newMember));

        assertThrows(RuntimeException.class, () -> projectService.updateProject(updateRequest));

        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void addMemberRejectsCompletedProject() {
        Project project = new Project();
        project.setId(7L);
        project.setStatus(ProjectStatus.COMPLETED);
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));

        assertThrows(RuntimeException.class, () -> projectService.addMember(7L, 2L));

        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void removeMemberRejectsCompletedProject() {
        Project project = new Project();
        project.setId(7L);
        project.setStatus(ProjectStatus.COMPLETED);
        when(projectRepository.findByIdForUpdate(7L)).thenReturn(Optional.of(project));

        assertThrows(RuntimeException.class, () -> projectService.removeMember(7L, 2L));

        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void updateTaskRejectsTaskThatDoesNotBelongToProject() {
        Project project = new Project();
        project.setId(7L);
        Task foreignTask = new Task();
        foreignTask.setId(99L);

        when(projectRepository.findById(7L)).thenReturn(Optional.of(project));

        assertThrows(RuntimeException.class, () -> projectService.updateTask(7L, foreignTask));
        verify(projectRepository, never()).save(any(Project.class));
    }

    @Test
    void addTaskIgnoresPresetIdAndAttachesTaskToTargetProject() {
        Project project = new Project();
        project.setId(7L);
        Task task = new Task();
        task.setId(99L);

        when(projectRepository.findById(7L)).thenReturn(Optional.of(project));
        when(projectRepository.save(any(Project.class))).thenAnswer(invocation -> invocation.getArgument(0));

        projectService.addTask(7L, task);

        assertNull(task.getId());
        assertEquals(project, task.getProject());
        verify(projectRepository).save(project);
    }

}

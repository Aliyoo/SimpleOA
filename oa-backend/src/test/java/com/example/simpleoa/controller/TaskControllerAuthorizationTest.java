package com.example.simpleoa.controller;

import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.Task;
import com.example.simpleoa.model.User;
import com.example.simpleoa.service.ProjectPermissionEvaluator;
import com.example.simpleoa.service.ProjectService;
import com.example.simpleoa.service.TaskService;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TaskControllerAuthorizationTest {

    private final TaskService taskService = mock(TaskService.class);
    private final ProjectService projectService = mock(ProjectService.class);
    private final TaskController taskController = new TaskController(
            taskService,
            projectService,
            new ProjectPermissionEvaluator()
    );

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void assignedManagerCanCreateTaskInManagedProject() {
        User manager = user(42L);
        Project project = projectManagedBy(manager);
        Task task = taskInProject(7L);
        authenticate(manager);
        when(projectService.getProjectById(7L)).thenReturn(project);

        taskController.createTask(task);

        verify(taskService).createTask(task);
    }

    @Test
    void unrelatedEmployeeCannotCreateTaskInProject() {
        User employee = user(99L);
        Project project = projectManagedBy(user(42L));
        Task task = taskInProject(7L);
        authenticate(employee);
        when(projectService.getProjectById(7L)).thenReturn(project);

        assertThrows(AccessDeniedException.class, () -> taskController.createTask(task));

        verify(taskService, never()).createTask(any(Task.class));
    }

    @Test
    void unrelatedEmployeeCannotUpdateTaskInProject() {
        User employee = user(99L);
        Project project = projectManagedBy(user(42L));
        Task existingTask = existingTaskInProject(11L, project);
        Task updateRequest = existingTaskInProject(11L, project);
        authenticate(employee);
        when(taskService.getTaskById(11L)).thenReturn(existingTask);

        assertThrows(AccessDeniedException.class, () -> taskController.updateTask(updateRequest));

        verify(taskService, never()).updateTask(any(Task.class));
    }

    @Test
    void managerCannotMoveTaskToUnmanagedProject() {
        User manager = user(42L);
        Project managedProject = projectManagedBy(manager);
        managedProject.setId(7L);
        Project otherProject = projectManagedBy(user(77L));
        otherProject.setId(8L);
        Task existingTask = existingTaskInProject(11L, managedProject);
        Task updateRequest = existingTaskInProject(11L, otherProject);
        authenticate(manager);
        when(taskService.getTaskById(11L)).thenReturn(existingTask);
        when(projectService.getProjectById(8L)).thenReturn(otherProject);

        assertThrows(AccessDeniedException.class, () -> taskController.updateTask(updateRequest));

        verify(taskService, never()).updateTask(any(Task.class));
    }

    @Test
    void unrelatedEmployeeCannotDeleteTaskInProject() {
        User employee = user(99L);
        Project project = projectManagedBy(user(42L));
        Task existingTask = existingTaskInProject(11L, project);
        authenticate(employee);
        when(taskService.getTaskById(11L)).thenReturn(existingTask);

        assertThrows(AccessDeniedException.class, () -> taskController.deleteTask(Map.of("id", 11L)));

        verify(taskService, never()).deleteTask(11L);
    }

    @Test
    void createTaskWithoutProjectIsRejectedAsInvalidInput() {
        authenticate(user(42L));

        assertThrows(IllegalArgumentException.class, () -> taskController.createTask(new Task()));

        verify(taskService, never()).createTask(any(Task.class));
    }

    @Test
    void createTaskWithMissingProjectIsRejectedAsMissingEntity() {
        Task task = taskInProject(7L);
        authenticate(user(42L));
        when(projectService.getProjectById(7L)).thenReturn(null);

        assertThrows(EntityNotFoundException.class, () -> taskController.createTask(task));

        verify(taskService, never()).createTask(any(Task.class));
    }

    @Test
    void updateTaskWithoutIdIsRejectedAsInvalidInput() {
        authenticate(user(42L));

        assertThrows(IllegalArgumentException.class, () -> taskController.updateTask(new Task()));

        verify(taskService, never()).updateTask(any(Task.class));
    }

    @Test
    void presetTaskIdRejectionReturnsBadRequest() {
        User manager = user(42L);
        Project project = projectManagedBy(manager);
        Task task = taskInProject(7L);
        task.setId(99L);
        authenticate(manager);
        when(projectService.getProjectById(7L)).thenReturn(project);
        when(taskService.createTask(task)).thenThrow(new IllegalArgumentException("创建任务时不能指定任务ID"));

        var response = taskController.createTask(task);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    private User user(Long id) {
        User user = new User();
        user.setId(id);
        user.setRoles(List.of());
        return user;
    }

    private Project projectManagedBy(User manager) {
        Project project = new Project();
        project.setId(7L);
        project.setManager(manager);
        return project;
    }

    private Task taskInProject(Long projectId) {
        Project reference = new Project();
        reference.setId(projectId);
        Task task = new Task();
        task.setProject(reference);
        return task;
    }

    private Task existingTaskInProject(Long taskId, Project project) {
        Task task = new Task();
        task.setId(taskId);
        task.setProject(project);
        return task;
    }

    private void authenticate(User user) {
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}

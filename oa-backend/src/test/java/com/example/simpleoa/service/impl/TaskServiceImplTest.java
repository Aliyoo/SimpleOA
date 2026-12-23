package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.Task;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.repository.TaskRepository;
import com.example.simpleoa.repository.UserRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class TaskServiceImplTest {

    private final TaskRepository taskRepository = mock(TaskRepository.class);
    private final ProjectRepository projectRepository = mock(ProjectRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final TaskServiceImpl taskService = new TaskServiceImpl(taskRepository, projectRepository, userRepository);

    @Test
    void createTaskRejectsPresetTaskId() {
        Task task = validTask();
        task.setId(99L);

        assertThrows(IllegalArgumentException.class, () -> taskService.createTask(task));

        verifyNoInteractions(taskRepository, projectRepository, userRepository);
    }

    @Test
    void createTaskRejectsBlankName() {
        Task task = validTask();
        task.setName("   ");

        assertThrows(IllegalArgumentException.class, () -> taskService.createTask(task));

        verifyNoInteractions(taskRepository, projectRepository, userRepository);
    }

    @Test
    void createTaskRejectsNameLongerThanDatabaseColumn() {
        Task task = validTask();
        task.setName("a" + "😀".repeat(255));

        assertThrows(IllegalArgumentException.class, () -> taskService.createTask(task));

        verifyNoInteractions(taskRepository, projectRepository, userRepository);
    }

    @Test
    void createTaskRejectsDueDateBeforeStartDate() {
        Task task = validTask();
        task.setStartDate(LocalDate.of(2026, 2, 10));
        task.setDueDate(LocalDate.of(2026, 2, 9));

        assertThrows(IllegalArgumentException.class, () -> taskService.createTask(task));

        verifyNoInteractions(taskRepository, projectRepository, userRepository);
    }

    @Test
    void createTaskRejectsDescriptionLongerThanDatabaseColumn() {
        Task task = validTask();
        task.setDescription("a" + "😀".repeat(255));

        assertThrows(IllegalArgumentException.class, () -> taskService.createTask(task));

        verifyNoInteractions(taskRepository, projectRepository, userRepository);
    }

    @Test
    void createTaskAcceptsSupplementaryCharactersWithinDatabaseCharacterLimit() {
        Task task = validTask();
        task.setDescription("😀".repeat(255));
        Project project = task.getProject();
        when(projectRepository.findById(7L)).thenReturn(Optional.of(project));
        when(taskRepository.save(task)).thenReturn(task);

        Task saved = taskService.createTask(task);

        assertEquals(task, saved);
        verify(taskRepository).save(task);
    }

    @Test
    void createTaskRejectsMissingAssignee() {
        Task task = validTask();
        User assignee = new User();
        assignee.setId(42L);
        task.setAssignee(assignee);
        Project project = new Project();
        project.setId(7L);
        when(projectRepository.findById(7L)).thenReturn(Optional.of(project));
        when(userRepository.findById(42L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> taskService.createTask(task));
    }

    @Test
    void updateTaskKeepsExistingProjectWhenRequestOmitsProject() {
        Task existing = validTask();
        existing.setId(11L);
        Task request = new Task();
        request.setId(11L);
        request.setName("updated");
        when(taskRepository.findById(11L)).thenReturn(Optional.of(existing));
        when(projectRepository.findById(7L)).thenReturn(Optional.of(existing.getProject()));

        taskService.updateTask(request);

        assertEquals("updated", existing.getName());
        verify(projectRepository).findById(7L);
        verify(taskRepository).save(existing);
    }

    private Task validTask() {
        Project project = new Project();
        project.setId(7L);
        Task task = new Task();
        task.setName("task");
        task.setProject(project);
        return task;
    }
}

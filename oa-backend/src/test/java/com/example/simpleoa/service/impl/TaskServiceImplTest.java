package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.Task;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.repository.TaskRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class TaskServiceImplTest {

    private final TaskRepository taskRepository = mock(TaskRepository.class);
    private final ProjectRepository projectRepository = mock(ProjectRepository.class);
    private final TaskServiceImpl taskService = new TaskServiceImpl(taskRepository, projectRepository);

    @Test
    void createTaskRejectsPresetTaskId() {
        Task task = new Task();
        task.setId(99L);

        assertThrows(IllegalArgumentException.class, () -> taskService.createTask(task));

        verifyNoInteractions(taskRepository, projectRepository);
    }
}

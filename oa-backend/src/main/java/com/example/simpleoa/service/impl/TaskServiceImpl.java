package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.Task;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.repository.TaskRepository;
import com.example.simpleoa.repository.UserRepository;
import com.example.simpleoa.service.TaskService;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TaskServiceImpl implements TaskService {
    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;

    @Autowired
    public TaskServiceImpl(TaskRepository taskRepository,
                           ProjectRepository projectRepository,
                           UserRepository userRepository) {
        this.taskRepository = taskRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public Task createTask(Task task) {
        validateTask(task);
        if (task.getId() != null) {
            throw new IllegalArgumentException("创建任务时不能指定任务ID");
        }
        if (task.getProject() != null && task.getProject().getId() != null) {
            Project project = projectRepository.findById(task.getProject().getId())
                    .orElseThrow(() -> new EntityNotFoundException("Project not found"));
            task.setProject(project);
        }
        resolveAssignee(task);
        return taskRepository.save(task);
    }

    @Override
    @Transactional
    public Task updateTask(Task task) {
        if (task == null) {
            throw new IllegalArgumentException("任务不能为空");
        }
        if (task.getId() == null) {
            throw new IllegalArgumentException("Task id is required for update");
        }
        Task existing = taskRepository.findById(task.getId())
                .orElseThrow(() -> new EntityNotFoundException("Task not found"));
        if (task.getProject() == null || task.getProject().getId() == null) {
            task.setProject(existing.getProject());
        }
        validateTask(task);
        resolveAssignee(task);
        // 只更新部分字段
        existing.setName(task.getName());
        existing.setDescription(task.getDescription());
        existing.setStatus(task.getStatus());
        existing.setPriority(task.getPriority());
        existing.setStartDate(task.getStartDate());
        existing.setDueDate(task.getDueDate());
        existing.setCompletedDate(task.getCompletedDate());
        existing.setAssignee(task.getAssignee());
        // 项目变更
        if (task.getProject() != null && task.getProject().getId() != null) {
            Project project = projectRepository.findById(task.getProject().getId())
                    .orElseThrow(() -> new EntityNotFoundException("Project not found"));
            existing.setProject(project);
        }
        return taskRepository.save(existing);
    }

    @Override
    @Transactional
    public void deleteTask(Long id) {
        if (!taskRepository.existsById(id)) {
            throw new EntityNotFoundException("Task not found");
        }
        taskRepository.deleteById(id);
    }

    private void validateTask(Task task) {
        if (task == null) {
            throw new IllegalArgumentException("任务不能为空");
        }
        if (task.getName() == null || task.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("任务名称不能为空");
        }
        task.setName(task.getName().trim());
        if (task.getName().codePointCount(0, task.getName().length()) > 255) {
            throw new IllegalArgumentException("任务名称不能超过255个字符");
        }
        if (task.getProject() == null || task.getProject().getId() == null) {
            throw new IllegalArgumentException("任务必须关联项目");
        }
        if (task.getDescription() != null
                && task.getDescription().codePointCount(0, task.getDescription().length()) > 255) {
            throw new IllegalArgumentException("任务描述不能超过255个字符");
        }
        if (task.getStartDate() != null && task.getDueDate() != null
                && task.getDueDate().isBefore(task.getStartDate())) {
            throw new IllegalArgumentException("任务截止日期不能早于开始日期");
        }
    }

    private void resolveAssignee(Task task) {
        if (task.getAssignee() == null || task.getAssignee().getId() == null) {
            task.setAssignee(null);
            return;
        }
        userRepository.findById(task.getAssignee().getId())
                .ifPresentOrElse(task::setAssignee, () -> {
                    throw new IllegalArgumentException("任务负责人不存在");
                });
    }

    @Override
    public Task getTaskById(Long id) {
        return taskRepository.findById(id).orElse(null);
    }

    @Override
    public List<Task> getAllTasks() {
        return taskRepository.findAll();
    }

    @Override
    public List<Task> getTasksByProjectId(Long projectId) {
        return taskRepository.findByProjectId(projectId);
    }
} 
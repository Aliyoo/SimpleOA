package com.example.simpleoa.controller;

import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.Task;
import com.example.simpleoa.model.User;
import com.example.simpleoa.service.ProjectPermissionEvaluator;
import com.example.simpleoa.service.ProjectService;
import com.example.simpleoa.service.TaskService;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {
    private final TaskService taskService;
    private final ProjectService projectService;
    private final ProjectPermissionEvaluator projectPermissionEvaluator;

    @Autowired
    public TaskController(TaskService taskService,
                          ProjectService projectService,
                          ProjectPermissionEvaluator projectPermissionEvaluator) {
        this.taskService = taskService;
        this.projectService = projectService;
        this.projectPermissionEvaluator = projectPermissionEvaluator;
    }

    // 新增任务
    @PostMapping
    public ResponseEntity<?> createTask(@RequestBody Task task) {
        requireProjectManagement(resolveRequestedProject(task));
        try {
            Task saved = taskService.createTask(task);
            return ResponseEntity.ok(saved);
        } catch (IllegalArgumentException | EntityNotFoundException e) {
            return badRequest("Failed to create task", e);
        } catch (Exception e) {
            return internalError("Failed to create task", e);
        }
    }

    // 修改任务
    @PostMapping("/update")
    public ResponseEntity<?> updateTask(@RequestBody Task task) {
        Task existingTask = requireExistingTask(task == null ? null : task.getId());
        requireProjectManagement(existingTask.getProject());
        requireTargetProjectManagementIfChanged(existingTask, task);
        try {
            Task updated = taskService.updateTask(task);
            return ResponseEntity.ok(updated);
        } catch (IllegalArgumentException | EntityNotFoundException e) {
            return badRequest("Failed to update task", e);
        } catch (Exception e) {
            return internalError("Failed to update task", e);
        }
    }

    // 删除任务
    @PostMapping("/delete")
    public ResponseEntity<?> deleteTask(@RequestBody Map<String, Long> req) {
        Long id = req == null ? null : req.get("id");
        Task existingTask = requireExistingTask(id);
        requireProjectManagement(existingTask.getProject());
        try {
            taskService.deleteTask(id);
            Map<String, Boolean> successResponse = new HashMap<>();
            successResponse.put("success", true);
            return ResponseEntity.ok(successResponse);
        } catch (Exception e) {
            return internalError("Failed to delete task", e);
        }
    }

    // 查询单个任务
    @GetMapping("/{id}")
    public ResponseEntity<?> getTaskById(@PathVariable Long id) {
        Task task = taskService.getTaskById(id);
        if (task == null) {
            Map<String, String> errorResponse = new HashMap<>();
            errorResponse.put("error", "Task not found");
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(errorResponse);
        }
        return ResponseEntity.ok(task);
    }

    // 查询所有任务
    @GetMapping
    public List<Task> getAllTasks() {
        return taskService.getAllTasks();
    }

    // 查询某项目下所有任务
    @GetMapping("/project/{projectId}")
    public List<Task> getTasksByProjectId(@PathVariable Long projectId) {
        return taskService.getTasksByProjectId(projectId);
    }

    private Project resolveRequestedProject(Task task) {
        if (task == null || task.getProject() == null || task.getProject().getId() == null) {
            throw new IllegalArgumentException("任务必须关联项目");
        }
        Project project = projectService.getProjectById(task.getProject().getId());
        if (project == null) {
            throw new EntityNotFoundException("Project not found");
        }
        return project;
    }

    private Task requireExistingTask(Long taskId) {
        if (taskId == null) {
            throw new IllegalArgumentException("Task id is required");
        }
        Task existingTask = taskService.getTaskById(taskId);
        if (existingTask == null) {
            throw new EntityNotFoundException("Task not found");
        }
        return existingTask;
    }

    private void requireTargetProjectManagementIfChanged(Task existingTask, Task requestedTask) {
        if (requestedTask == null || requestedTask.getProject() == null || requestedTask.getProject().getId() == null) {
            return;
        }
        Long existingProjectId = existingTask.getProject() == null ? null : existingTask.getProject().getId();
        Long targetProjectId = requestedTask.getProject().getId();
        if (!Objects.equals(existingProjectId, targetProjectId)) {
            requireProjectManagement(projectService.getProjectById(targetProjectId));
        }
    }

    private void requireProjectManagement(Project project) {
        if (!projectPermissionEvaluator.canManageProject(getCurrentUser(), project)) {
            throw new AccessDeniedException("您没有权限管理该项目任务");
        }
    }

    private User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            throw new AccessDeniedException("无法识别当前操作者");
        }
        return user;
    }

    private ResponseEntity<Map<String, String>> badRequest(String error, Exception exception) {
        Map<String, String> errorResponse = new HashMap<>();
        errorResponse.put("error", error);
        errorResponse.put("message", exception.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
    }

    private ResponseEntity<Map<String, String>> internalError(String error, Exception exception) {
        Map<String, String> errorResponse = new HashMap<>();
        errorResponse.put("error", error);
        errorResponse.put("message", exception.getMessage());
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
    }
}

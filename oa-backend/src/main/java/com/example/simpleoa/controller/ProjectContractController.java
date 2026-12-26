package com.example.simpleoa.controller;

import com.example.simpleoa.dto.ProjectContractRequestDTO;
import com.example.simpleoa.dto.ProjectContractResponseDTO;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.User;
import com.example.simpleoa.service.ProjectContractService;
import com.example.simpleoa.service.ProjectPermissionEvaluator;
import com.example.simpleoa.service.ProjectService;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class ProjectContractController {

    private final ProjectContractService contractService;
    private final ProjectService projectService;
    private final ProjectPermissionEvaluator permissionEvaluator;

    public ProjectContractController(ProjectContractService contractService,
                                     ProjectService projectService,
                                     ProjectPermissionEvaluator permissionEvaluator) {
        this.contractService = contractService;
        this.projectService = projectService;
        this.permissionEvaluator = permissionEvaluator;
    }

    @GetMapping("/projects/{projectId}/contracts")
    public List<ProjectContractResponseDTO> getContractsByProject(@PathVariable Long projectId) {
        Project project = requireProject(projectId);
        requireFinancialRead(project);
        return contractService.getContractsByProject(projectId);
    }

    @PostMapping("/projects/{projectId}/contracts")
    public ProjectContractResponseDTO createContract(@PathVariable Long projectId,
                                                     @RequestBody ProjectContractRequestDTO request) {
        requireFinancialWrite();
        return contractService.createContract(projectId, request, getCurrentUser());
    }

    @GetMapping("/contracts/{id}")
    public ProjectContractResponseDTO getContractById(@PathVariable Long id) {
        ProjectContractResponseDTO contract = contractService.getContractById(id);
        Project project = requireProject(contract.getProjectId());
        if (!permissionEvaluator.canViewProjectFinancials(getCurrentUser(), project)) {
            throw new EntityNotFoundException("Project contract not found");
        }
        return contract;
    }

    @PutMapping("/contracts/{id}")
    public ProjectContractResponseDTO updateContract(@PathVariable Long id,
                                                     @RequestBody ProjectContractRequestDTO request) {
        requireFinancialWrite();
        return contractService.updateContract(id, request);
    }

    private Project requireProject(Long projectId) {
        Project project = projectService.getProjectById(projectId);
        if (project == null) {
            throw new EntityNotFoundException("Project not found");
        }
        return project;
    }

    private void requireFinancialRead(Project project) {
        if (!permissionEvaluator.canViewProjectFinancials(getCurrentUser(), project)) {
            throw new AccessDeniedException("您没有权限查看该项目合同");
        }
    }

    private void requireFinancialWrite() {
        if (!permissionEvaluator.canManageProjectFinancials(getCurrentUser())) {
            throw new AccessDeniedException("您没有权限维护项目合同");
        }
    }

    private User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            throw new AccessDeniedException("无法识别当前操作者");
        }
        return user;
    }
}

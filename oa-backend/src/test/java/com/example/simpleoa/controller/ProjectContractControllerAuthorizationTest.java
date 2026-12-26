package com.example.simpleoa.controller;

import com.example.simpleoa.dto.ProjectContractRequestDTO;
import com.example.simpleoa.dto.ProjectContractResponseDTO;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.service.ProjectContractService;
import com.example.simpleoa.service.ProjectPermissionEvaluator;
import com.example.simpleoa.service.ProjectService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import jakarta.persistence.EntityNotFoundException;
import java.util.Arrays;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProjectContractControllerAuthorizationTest {

    private final ProjectContractService contractService = mock(ProjectContractService.class);
    private final ProjectService projectService = mock(ProjectService.class);
    private final ProjectContractController controller = new ProjectContractController(
            contractService,
            projectService,
            new ProjectPermissionEvaluator()
    );

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void financeCanCreateContract() {
        User finance = user(10L, "ROLE_FINANCE");
        authenticate(finance);

        controller.createContract(7L, new ProjectContractRequestDTO());

        verify(contractService).createContract(eq(7L), any(ProjectContractRequestDTO.class), eq(finance));
    }

    @Test
    void projectManagerCannotCreateContractEvenForOwnProject() {
        User manager = user(42L);
        authenticate(manager);

        assertThrows(AccessDeniedException.class,
                () -> controller.createContract(7L, new ProjectContractRequestDTO()));

        verify(contractService, never()).createContract(any(), any(), any());
    }

    @Test
    void assignedProjectManagerCanReadProjectContracts() {
        User manager = user(42L);
        Project project = projectManagedBy(manager);
        authenticate(manager);
        when(projectService.getProjectById(7L)).thenReturn(project);

        controller.getContractsByProject(7L);

        verify(contractService).getContractsByProject(7L);
    }

    @Test
    void projectMemberWithoutManagerRelationshipCannotReadProjectContracts() {
        User manager = user(42L);
        User member = user(99L);
        Project project = projectManagedBy(manager);
        project.setMembers(Set.of(member));
        authenticate(member);
        when(projectService.getProjectById(7L)).thenReturn(project);

        assertThrows(AccessDeniedException.class, () -> controller.getContractsByProject(7L));

        verify(contractService, never()).getContractsByProject(any());
    }

    @Test
    void unrelatedProjectManagerCannotReadOtherProjectContracts() {
        User manager = user(42L);
        User otherManager = user(99L);
        Project project = projectManagedBy(manager);
        authenticate(otherManager);
        when(projectService.getProjectById(7L)).thenReturn(project);

        assertThrows(AccessDeniedException.class, () -> controller.getContractsByProject(7L));

        verify(contractService, never()).getContractsByProject(any());
    }

    @Test
    void financeCanReadAnyProjectContracts() {
        User finance = user(10L, "ROLE_FINANCE");
        Project project = projectManagedBy(user(42L));
        authenticate(finance);
        when(projectService.getProjectById(7L)).thenReturn(project);

        controller.getContractsByProject(7L);

        verify(contractService).getContractsByProject(7L);
    }

    @Test
    void contractDetailUsesOwningProjectForReadPermission() {
        User manager = user(42L);
        Project project = projectManagedBy(manager);
        ProjectContractResponseDTO contract = new ProjectContractResponseDTO();
        contract.setId(11L);
        contract.setProjectId(project.getId());
        authenticate(manager);
        when(contractService.getContractById(11L)).thenReturn(contract);
        when(projectService.getProjectById(7L)).thenReturn(project);

        controller.getContractById(11L);

        verify(contractService).getContractById(11L);
    }

    @Test
    void unauthorizedContractDetailUsesSameNotFoundAsMissingContract() {
        User manager = user(42L);
        User member = user(99L);
        Project project = projectManagedBy(manager);
        ProjectContractResponseDTO contract = new ProjectContractResponseDTO();
        contract.setId(11L);
        contract.setProjectId(project.getId());
        authenticate(member);
        when(contractService.getContractById(11L)).thenReturn(contract);
        when(contractService.getContractById(12L)).thenThrow(new EntityNotFoundException("Project contract not found"));
        when(projectService.getProjectById(7L)).thenReturn(project);

        EntityNotFoundException missing = assertThrows(EntityNotFoundException.class,
                () -> controller.getContractById(12L));
        EntityNotFoundException denied = assertThrows(EntityNotFoundException.class,
                () -> controller.getContractById(11L));

        assertEquals(missing.getMessage(), denied.getMessage());
    }

    @Test
    void adminCanUpdateContract() {
        User admin = user(1L, "ROLE_ADMIN");
        authenticate(admin);

        controller.updateContract(11L, new ProjectContractRequestDTO());

        verify(contractService).updateContract(eq(11L), any(ProjectContractRequestDTO.class));
    }

    private Project projectManagedBy(User manager) {
        Project project = new Project();
        project.setId(7L);
        project.setManager(manager);
        return project;
    }

    private User user(Long id, String... roleNames) {
        User user = new User();
        user.setId(id);
        user.setRoles(Arrays.stream(roleNames).map(name -> {
            Role role = new Role();
            role.setName(name);
            return role;
        }).toList());
        return user;
    }

    private void authenticate(User user) {
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}

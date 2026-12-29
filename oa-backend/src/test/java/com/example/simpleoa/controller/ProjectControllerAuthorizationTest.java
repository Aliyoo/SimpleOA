package com.example.simpleoa.controller;

import com.example.simpleoa.dto.ProjectFormalizeRequestDTO;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.service.BudgetService;
import com.example.simpleoa.service.ProjectMemberHistoryService;
import com.example.simpleoa.service.ProjectPermissionEvaluator;
import com.example.simpleoa.service.ProjectService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProjectControllerAuthorizationTest {

    private final ProjectService projectService = mock(ProjectService.class);
    private final BudgetService budgetService = mock(BudgetService.class);
    private final ProjectMemberHistoryService memberHistoryService = mock(ProjectMemberHistoryService.class);
    private final ProjectController projectController = new ProjectController(
            projectService,
            budgetService,
            memberHistoryService,
            new ProjectPermissionEvaluator()
    );

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void assignedManagerCanUpdateProjectWithoutGlobalManagementRole() {
        User manager = user(42L);
        Project existingProject = new Project();
        existingProject.setId(7L);
        existingProject.setManager(manager);
        authenticate(manager);
        when(projectService.getProjectById(7L)).thenReturn(existingProject);

        projectController.updateProject(7L, new Project());

        verify(projectService).updateProject(any(Project.class));
    }

    @Test
    void unrelatedEmployeeCannotUpdateProject() {
        User manager = user(42L);
        User employee = user(99L);
        Project existingProject = new Project();
        existingProject.setId(7L);
        existingProject.setManager(manager);
        authenticate(employee);
        when(projectService.getProjectById(7L)).thenReturn(existingProject);

        assertThrows(AccessDeniedException.class, () -> projectController.updateProject(7L, new Project()));

        verify(projectService, never()).updateProject(any(Project.class));
    }


    @Test
    void assignedManagerCanFormalizeProject() {
        User manager = user(42L);
        Project existingProject = new Project();
        existingProject.setId(7L);
        existingProject.setManager(manager);
        authenticate(manager);
        when(projectService.getProjectById(7L)).thenReturn(existingProject);

        projectController.formalizeProject(7L, new ProjectFormalizeRequestDTO());

        verify(projectService).formalizeProject(org.mockito.ArgumentMatchers.eq(7L), any(ProjectFormalizeRequestDTO.class));
    }

    @Test
    void unrelatedEmployeeCannotFormalizeProject() {
        User manager = user(42L);
        User employee = user(99L);
        Project existingProject = new Project();
        existingProject.setId(7L);
        existingProject.setManager(manager);
        authenticate(employee);
        when(projectService.getProjectById(7L)).thenReturn(existingProject);

        assertThrows(AccessDeniedException.class,
                () -> projectController.formalizeProject(7L, new ProjectFormalizeRequestDTO()));

        verify(projectService, never()).formalizeProject(any(Long.class), any(ProjectFormalizeRequestDTO.class));
    }

    @Test
    void evaluatorTreatsUnprefixedAdminRoleAsAdministrator() {
        Role adminRole = new Role();
        adminRole.setName("ADMIN");
        User admin = user(1L);
        admin.setRoles(List.of(adminRole));
        Project project = new Project();
        project.setManager(user(42L));

        assertTrue(new ProjectPermissionEvaluator().canManageProject(admin, project));
    }

    @Test
    void evaluatorAllowsUppercaseManagerRoleToCreateProjects() {
        Role managerRole = new Role();
        managerRole.setName("ROLE_MANAGER");
        User manager = user(42L);
        manager.setRoles(List.of(managerRole));

        assertTrue(new ProjectPermissionEvaluator().canCreateProject(manager));
    }


    @Test
    void financeCanViewBudgetButCannotManageProjectStructure() {
        Role financeRole = new Role();
        financeRole.setName("ROLE_FINANCE");
        User finance = user(2L);
        finance.setRoles(List.of(financeRole));
        Project project = new Project();
        project.setManager(user(42L));

        ProjectPermissionEvaluator evaluator = new ProjectPermissionEvaluator();
        assertFalse(evaluator.canManageProject(finance, project));
        assertTrue(evaluator.canManageBudget(finance, project));
    }


    @Test
    void customRoleWithManagerInNameDoesNotImplicitlyCreateProjects() {
        Role customRole = new Role();
        customRole.setName("ASSISTANT_MANAGER");
        User user = user(3L);
        user.setRoles(List.of(customRole));

        assertFalse(new ProjectPermissionEvaluator().canCreateProject(user));
    }

    @Test
    void addAndRemoveMemberPassCurrentOperatorId() {
        User manager = user(42L);
        Project existingProject = new Project();
        existingProject.setId(7L);
        existingProject.setManager(manager);
        authenticate(manager);
        when(projectService.getProjectById(7L)).thenReturn(existingProject);

        projectController.addMember(7L, 88L);
        projectController.removeMember(7L, 88L);

        verify(projectService).addMember(7L, 88L, 42L);
        verify(projectService).removeMember(7L, 88L, 42L);
    }

    @Test
    void unrelatedEmployeeCannotViewProjectExpenses() {
        User manager = user(42L);
        User employee = user(99L);
        Project existingProject = new Project();
        existingProject.setId(7L);
        existingProject.setManager(manager);
        authenticate(employee);
        when(projectService.getProjectById(7L)).thenReturn(existingProject);

        assertThrows(AccessDeniedException.class, () -> projectController.getExpensesByProject(7L));

        verify(budgetService, never()).getBudgetExpensesByProject(any(Long.class));
    }

    @Test
    void managerAndFinanceCanViewProjectExpenses() {
        User manager = user(42L);
        Role financeRole = new Role();
        financeRole.setName("ROLE_FINANCE");
        User finance = user(2L);
        finance.setRoles(List.of(financeRole));
        Project existingProject = new Project();
        existingProject.setId(7L);
        existingProject.setManager(manager);
        when(projectService.getProjectById(7L)).thenReturn(existingProject);
        when(budgetService.getBudgetExpensesByProject(7L)).thenReturn(List.of());

        authenticate(manager);
        projectController.getExpensesByProject(7L);

        authenticate(finance);
        projectController.getExpensesByProject(7L);

        verify(budgetService, org.mockito.Mockito.times(2)).getBudgetExpensesByProject(7L);
    }

    private User user(Long id) {
        User user = new User();
        user.setId(id);
        user.setRoles(List.of());
        return user;
    }

    private void authenticate(User user) {
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}

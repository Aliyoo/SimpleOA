package com.example.simpleoa.controller;

import com.example.simpleoa.dto.BudgetExpenseRequestDTO;
import com.example.simpleoa.model.Budget;
import com.example.simpleoa.model.BudgetAlert;
import com.example.simpleoa.model.BudgetExpense;
import com.example.simpleoa.model.BudgetItem;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.service.BudgetService;
import com.example.simpleoa.service.ProjectService;
import com.example.simpleoa.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BudgetControllerAuthorizationTest {

    private final BudgetService budgetService = mock(BudgetService.class);
    private final ProjectService projectService = mock(ProjectService.class);
    private final UserService userService = mock(UserService.class);
    private final BudgetController budgetController = new BudgetController(budgetService, projectService, userService);

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void debugEndpointMethodIsRemoved() {
        boolean hasDebugMethod = Arrays.stream(BudgetController.class.getDeclaredMethods())
                .map(Method::getName)
                .anyMatch("getDebugInfo"::equals);
        assertFalse(hasDebugMethod);
    }

    @Test
    void managerCannotWriteOtherProjectsBudgetItemExpenseOrAlert() {
        User otherManager = user(42L, "other-mgr", "ROLE_MANAGER");
        User ownerManager = user(77L, "owner-mgr", "ROLE_MANAGER");
        Project project = project(7L, ownerManager);
        Budget budget = budget(10L, project);
        BudgetItem item = new BudgetItem();
        item.setId(20L);
        item.setBudget(budget);
        BudgetExpense expense = new BudgetExpense();
        expense.setId(30L);
        expense.setBudget(budget);
        BudgetAlert alert = new BudgetAlert();
        alert.setId(40L);
        alert.setBudget(budget);

        when(budgetService.getBudgetById(10L)).thenReturn(budget);
        when(budgetService.getBudgetItemById(20L)).thenReturn(item);
        when(budgetService.getBudgetExpenseById(30L)).thenReturn(expense);
        when(budgetService.getBudgetAlertById(40L)).thenReturn(alert);
        when(projectService.getProjectById(7L)).thenReturn(project);
        authenticate(otherManager);

        assertThrows(AccessDeniedException.class, () -> budgetController.createBudgetItem(10L, new BudgetItem()));
        assertThrows(AccessDeniedException.class, () -> budgetController.updateBudgetItem(20L, new BudgetItem()));
        assertThrows(AccessDeniedException.class, () -> budgetController.deleteBudgetItem(20L));
        assertThrows(AccessDeniedException.class, () -> budgetController.createBudgetExpense(10L, new BudgetExpense()));
        BudgetExpenseRequestDTO expenseDto = new BudgetExpenseRequestDTO();
        expenseDto.setBudgetId(10L);
        assertThrows(AccessDeniedException.class, () -> budgetController.createBudgetExpenseWithDTO(expenseDto));
        assertThrows(AccessDeniedException.class, () -> budgetController.updateBudgetExpense(30L, expenseDto));
        assertThrows(AccessDeniedException.class, () -> budgetController.deleteBudgetExpense(30L));
        assertThrows(AccessDeniedException.class, () -> budgetController.createBudgetAlert(10L, new BudgetAlert()));
        assertThrows(AccessDeniedException.class, () -> budgetController.resolveBudgetAlert(40L, "ok", 42L));

        verify(budgetService, never()).createBudgetItem(any(BudgetItem.class));
        verify(budgetService, never()).deleteBudgetItem(20L);
        verify(budgetService, never()).deleteBudgetExpense(30L);
    }

    @Test
    void owningManagerFinanceAndAdminCanCreateBudgetItem() {
        User ownerManager = user(42L, "owner-mgr", "ROLE_MANAGER");
        User finance = user(2L, "finance", "ROLE_FINANCE");
        User admin = user(1L, "admin", "ROLE_ADMIN");
        Project project = project(7L, ownerManager);
        Budget budget = budget(10L, project);

        when(budgetService.getBudgetById(10L)).thenReturn(budget);
        when(projectService.getProjectById(7L)).thenReturn(project);

        authenticate(ownerManager);
        budgetController.createBudgetItem(10L, new BudgetItem());

        authenticate(finance);
        budgetController.createBudgetItem(10L, new BudgetItem());

        authenticate(admin);
        budgetController.createBudgetItem(10L, new BudgetItem());

        verify(budgetService, org.mockito.Mockito.times(3)).createBudgetItem(any(BudgetItem.class));
    }

    @Test
    void projectWithoutManagerDoesNotThrowNullPointerException() {
        User manager = user(42L, "mgr", "ROLE_MANAGER");
        Project projectWithoutManager = project(7L, null);
        Budget budget = budget(10L, projectWithoutManager);
        when(userService.loadUserByUsername("mgr")).thenReturn(manager);
        when(budgetService.getBudgetById(10L)).thenReturn(budget);
        when(projectService.getProjectById(7L)).thenReturn(projectWithoutManager);
        authenticate(manager);

        assertThrows(AccessDeniedException.class, () -> budgetController.createBudgetItem(10L, new BudgetItem()));
        assertThrows(RuntimeException.class, () -> budgetController.getBudgetsByProject(7L));
    }

    @Test
    void projectMemberCanStillReadReimbursementBudgets() {
        User member = user(99L, "member", "ROLE_USER");
        Project project = project(7L, user(42L, "mgr", "ROLE_MANAGER"));
        project.setMembers(Set.of(member));
        Budget budget = budget(10L, project);

        when(userService.loadUserByUsername("member")).thenReturn(member);
        when(projectService.getProjectById(7L)).thenReturn(project);
        when(budgetService.getAvailableBudgetsForProject(7L)).thenReturn(List.of(budget));
        authenticate(member);

        List<Budget> result = budgetController.getAvailableBudgetsForReimbursement(7L);
        assertEquals(1, result.size());
    }

    private User user(Long id, String username, String roleName) {
        Role role = new Role();
        role.setName(roleName);
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setRoles(List.of(role));
        return user;
    }

    private Project project(Long id, User manager) {
        Project project = new Project();
        project.setId(id);
        project.setManager(manager);
        return project;
    }

    private Budget budget(Long id, Project project) {
        Budget budget = new Budget();
        budget.setId(id);
        budget.setProject(project);
        return budget;
    }

    private void authenticate(User user) {
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);
    }
}

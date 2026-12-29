package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.ApprovalFlow;
import com.example.simpleoa.model.Budget;
import com.example.simpleoa.model.BudgetRevision;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.ApprovalFlowRepository;
import com.example.simpleoa.repository.BudgetAlertRepository;
import com.example.simpleoa.repository.BudgetExpenseRepository;
import com.example.simpleoa.repository.BudgetItemRepository;
import com.example.simpleoa.repository.BudgetRepository;
import com.example.simpleoa.repository.BudgetRevisionRepository;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.repository.ReimbursementRequestRepository;
import com.example.simpleoa.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BudgetApprovalWorkflowTest {

    private final BudgetRepository budgetRepository = mock(BudgetRepository.class);
    private final BudgetItemRepository budgetItemRepository = mock(BudgetItemRepository.class);
    private final BudgetExpenseRepository budgetExpenseRepository = mock(BudgetExpenseRepository.class);
    private final BudgetAlertRepository budgetAlertRepository = mock(BudgetAlertRepository.class);
    private final ProjectRepository projectRepository = mock(ProjectRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final ApprovalFlowRepository approvalFlowRepository = mock(ApprovalFlowRepository.class);
    private final BudgetRevisionRepository budgetRevisionRepository = mock(BudgetRevisionRepository.class);
    private final ReimbursementRequestRepository reimbursementRequestRepository = mock(ReimbursementRequestRepository.class);

    private final BudgetServiceImpl budgetService = new BudgetServiceImpl(
            budgetRepository, budgetItemRepository, budgetExpenseRepository,
            budgetAlertRepository, projectRepository, userRepository
    );
    private final ApprovalFlowServiceImpl approvalFlowService = new ApprovalFlowServiceImpl(
            approvalFlowRepository, reimbursementRequestRepository, userRepository
    );

    @BeforeEach
    void wire() {
        ReflectionTestUtils.setField(budgetService, "approvalFlowRepository", approvalFlowRepository);
        ReflectionTestUtils.setField(budgetService, "budgetRevisionRepository", budgetRevisionRepository);
        ReflectionTestUtils.setField(budgetService, "budgetApprovalEnabled", false);
        ReflectionTestUtils.setField(approvalFlowService, "budgetRepository", budgetRepository);

        when(budgetRepository.save(any(Budget.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(approvalFlowRepository.save(any(ApprovalFlow.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(budgetRevisionRepository.save(any(BudgetRevision.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createBudgetRemainsApprovedByDefaultWhenFeatureFlagDisabled() {
        Project project = new Project();
        project.setId(7L);
        when(projectRepository.findById(7L)).thenReturn(Optional.of(project));

        Budget budget = new Budget();
        budget.setProject(project);
        budget.setName("默认预算");
        budget.setTotalAmount(10000.0);
        budget.setApprovalStatus(null);

        Budget saved = budgetService.createBudget(budget);
        assertEquals("APPROVED", saved.getApprovalStatus());
        assertEquals(1, saved.getVersion());
    }

    @Test
    void budgetInitialAndChangeApprovalFlowThroughDirectorAndVp() {
        User pm = user(10L, "pm", "ROLE_USER");
        User director = user(20L, "director", "ROLE_MANAGER");
        User vp = user(1L, "vp", "ROLE_ADMIN");
        when(userRepository.findAll()).thenReturn(List.of(pm, director, vp));

        Budget budget = new Budget();
        budget.setId(100L);
        budget.setName("一期预算");
        budget.setTotalAmount(50000.0);
        budget.setStatus("DRAFT");
        budget.setApprovalStatus("DRAFT");
        budget.setVersion(1);
        when(budgetRepository.findByIdForUpdate(100L)).thenReturn(Optional.of(budget));
        when(budgetRevisionRepository.findByBudgetIdOrderByVersionDescIdDesc(100L)).thenReturn(List.of());

        Budget submitted = budgetService.submitBudgetForApproval(100L, "INITIAL", "初次立项提交", pm);
        assertEquals("PENDING_DIRECTOR_APPROVAL", submitted.getApprovalStatus());
        assertEquals(1, submitted.getVersion());

        ArgumentCaptor<ApprovalFlow> flowCaptor = ArgumentCaptor.forClass(ApprovalFlow.class);
        verify(approvalFlowRepository).save(flowCaptor.capture());
        ApprovalFlow directorFlow = flowCaptor.getValue();
        directorFlow.setId(501L);
        assertEquals("BUDGET_APPROVAL", directorFlow.getRequestType());
        assertEquals(director.getId(), directorFlow.getApprover().getId());

        when(approvalFlowRepository.findByIdForUpdate(501L)).thenReturn(Optional.of(directorFlow));
        authenticate(pm);
        assertThrows(AccessDeniedException.class,
                () -> approvalFlowService.updateApprovalFlowStatus(501L, "APPROVED", "越权"));

        authenticate(director);
        approvalFlowService.updateApprovalFlowStatus(501L, "APPROVED", "总监同意");
        assertEquals("PENDING_VP_APPROVAL", budget.getApprovalStatus());

        verify(approvalFlowRepository, times(3)).save(flowCaptor.capture());
        ApprovalFlow vpFlow = flowCaptor.getAllValues().stream()
                .filter(f -> f.getId() == null)
                .findFirst()
                .orElseThrow();
        vpFlow.setId(502L);
        assertEquals(vp.getId(), vpFlow.getApprover().getId());

        when(approvalFlowRepository.findByIdForUpdate(502L)).thenReturn(Optional.of(vpFlow));
        authenticate(vp);
        approvalFlowService.updateApprovalFlowStatus(502L, "APPROVED", "副总同意");
        assertEquals("APPROVED", budget.getApprovalStatus());
        assertEquals("ACTIVE", budget.getStatus());

        // 发起预算变更
        budget.setTotalAmount(80000.0);
        Budget changed = budgetService.submitBudgetForApproval(100L, "CHANGE", "需求扩容", pm);
        assertEquals(2, changed.getVersion());
        assertEquals("PENDING_DIRECTOR_APPROVAL", changed.getApprovalStatus());

        verify(budgetRevisionRepository, times(2)).save(any(BudgetRevision.class));
    }

    @Test
    void rejectedBudgetApprovalSetsRejectedStatus() {
        User director = user(20L, "director", "ROLE_MANAGER");
        Budget budget = new Budget();
        budget.setId(200L);
        budget.setApprovalStatus("PENDING_DIRECTOR_APPROVAL");

        ApprovalFlow flow = new ApprovalFlow();
        flow.setId(601L);
        flow.setBudget(budget);
        flow.setApprover(director);
        flow.setRequestType("BUDGET_APPROVAL");
        flow.setStatus("PENDING");

        when(approvalFlowRepository.findByIdForUpdate(601L)).thenReturn(Optional.of(flow));
        when(budgetRepository.findByIdForUpdate(200L)).thenReturn(Optional.of(budget));
        authenticate(director);

        approvalFlowService.updateApprovalFlowStatus(601L, "REJECTED", "金额过高请调整");
        assertEquals("REJECTED", budget.getApprovalStatus());
        assertEquals("金额过高请调整", budget.getLastApprovalComment());
    }

    private User user(Long id, String username, String roleName) {
        Role role = new Role();
        role.setName(roleName);
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setEnabled(1);
        user.setRoles(List.of(role));
        return user;
    }

    private void authenticate(User user) {
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}

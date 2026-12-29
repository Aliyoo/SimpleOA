package com.example.simpleoa.config;

import com.example.simpleoa.controller.BudgetController;
import com.example.simpleoa.controller.PaymentController;
import com.example.simpleoa.controller.ProjectContractController;
import com.example.simpleoa.controller.ProjectReportController;
import com.example.simpleoa.controller.ReimbursementController;
import com.example.simpleoa.controller.SystemConfigController;
import com.example.simpleoa.security.JwtTokenProvider;
import com.example.simpleoa.service.BudgetService;
import com.example.simpleoa.service.PaymentService;
import com.example.simpleoa.service.ProjectContractService;
import com.example.simpleoa.service.ProjectPermissionEvaluator;
import com.example.simpleoa.service.ProjectReportService;
import com.example.simpleoa.service.ProjectService;
import com.example.simpleoa.service.ReimbursementService;
import com.example.simpleoa.service.SystemConfigService;
import com.example.simpleoa.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({ PaymentController.class, SystemConfigController.class, BudgetController.class, ReimbursementController.class, ProjectContractController.class, ProjectReportController.class })
@Import(SecurityConfig.class)
class SecurityConfigAuthorizationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PaymentService paymentService;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private UserService userService;

    @MockBean
    private SystemConfigService systemConfigService;

    @MockBean
    private BudgetService budgetService;

    @MockBean
    private ProjectService projectService;

    @MockBean
    private ReimbursementService reimbursementService;

    @MockBean
    private ProjectContractService projectContractService;

    @MockBean
    private ProjectPermissionEvaluator projectPermissionEvaluator;

    @MockBean
    private ProjectReportService projectReportService;

    @Test
    @WithMockUser(username = "employee", roles = {"USER"})
    void employeeCannotRecordPayment() throws Exception {
        mockMvc.perform(post("/api/payment/record")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(paymentService);
    }

    @Test
    @WithMockUser(username = "finance", roles = {"FINANCE"})
    void financeCanRecordPayment() throws Exception {
        mockMvc.perform(post("/api/payment/record")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "employee", roles = {"USER"})
    void employeeCannotReadPaymentStatistics() throws Exception {
        mockMvc.perform(get("/api/payment/statistics")
                        .param("startDate", "2026-01-01")
                        .param("endDate", "2026-01-31"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(paymentService);
    }

    @Test
    @WithMockUser(username = "manager", roles = {"MANAGER"})
    void managerCanReadPaymentStatistics() throws Exception {
        when(paymentService.getPaymentStatistics("2026-01-01", "2026-01-31"))
                .thenReturn(List.of());

        mockMvc.perform(get("/api/payment/statistics")
                        .param("startDate", "2026-01-01")
                        .param("endDate", "2026-01-31"))
                .andExpect(status().isOk());
    }


    @Test
    void anonymousRequestToProtectedApiIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/system-config"))
                .andExpect(status().isUnauthorized());

        verifyNoInteractions(systemConfigService);
    }

    @Test
    @WithMockUser(username = "employee", roles = {"USER"})
    void employeeCannotReadSystemConfig() throws Exception {
        mockMvc.perform(get("/api/system-config"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(systemConfigService);
    }

    @Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void adminCanReadSystemConfig() throws Exception {
        when(systemConfigService.findAllConfigs()).thenReturn(List.of());

        mockMvc.perform(get("/api/system-config"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "employee", roles = {"USER"})
    void employeeCannotCreateBudgetItem() throws Exception {
        mockMvc.perform(post("/api/budgets/1/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(budgetService);
    }

    @Test
    @WithMockUser(username = "manager", roles = {"MANAGER"})
    void managerCanCreateBudgetItem() throws Exception {
        com.example.simpleoa.model.Role managerRole = new com.example.simpleoa.model.Role();
        managerRole.setName("ROLE_MANAGER");
        com.example.simpleoa.model.User manager = new com.example.simpleoa.model.User();
        manager.setId(42L);
        manager.setUsername("manager");
        manager.setRoles(List.of(managerRole));

        com.example.simpleoa.model.Project project = new com.example.simpleoa.model.Project();
        project.setId(7L);
        project.setManager(manager);

        com.example.simpleoa.model.Budget budget = new com.example.simpleoa.model.Budget();
        budget.setId(1L);
        budget.setProject(project);

        when(userService.loadUserByUsername("manager")).thenReturn(manager);
        when(budgetService.getBudgetById(1L)).thenReturn(budget);
        when(projectService.getProjectById(7L)).thenReturn(project);

        mockMvc.perform(post("/api/budgets/1/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
    }


    @Test
    @WithMockUser(username = "budget-admin", authorities = {"budget:edit:all"})
    void customRoleWithBudgetEditPermissionCanCreateBudgetItem() throws Exception {
        mockMvc.perform(post("/api/budgets/1/items")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "employee", roles = {"USER"})
    void employeeCannotCreateProjectContract() throws Exception {
        mockMvc.perform(post("/api/projects/1/contracts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(projectContractService);
    }

    @Test
    @WithMockUser(username = "employee", roles = {"USER"})
    void employeeCannotFinanceReviewReimbursement() throws Exception {
        mockMvc.perform(post("/api/oa/reimbursement/1/finance-review")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(reimbursementService);
    }

    @Test
    @WithMockUser(username = "employee", roles = {"USER"})
    void employeeCannotAccessProjectReports() throws Exception {
        mockMvc.perform(get("/api/reports/project/1/hr-cost"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(projectReportService);
    }

    @Test
    void financeCanAccessProjectReports() throws Exception {
        com.example.simpleoa.model.Role financeRole = new com.example.simpleoa.model.Role();
        financeRole.setName("ROLE_FINANCE");
        com.example.simpleoa.model.User finance = new com.example.simpleoa.model.User();
        finance.setId(2L);
        finance.setUsername("finance");
        finance.setRoles(List.of(financeRole));

        when(projectReportService.getProjectHrCostReport(
                org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any()))
                .thenReturn(java.util.Map.of("totalHours", 0.0));

        mockMvc.perform(get("/api/reports/project/1/hr-cost")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(finance)))
                .andExpect(status().isOk());
    }

}

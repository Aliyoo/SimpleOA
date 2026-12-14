package com.example.simpleoa.controller;

import com.example.simpleoa.config.TestSecurityConfig;
import com.example.simpleoa.dto.statistics.*;
import com.example.simpleoa.security.JwtAuthenticationFilter;
import com.example.simpleoa.security.JwtTokenProvider;
import com.example.simpleoa.service.BudgetStatisticsService;
import com.example.simpleoa.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * BudgetStatisticsController权限控制测试
 * Feature: reimbursement-overview-statistics, Property 4: 权限控制正确性
 * Validates: Requirements 1.4, 8.1, 8.2
 */
@WebMvcTest(BudgetStatisticsController.class)
@Import(TestSecurityConfig.class)
class BudgetStatisticsControllerPermissionTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private BudgetStatisticsService budgetStatisticsService;

    // Mock security dependencies to prevent JwtAuthenticationFilter instantiation issues
    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;
    
    @MockBean
    private JwtTokenProvider jwtTokenProvider;
    
    @MockBean
    private UserService userService;

    @BeforeEach
    void setUp() {
        // 模拟服务返回数据
        BudgetOverviewDTO mockOverview = BudgetOverviewDTO.builder()
                .totalBudgetAmount(BigDecimal.valueOf(100000))
                .totalUsedAmount(BigDecimal.valueOf(50000))
                .totalRemainingAmount(BigDecimal.valueOf(50000))
                .overallUsageRate(50.0)
                .activeBudgetCount(10)
                .warningBudgetCount(2)
                .closedBudgetCount(3)
                .build();
        
        when(budgetStatisticsService.getBudgetOverview(any(), any())).thenReturn(mockOverview);
        when(budgetStatisticsService.getStatisticsByProject(any(), any())).thenReturn(new ArrayList<>());
        when(budgetStatisticsService.getStatisticsByCategory(any(), any(), any())).thenReturn(new ArrayList<>());
        when(budgetStatisticsService.getStatisticsByTime(any(), any(), any())).thenReturn(new ArrayList<>());
        when(budgetStatisticsService.getStatisticsByManager(any(), any())).thenReturn(new ArrayList<>());
        when(budgetStatisticsService.getReimbursementStatistics(any(), any())).thenReturn(
                ReimbursementStatDTO.builder().build());
        when(budgetStatisticsService.getBudgetMonitoring(any())).thenReturn(new ArrayList<>());
        when(budgetStatisticsService.exportStatistics(any(), any(), any())).thenReturn(new byte[0]);
    }

    /**
     * Property 4: 权限控制正确性
     * 当用户角色不包含ROLE_ADMIN且不包含ROLE_FINANCE时，所有统计端点应返回403且不触发服务调用。
     */
    @Test
    void unauthorizedRolesReceive403AcrossAllStatisticsEndpoints() throws Exception {
        List<String> unauthorizedRoles = List.of("USER", "MANAGER", "HR", "EMPLOYEE");
        List<String> endpoints = List.of(
                "/api/budgets/statistics/overview",
                "/api/budgets/statistics/by-project",
                "/api/budgets/statistics/by-category",
                "/api/budgets/statistics/by-time?granularity=MONTH",
                "/api/budgets/statistics/by-manager",
                "/api/budgets/statistics/reimbursement",
                "/api/budgets/statistics/monitoring",
                "/api/budgets/statistics/export?exportType=OVERVIEW"
        );

        for (String role : unauthorizedRoles) {
            for (String endpoint : endpoints) {
                mockMvc.perform(get(endpoint)
                                .with(user("tester").roles(role)))
                        .andExpect(status().isForbidden());
            }
        }
        verifyNoInteractions(budgetStatisticsService);
    }

    /**
     * 测试ADMIN角色可以访问所有统计端点
     */
    @Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void adminCanAccessOverviewEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/overview")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalBudgetAmount").value(100000));
    }

    @Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void adminCanAccessByProjectEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/by-project")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @org.junit.jupiter.api.Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void adminCanAccessByCategoryEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/by-category")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @org.junit.jupiter.api.Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void adminCanAccessByTimeEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/by-time")
                        .param("granularity", "MONTH")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @org.junit.jupiter.api.Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void adminCanAccessByManagerEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/by-manager")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @org.junit.jupiter.api.Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void adminCanAccessReimbursementEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/reimbursement")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @org.junit.jupiter.api.Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void adminCanAccessMonitoringEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/monitoring")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @org.junit.jupiter.api.Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void adminCanAccessExportEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/export")
                        .param("exportType", "OVERVIEW")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    /**
     * 测试FINANCE角色可以访问所有统计端点
     */
    @Test
    @WithMockUser(username = "finance", roles = {"FINANCE"})
    void financeCanAccessOverviewEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/overview")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalBudgetAmount").value(100000));
    }

    @Test
    @WithMockUser(username = "finance", roles = {"FINANCE"})
    void financeCanAccessByProjectEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/by-project")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "finance", roles = {"FINANCE"})
    void financeCanAccessByCategoryEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/by-category")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "finance", roles = {"FINANCE"})
    void financeCanAccessByTimeEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/by-time")
                        .param("granularity", "MONTH")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "finance", roles = {"FINANCE"})
    void financeCanAccessByManagerEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/by-manager")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "finance", roles = {"FINANCE"})
    void financeCanAccessReimbursementEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/reimbursement")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "finance", roles = {"FINANCE"})
    void financeCanAccessMonitoringEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/monitoring")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "finance", roles = {"FINANCE"})
    void financeCanAccessExportEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/export")
                        .param("exportType", "OVERVIEW")
                        .with(csrf()))
                .andExpect(status().isOk());
    }

    /**
     * 测试非授权角色（MANAGER）不能访问统计端点
     */
    @Test
    @WithMockUser(username = "manager", roles = {"MANAGER"})
    void managerCannotAccessOverviewEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/overview")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "manager", roles = {"MANAGER"})
    void managerCannotAccessByProjectEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/by-project")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "manager", roles = {"MANAGER"})
    void managerCannotAccessByCategoryEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/by-category")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "manager", roles = {"MANAGER"})
    void managerCannotAccessByTimeEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/by-time")
                        .param("granularity", "MONTH")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "manager", roles = {"MANAGER"})
    void managerCannotAccessByManagerEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/by-manager")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "manager", roles = {"MANAGER"})
    void managerCannotAccessReimbursementEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/reimbursement")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "manager", roles = {"MANAGER"})
    void managerCannotAccessMonitoringEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/monitoring")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "manager", roles = {"MANAGER"})
    void managerCannotAccessExportEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/export")
                        .param("exportType", "OVERVIEW")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    /**
     * 测试普通用户（USER）不能访问统计端点
     */
    @Test
    @WithMockUser(username = "user", roles = {"USER"})
    void userCannotAccessOverviewEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/overview")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "user", roles = {"USER"})
    void userCannotAccessByProjectEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/by-project")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "user", roles = {"USER"})
    void userCannotAccessReimbursementEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/reimbursement")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "user", roles = {"USER"})
    void userCannotAccessMonitoringEndpoint() throws Exception {
        mockMvc.perform(get("/api/budgets/statistics/monitoring")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }
}

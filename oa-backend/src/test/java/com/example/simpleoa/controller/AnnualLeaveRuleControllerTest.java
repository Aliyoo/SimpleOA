package com.example.simpleoa.controller;

import com.example.simpleoa.config.TestSecurityConfig;
import com.example.simpleoa.dto.leave.AnnualLeaveCalculation;
import com.example.simpleoa.model.AnnualLeaveRule;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.UserRepository;
import com.example.simpleoa.security.JwtAuthenticationFilter;
import com.example.simpleoa.security.JwtTokenProvider;
import com.example.simpleoa.service.AnnualLeaveRuleService;
import com.example.simpleoa.service.LeaveBalanceInitializationService;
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
import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AnnualLeaveRuleController.class)
@Import(TestSecurityConfig.class)
class AnnualLeaveRuleControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AnnualLeaveRuleService annualLeaveRuleService;

    @MockBean
    private UserService userService;

    @MockBean
    private LeaveBalanceInitializationService balanceInitializationService;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    private User staff;
    private User hr;
    private User admin;

    @BeforeEach
    void setUp() {
        staff = buildUser(1L, "staff", "ROLE_USER");
        hr = buildUser(2L, "hr", "ROLE_HR");
        admin = buildUser(3L, "admin", "ROLE_ADMIN");

        when(userService.getUserByUsername("staff")).thenReturn(staff);
        when(userService.getUserByUsername("hr")).thenReturn(hr);
        when(userService.getUserByUsername("admin")).thenReturn(admin);
    }

    @Test
    @WithMockUser(username = "staff", roles = {"USER"})
    void selfServiceEndpoints_allowOwnAccessAndRejectOtherUser() throws Exception {
        AnnualLeaveRule rule = AnnualLeaveRule.builder()
                .id(1L).minYears(BigDecimal.ONE).maxYears(BigDecimal.TEN).annualDays(5).isActive(true).build();
        when(annualLeaveRuleService.getActiveRules()).thenReturn(List.of(rule));
        when(annualLeaveRuleService.getAnnualLeaveDays(BigDecimal.valueOf(5.0))).thenReturn(5);
        when(annualLeaveRuleService.calculateAnnualLeave(1L, 2026)).thenReturn(
                AnnualLeaveCalculation.builder().userId(1L).year(2026).totalDays(BigDecimal.valueOf(5)).build());
        when(annualLeaveRuleService.calculateCurrentAnnualLeave(1L)).thenReturn(
                AnnualLeaveCalculation.builder().userId(1L).year(2026).totalDays(BigDecimal.valueOf(5)).build());

        mockMvc.perform(get("/api/leave/annual-rules/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].annualDays").value(5));

        mockMvc.perform(get("/api/leave/annual-rules/days").param("seniorityYears", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(5));

        mockMvc.perform(get("/api/leave/annual-rules/calculate")
                        .param("userId", "1")
                        .param("year", "2026"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalDays").value(5));

        mockMvc.perform(get("/api/leave/annual-rules/calculate/current"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(1));

        mockMvc.perform(get("/api/leave/annual-rules/calculate")
                        .param("userId", "99")
                        .param("year", "2026"))
                .andExpect(status().isForbidden());
    }

    @Test
    void calculateEndpoints_failClosedWhenCurrentUserNotFound() throws Exception {
        when(userService.getUserByUsername("ghost")).thenReturn(null);

        mockMvc.perform(get("/api/leave/annual-rules/calculate")
                        .param("userId", "99")
                        .param("year", "2026")
                        .with(user("ghost").roles("USER")))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/leave/annual-rules/calculate/current")
                        .with(user("ghost").roles("USER")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void recalculateAnnualLeaves_aggregatesCountsAndEnforcesRole() throws Exception {
        User u1 = buildUser(10L, "alice", "ROLE_USER");
        User u2 = buildUser(11L, "bob", "ROLE_USER");
        when(userRepository.findByEnabledTrue()).thenReturn(List.of(u1, u2));
        when(balanceInitializationService.recalculateUserAnnualLeaveBalance(10L, 2026)).thenReturn(true);
        when(balanceInitializationService.recalculateUserAnnualLeaveBalance(11L, 2026)).thenReturn(false);

        mockMvc.perform(post("/api/leave/annual-rules/recalculate")
                        .param("year", "2026")
                        .with(user("staff").roles("USER"))
                        .with(csrf()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/leave/annual-rules/recalculate")
                        .param("year", "2026")
                        .with(user("hr").roles("HR"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").value(2))
                .andExpect(jsonPath("$.successCount").value(1))
                .andExpect(jsonPath("$.failureCount").value(1))
                .andExpect(jsonPath("$.errors[0]").value("用户 bob (ID 11) 年假重算失败"));
    }

    @Test
    void deleteRule_isAdminOnlyAndReturnsOkOrNotFound() throws Exception {
        when(annualLeaveRuleService.deleteRule(1L)).thenReturn(true);
        when(annualLeaveRuleService.deleteRule(2L)).thenReturn(false);

        mockMvc.perform(delete("/api/leave/annual-rules/1")
                        .with(user("hrmgr").roles("HR_MANAGER"))
                        .with(csrf()))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/leave/annual-rules/1")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf()))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/leave/annual-rules/2")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf()))
                .andExpect(status().isNotFound());
    }

    private static User buildUser(Long id, String username, String roleName) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setEnabled(1);
        Role role = new Role();
        role.setName(roleName);
        u.setRoles(List.of(role));
        return u;
    }
}

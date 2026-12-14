package com.example.simpleoa.controller;

import com.example.simpleoa.config.TestSecurityConfig;
import com.example.simpleoa.dto.leave.AnnualLeaveCalculation;
import com.example.simpleoa.dto.leave.InitializationResult;
import com.example.simpleoa.dto.leave.SeniorityInfo;
import com.example.simpleoa.model.LeaveBalance;
import com.example.simpleoa.model.LeaveBalanceAdjustment;
import com.example.simpleoa.model.LeaveType;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.LeaveBalanceAdjustmentRepository;
import com.example.simpleoa.repository.LeaveBalanceRepository;
import com.example.simpleoa.repository.UserRepository;
import com.example.simpleoa.security.JwtAuthenticationFilter;
import com.example.simpleoa.security.JwtTokenProvider;
import com.example.simpleoa.service.AnnualLeaveRuleService;
import com.example.simpleoa.service.LeaveBalanceInitializationService;
import com.example.simpleoa.service.SeniorityCalculationService;
import com.example.simpleoa.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LeaveBalanceController.class)
@Import(TestSecurityConfig.class)
class LeaveBalanceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LeaveBalanceInitializationService balanceInitializationService;

    @MockBean
    private SeniorityCalculationService seniorityCalculationService;

    @MockBean
    private AnnualLeaveRuleService annualLeaveRuleService;

    @MockBean
    private UserService userService;

    @MockBean
    private LeaveBalanceRepository leaveBalanceRepository;

    @MockBean
    private LeaveBalanceAdjustmentRepository adjustmentRepository;

    @MockBean
    private UserRepository userRepository;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    private User staff;
    private User softwareStaff;
    private User hr;
    private User admin;

    @BeforeEach
    void setUp() {
        staff = buildUser(1L, "staff", "R&D", "ROLE_USER");
        softwareStaff = buildUser(2L, "dev", "R&D", "ROLE_SOFTWARE_STAFF");
        hr = buildUser(3L, "hr", "HR", "ROLE_HR");
        admin = buildUser(4L, "admin", "OPS", "ROLE_ADMIN");

        when(userService.getUserByUsername("staff")).thenReturn(staff);
        when(userService.getUserByUsername("dev")).thenReturn(softwareStaff);
        when(userService.getUserByUsername("hr")).thenReturn(hr);
        when(userService.getUserByUsername("admin")).thenReturn(admin);
    }

    @Test
    void nonEmployeeStaffCanAccessSelfServiceBalanceEndpoints() throws Exception {
        LeaveBalance staffBalance = buildBalance(staff, 2026, LeaveType.ANNUAL_LEAVE, 10, 2);
        LeaveBalance devBalance = buildBalance(softwareStaff, 2026, LeaveType.SICK_LEAVE, 5, 0);

        when(leaveBalanceRepository.findByUserIdAndYear(1L, 2026)).thenReturn(List.of(staffBalance));
        when(leaveBalanceRepository.findByUserIdAndYear(2L, 2026)).thenReturn(List.of(devBalance));
        when(annualLeaveRuleService.calculateAnnualLeave(1L, 2026)).thenReturn(
                AnnualLeaveCalculation.builder().userId(1L).year(2026).totalDays(BigDecimal.TEN).build());
        when(seniorityCalculationService.calculateSeniority(any(), any(LocalDate.class))).thenReturn(
                SeniorityInfo.builder().seniorityYears(3.5).years(3).months(6).build());

        mockMvc.perform(get("/api/leave/balance").param("year", "2026")
                        .with(user("staff").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].leaveType").value("ANNUAL_LEAVE"))
                .andExpect(jsonPath("$.content[0].remainingDays").value(8));

        mockMvc.perform(get("/api/leave/balance").param("year", "2026")
                        .with(user("dev").roles("SOFTWARE_STAFF")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].leaveType").value("SICK_LEAVE"));

        mockMvc.perform(get("/api/leave/balance/user/1/year/2026").with(user("staff").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].remainingDays").value(8));

        mockMvc.perform(get("/api/leave/balance/user/1/annual/2026").with(user("staff").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalDays").value(10));

        mockMvc.perform(get("/api/leave/balance/seniority/1").with(user("staff").roles("USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.seniorityYears").value(3.5));
    }

    @Test
    @WithMockUser(username = "staff", roles = {"USER"})
    void staffCannotReadOtherUsersBalances() throws Exception {
        mockMvc.perform(get("/api/leave/balance").param("userId", "2").param("year", "2026"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/leave/balance/user/2/year/2026"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/leave/balance/user/2/annual/2026"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/leave/balance/seniority/2"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "admin", roles = {"ADMIN"})
    void adminFilterByDepartmentLeaveTypeStatusAndInvalidStatus() throws Exception {
        LeaveBalance b1 = buildBalance(staff, 2026, LeaveType.ANNUAL_LEAVE, 10, 8);      // remaining 2 -> warning
        LeaveBalance b2 = buildBalance(softwareStaff, 2026, LeaveType.ANNUAL_LEAVE, 10, 2); // remaining 8 -> normal
        User finUser = buildUser(5L, "fin", "FINANCE", "ROLE_FINANCE");
        LeaveBalance b3 = buildBalance(finUser, 2026, LeaveType.SICK_LEAVE, 5, 4);      // remaining 1 -> insufficient

        when(leaveBalanceRepository.findByYear(2026)).thenReturn(List.of(b1, b2, b3));

        mockMvc.perform(get("/api/leave/balance")
                        .param("year", "2026")
                        .param("departmentId", "R&D")
                        .param("leaveType", "ANNUAL_LEAVE")
                        .param("status", "warning"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].userId").value(1));

        mockMvc.perform(get("/api/leave/balance")
                        .param("year", "2026")
                        .param("status", "bad_status"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void adjustBalance_enforcesRolesValidatesInputAndSavesAudit() throws Exception {
        String validIncrease = """
                {
                  "userId": 1,
                  "year": 2026,
                  "leaveType": "ANNUAL_LEAVE",
                  "adjustmentType": "INCREASE",
                  "adjustmentDays": 2,
                  "reason": "项目加班调休补发"
                }
                """;

        mockMvc.perform(post("/api/leave/balance/adjust")
                        .with(user("staff").roles("USER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validIncrease))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/leave/balance/adjust")
                        .with(user("mgr").roles("MANAGER"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validIncrease))
                .andExpect(status().isForbidden());

        LeaveBalance balance = buildBalance(staff, 2026, LeaveType.ANNUAL_LEAVE, 10, 6); // remaining 4
        when(leaveBalanceRepository.findByUserIdAndYearAndLeaveTypeForUpdate(1L, 2026, LeaveType.ANNUAL_LEAVE))
                .thenReturn(Optional.of(balance));
        when(leaveBalanceRepository.save(any(LeaveBalance.class))).thenAnswer(call -> call.getArgument(0));
        when(adjustmentRepository.save(any(LeaveBalanceAdjustment.class))).thenAnswer(call -> call.getArgument(0));

        mockMvc.perform(post("/api/leave/balance/adjust")
                        .with(user("hr").roles("HR"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validIncrease))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertEquals(12, balance.getTotalDays());
        assertEquals(6, balance.getRemainingDays());

        ArgumentCaptor<LeaveBalanceAdjustment> auditCaptor = ArgumentCaptor.forClass(LeaveBalanceAdjustment.class);
        verify(adjustmentRepository).save(auditCaptor.capture());
        assertEquals(BigDecimal.valueOf(10), auditCaptor.getValue().getBeforeTotalDays());
        assertEquals(BigDecimal.valueOf(12), auditCaptor.getValue().getAfterTotalDays());
        assertEquals(3L, auditCaptor.getValue().getApprovedBy());

        // Validations: fractional, zero, invalid type, missing balance, below usedDays, blank reason
        for (String badPayload : List.of(
                """
                {"userId":1,"year":2026,"leaveType":"ANNUAL_LEAVE","adjustmentType":"INCREASE","adjustmentDays":1.5,"reason":"小数天数"}
                """,
                """
                {"userId":1,"year":2026,"leaveType":"ANNUAL_LEAVE","adjustmentType":"INCREASE","adjustmentDays":0,"reason":"零天"}
                """,
                """
                {"userId":1,"year":2026,"leaveType":"ANNUAL_LEAVE","adjustmentType":"SET","adjustmentDays":1,"reason":"无效类型"}
                """,
                """
                {"userId":1,"year":2026,"leaveType":"ANNUAL_LEAVE","adjustmentType":"INCREASE","adjustmentDays":1,"reason":"   "}
                """,
                """
                {"userId":1,"year":2026,"leaveType":"ANNUAL_LEAVE","adjustmentType":"DECREASE","adjustmentDays":7,"reason":"扣减超限"}
                """
        )) {
            mockMvc.perform(post("/api/leave/balance/adjust")
                            .with(user("admin").roles("ADMIN"))
                            .with(csrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(badPayload))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.success").value(false));
        }

        when(leaveBalanceRepository.findByUserIdAndYearAndLeaveTypeForUpdate(99L, 2026, LeaveType.ANNUAL_LEAVE))
                .thenReturn(Optional.empty());
        mockMvc.perform(post("/api/leave/balance/adjust")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"userId":99,"year":2026,"leaveType":"ANNUAL_LEAVE","adjustmentType":"INCREASE","adjustmentDays":1,"reason":"未初始化"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void statisticsAndAdminOnlyEndpoints() throws Exception {
        when(userRepository.findByEnabledTrue()).thenReturn(List.of(staff, softwareStaff));
        LeaveBalance b1 = buildBalance(staff, 2026, LeaveType.ANNUAL_LEAVE, 10, 0);
        LeaveBalance b2 = buildBalance(staff, 2026, LeaveType.SICK_LEAVE, 5, 0);
        LeaveBalance b3 = buildBalance(staff, 2026, LeaveType.PERSONAL_LEAVE, 5, 0);
        LeaveBalance devPartial = buildBalance(softwareStaff, 2026, LeaveType.ANNUAL_LEAVE, 10, 0);
        when(leaveBalanceRepository.findByYear(2026)).thenReturn(List.of(b1, b2, b3, devPartial));

        mockMvc.perform(get("/api/leave/balance/statistics")
                        .param("year", "2026")
                        .param("departmentId", "R&D")
                        .with(user("hr").roles("HR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalUsers").value(2))
                .andExpect(jsonPath("$.initializedUsers").value(1))
                .andExpect(jsonPath("$.uninitializedUsers").value(1))
                .andExpect(jsonPath("$.initRate").value(50.0));

        mockMvc.perform(get("/api/leave/balance/statistics").with(user("staff").roles("USER")))
                .andExpect(status().isForbidden());

        // Admin-only checks for HR_MANAGER -> 403
        mockMvc.perform(post("/api/leave/balance/initialize/2026")
                        .with(user("hrmgr").roles("HR_MANAGER")).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/leave/balance/carryover")
                        .param("fromYear", "2025").param("toYear", "2026")
                        .with(user("hrmgr").roles("HR_MANAGER")).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/leave/balance/repair/2026")
                        .with(user("hrmgr").roles("HR_MANAGER")).with(csrf()))
                .andExpect(status().isForbidden());

        when(balanceInitializationService.batchInitializeYearlyBalances(2026))
                .thenReturn(CompletableFuture.completedFuture(
                        InitializationResult.builder().year(2026).totalUsers(2).successCount(2).failureCount(0).errors(List.of()).build()));
        MvcResult asyncResult = mockMvc.perform(post("/api/leave/balance/initialize/2026")
                        .with(user("admin").roles("ADMIN")).with(csrf()))
                .andExpect(request().asyncStarted())
                .andReturn();
        mockMvc.perform(asyncDispatch(asyncResult))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    private static User buildUser(Long id, String username, String department, String roleName) {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setRealName(username);
        u.setDepartment(department);
        u.setEnabled(1);
        Role role = new Role();
        role.setName(roleName);
        u.setRoles(List.of(role));
        return u;
    }

    private static LeaveBalance buildBalance(User user, int year, LeaveType leaveType, int totalDays, int usedDays) {
        LeaveBalance balance = new LeaveBalance();
        balance.setUser(user);
        balance.setYear(year);
        balance.setLeaveType(leaveType);
        balance.setTotalDays(totalDays);
        balance.setUsedDays(usedDays);
        balance.calculateRemainingDays();
        return balance;
    }
}

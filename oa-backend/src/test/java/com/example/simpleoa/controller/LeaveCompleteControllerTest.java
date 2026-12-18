package com.example.simpleoa.controller;

import com.example.simpleoa.config.TestSecurityConfig;
import com.example.simpleoa.model.LeaveRequest;
import com.example.simpleoa.model.LeaveStatus;
import com.example.simpleoa.model.LeaveType;
import com.example.simpleoa.security.JwtAuthenticationFilter;
import com.example.simpleoa.security.JwtTokenProvider;
import com.example.simpleoa.service.LeaveService;
import com.example.simpleoa.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LeaveCompleteController.class)
@Import(TestSecurityConfig.class)
class LeaveCompleteControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LeaveService leaveService;

    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @MockBean
    private JwtTokenProvider jwtTokenProvider;

    @MockBean
    private UserService userService;

    private static final String VALID_REQUEST_JSON = """
            {
              "leaveType": "ANNUAL_LEAVE",
              "startDate": "2026-06-01 09:00",
              "endDate": "2026-06-02 18:00",
              "reason": "家庭出游"
            }
            """;

    @Test
    @WithMockUser(username = "staff", roles = {"USER"})
    void applyLeave_validRequest_returnsOk() throws Exception {
        LeaveRequest created = buildLeave(10L, LeaveStatus.PENDING_MANAGER_APPROVAL);
        when(leaveService.applyLeave(any(LeaveRequest.class))).thenReturn(created);

        mockMvc.perform(post("/api/leave/apply")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.leaveType").value("ANNUAL_LEAVE"))
                .andExpect(jsonPath("$.status").value("PENDING_MANAGER_APPROVAL"));
    }

    @Test
    @WithMockUser(username = "staff", roles = {"USER"})
    void applyLeave_missingRequiredFields_returnsBadRequest() throws Exception {
        String invalidJson = """
                {
                  "leaveType": "ANNUAL_LEAVE",
                  "reason": ""
                }
                """;

        mockMvc.perform(post("/api/leave/apply")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(leaveService);
    }

    @Test
    @WithMockUser(username = "staff", roles = {"USER"})
    void applyLeave_mapsServiceExceptionsTo400_403_409() throws Exception {
        when(leaveService.applyLeave(any(LeaveRequest.class)))
                .thenThrow(new IllegalArgumentException("请假余额不足"))
                .thenThrow(new IllegalStateException("未找到审批人"))
                .thenThrow(new AccessDeniedException("无权申请"));

        mockMvc.perform(post("/api/leave/apply")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("请假余额不足"));

        mockMvc.perform(post("/api/leave/apply")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_JSON))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("未找到审批人"));

        mockMvc.perform(post("/api/leave/apply")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("无权申请"));
    }

    @Test
    @WithMockUser(username = "staff", roles = {"USER"})
    void draftLifecycle_createUpdateSubmitCancel_returnsExpectedStatuses() throws Exception {
        LeaveRequest draft = buildLeave(20L, LeaveStatus.DRAFT);
        LeaveRequest pending = buildLeave(20L, LeaveStatus.PENDING_MANAGER_APPROVAL);
        LeaveRequest cancelled = buildLeave(20L, LeaveStatus.CANCELLED);

        when(leaveService.createLeaveDraft(any(LeaveRequest.class))).thenReturn(draft);
        when(leaveService.updateLeave(any(LeaveRequest.class))).thenReturn(draft);
        when(leaveService.submitLeaveDraft(20L)).thenReturn(pending);
        when(leaveService.cancelLeave(20L)).thenReturn(cancelled);

        mockMvc.perform(post("/api/leave/drafts")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"));

        mockMvc.perform(put("/api/leave/20")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_REQUEST_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(20));

        mockMvc.perform(post("/api/leave/drafts/20/submit").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_MANAGER_APPROVAL"));

        mockMvc.perform(post("/api/leave/cancel/20").with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        when(leaveService.submitLeaveDraft(21L)).thenThrow(new AccessDeniedException("只能提交自己的请假草稿"));
        when(leaveService.cancelLeave(22L)).thenThrow(new IllegalStateException("只有待审批申请可以撤销"));

        mockMvc.perform(post("/api/leave/drafts/21/submit").with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("只能提交自己的请假草稿"));

        mockMvc.perform(post("/api/leave/cancel/22").with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("只有待审批申请可以撤销"));
    }

    @Test
    @WithMockUser(username = "staff", roles = {"USER"})
    void exportLeaveRecords_returnsExcelBytesOrForbidden() throws Exception {
        byte[] content = new byte[]{1, 2, 3, 4};
        when(leaveService.exportLeaveRecords(eq(null), eq("2026-06-01"), eq("2026-06-30")))
                .thenReturn(content);
        when(leaveService.exportLeaveRecords(eq(99L), eq("2026-06-01"), eq("2026-06-30")))
                .thenThrow(new AccessDeniedException("无权导出其他用户的请假记录"));

        mockMvc.perform(get("/api/leave/export")
                        .param("startDate", "2026-06-01")
                        .param("endDate", "2026-06-30"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_OCTET_STREAM_VALUE))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, "form-data; name=\"attachment\"; filename=\"leave_records.xlsx\""))
                .andExpect(content().bytes(content));

        mockMvc.perform(get("/api/leave/export")
                        .param("userId", "99")
                        .param("startDate", "2026-06-01")
                        .param("endDate", "2026-06-30"))
                .andExpect(status().isForbidden());
    }

    @Test
    void managementEndpoints_enforcePreAuthorizeMatrix() throws Exception {
        when(leaveService.getApprovalList()).thenReturn(List.of());
        when(leaveService.approveLeave(5L, "同意")).thenReturn(buildLeave(5L, LeaveStatus.APPROVED));
        when(leaveService.rejectLeave(5L, "拒绝")).thenReturn(buildLeave(5L, LeaveStatus.REJECTED));
        when(leaveService.getDepartmentStatistics()).thenReturn(Map.of("totalCount", 0));
        doNothing().when(leaveService).initializeUserLeaveBalance(1L, 2026);

        mockMvc.perform(get("/api/leave/approval-list").with(user("u").roles("USER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/leave/approve/5").with(user("u").roles("USER")).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/leave/reject/5").param("comment", "拒绝").with(user("u").roles("USER")).with(csrf()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/leave/statistics/department").with(user("u").roles("USER")))
                .andExpect(status().isForbidden());

        for (String role : List.of("MANAGER", "PROJECT_MANAGER", "SOFTWARE_LEADER", "HARDWARE_LEADER", "HR", "HR_MANAGER", "ADMIN")) {
            mockMvc.perform(get("/api/leave/approval-list").with(user("r").roles(role)))
                    .andExpect(status().isOk());
            mockMvc.perform(post("/api/leave/approve/5").param("comment", "同意").with(user("r").roles(role)).with(csrf()))
                    .andExpect(status().isOk());
            mockMvc.perform(post("/api/leave/reject/5").param("comment", "拒绝").with(user("r").roles(role)).with(csrf()))
                    .andExpect(status().isOk());
            mockMvc.perform(get("/api/leave/statistics/department").with(user("r").roles(role)))
                    .andExpect(status().isOk());
        }

        for (String nonAdmin : List.of("USER", "MANAGER", "HR_MANAGER")) {
            mockMvc.perform(post("/api/leave/balance/init")
                            .param("userId", "1")
                            .param("year", "2026")
                            .with(user("r").roles(nonAdmin))
                            .with(csrf()))
                    .andExpect(status().isForbidden());
        }

        mockMvc.perform(post("/api/leave/balance/init")
                        .param("userId", "1")
                        .param("year", "2026")
                        .with(user("admin").roles("ADMIN"))
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("请假余额初始化成功"));

        verify(leaveService).initializeUserLeaveBalance(1L, 2026);
    }

    @Test
    @WithMockUser(username = "staff", roles = {"USER"})
    void applyLeave_forwardsOptionalProjectIdOnLeaveRequest() throws Exception {
        LeaveRequest created = buildLeave(30L, LeaveStatus.PENDING_MANAGER_APPROVAL);
        when(leaveService.applyLeave(any(LeaveRequest.class))).thenReturn(created);

        String requestWithProject = """
                {
                  "leaveType": "ANNUAL_LEAVE",
                  "startDate": "2026-06-01 09:00",
                  "endDate": "2026-06-02 18:00",
                  "reason": "家庭出游",
                  "projectId": 88
                }
                """;

        mockMvc.perform(post("/api/leave/apply")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestWithProject))
                .andExpect(status().isOk());

        verify(leaveService).applyLeave(org.mockito.ArgumentMatchers.argThat(lr ->
                lr.getProject() != null && Long.valueOf(88L).equals(lr.getProject().getId())));
    }

    private static LeaveRequest buildLeave(Long id, LeaveStatus status) {
        LeaveRequest leave = new LeaveRequest();
        leave.setId(id);
        leave.setLeaveType(LeaveType.ANNUAL_LEAVE);
        leave.setStartDate(LocalDateTime.of(2026, 6, 1, 9, 0));
        leave.setEndDate(LocalDateTime.of(2026, 6, 2, 18, 0));
        leave.setLeaveDays(2.0);
        leave.setReason("家庭出游");
        leave.setStatus(status);
        return leave;
    }
}

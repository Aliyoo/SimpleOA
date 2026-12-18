package com.example.simpleoa.controller;

import com.example.simpleoa.config.TestSecurityConfig;
import com.example.simpleoa.dto.ApprovalListItemDTO;
import com.example.simpleoa.model.*;
import com.example.simpleoa.security.JwtAuthenticationFilter;
import com.example.simpleoa.security.JwtTokenProvider;
import com.example.simpleoa.service.ApprovalFlowService;
import com.example.simpleoa.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ApprovalFlowController.class)
@Import(TestSecurityConfig.class)
public class ApprovalFlowControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ApprovalFlowService approvalFlowService;

    // Mock security dependencies to prevent JwtAuthenticationFilter instantiation issues
    @MockBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;
    
    @MockBean
    private JwtTokenProvider jwtTokenProvider;
    
    @MockBean
    private UserService userService;

    private User mockUser;
    private User mockApplicant;
    private Project mockProject;

    @BeforeEach
    public void setUp() {
        // 创建模拟用户（审批人）
        mockUser = new User();
        mockUser.setId(1L);
        mockUser.setUsername("approver");
        mockUser.setRealName("审批人");
        mockUser.setRoles(new ArrayList<>()); // 初始化roles字段

        // 创建模拟申请人
        mockApplicant = new User();
        mockApplicant.setId(2L);
        mockApplicant.setUsername("applicant");
        mockApplicant.setRealName("申请人");
        mockApplicant.setRoles(new ArrayList<>()); // 初始化roles字段

        // 创建模拟项目
        mockProject = new Project();
        mockProject.setId(1L);
        mockProject.setName("测试项目");
        when(userService.getUserByUsername("approver")).thenReturn(mockUser);
    }

    @Test
    @WithMockUser(username = "approver", roles = {"USER"})
    public void testGetMyApprovalsWithReimbursement() throws Exception {
        // 创建模拟的报销申请
        ReimbursementRequest reimbursementRequest = new ReimbursementRequest();
        reimbursementRequest.setId(1L);
        reimbursementRequest.setTitle("差旅费报销");
        reimbursementRequest.setTotalAmount(new BigDecimal("1000.00"));
        reimbursementRequest.setApplicant(mockApplicant);
        reimbursementRequest.setProject(mockProject);
        reimbursementRequest.setStatus(ReimbursementStatus.PENDING_MANAGER_APPROVAL);
        reimbursementRequest.setCreateTime(LocalDateTime.now());

        // 创建模拟的审批流程
        ApprovalFlow approvalFlow = new ApprovalFlow();
        approvalFlow.setId(1L);
        approvalFlow.setApprover(mockUser);
        approvalFlow.setReimbursementRequest(reimbursementRequest);
        approvalFlow.setRequestType("REIMBURSEMENT");
        approvalFlow.setStatus("PENDING");
        approvalFlow.setCreateTime(new Date());

        List<ApprovalFlow> mockApprovals = Arrays.asList(approvalFlow);

        // 模拟服务返回
        when(approvalFlowService.getApprovalFlowsByApproverWithFilters(1L, null, null, null, null, null))
                .thenReturn(mockApprovals);

        mockMvc.perform(get("/api/approval/my-approvals")
                        .with(user(mockUser))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].requestType").value("REIMBURSEMENT"))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].reimbursementRequest").exists())
                .andExpect(jsonPath("$[0].reimbursementRequest.title").value("差旅费报销"))
                .andExpect(jsonPath("$[0].reimbursementRequest.totalAmount").value(1000.00))
                .andExpect(jsonPath("$[0].reimbursementRequest.applicant").exists())
                .andExpect(jsonPath("$[0].reimbursementRequest.applicant.username").value("applicant"))
                .andExpect(jsonPath("$[0].reimbursementRequest.applicant.realName").value("申请人"))
                .andExpect(jsonPath("$[0].reimbursementRequest.project").exists())
                .andExpect(jsonPath("$[0].reimbursementRequest.project.name").value("测试项目"));
    }

    @Test
    @WithMockUser(username = "approver", roles = {"USER"})
    public void testGetMyApprovalsWithFilters() throws Exception {
        // 创建模拟的报销申请
        ReimbursementRequest reimbursementRequest = new ReimbursementRequest();
        reimbursementRequest.setId(2L);
        reimbursementRequest.setTitle("办公用品报销");
        reimbursementRequest.setTotalAmount(new BigDecimal("500.00"));
        reimbursementRequest.setApplicant(mockApplicant);
        reimbursementRequest.setProject(mockProject);
        reimbursementRequest.setStatus(ReimbursementStatus.APPROVED);
        reimbursementRequest.setCreateTime(LocalDateTime.now());

        // 创建模拟的审批流程
        ApprovalFlow approvalFlow = new ApprovalFlow();
        approvalFlow.setId(2L);
        approvalFlow.setApprover(mockUser);
        approvalFlow.setReimbursementRequest(reimbursementRequest);
        approvalFlow.setRequestType("REIMBURSEMENT");
        approvalFlow.setStatus("APPROVED");
        approvalFlow.setCreateTime(new Date());

        List<ApprovalFlow> mockApprovals = Arrays.asList(approvalFlow);

        // 模拟服务返回
        when(approvalFlowService.getApprovalFlowsByApproverWithFilters(
                1L, null, null, "REIMBURSEMENT", "APPROVED", null)).thenReturn(mockApprovals);

        // 执行测试
        mockMvc.perform(get("/api/approval/my-approvals")
                        .param("requestType", "REIMBURSEMENT")
                        .param("status", "APPROVED")
                        .with(user(mockUser))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(2))
                .andExpect(jsonPath("$[0].requestType").value("REIMBURSEMENT"))
                .andExpect(jsonPath("$[0].status").value("APPROVED"))
                .andExpect(jsonPath("$[0].reimbursementRequest.title").value("办公用品报销"))
                .andExpect(jsonPath("$[0].reimbursementRequest.totalAmount").value(500.00))
                .andExpect(jsonPath("$[0].reimbursementRequest.applicant.username").value("applicant"));
    }

    @Test
    @WithMockUser(username = "approver", roles = {"USER"})
    public void testGetMyApprovalsPagedReturnsListItems() throws Exception {
        // 列表端点改为返回投影 DTO，JSON 结构与前端取值路径保持一致
        ApprovalListItemDTO item = new ApprovalListItemDTO(
                1L, "REIMBURSEMENT", "PENDING", null,
                new Date(), null, null,
                new ApprovalListItemDTO.WorkTimeRecordItem(9L, null, 8.0, "开发", "接口联调",
                        new ApprovalListItemDTO.UserItem(2L, "申请人", "applicant"),
                        new ApprovalListItemDTO.ProjectItem(1L, "测试项目")),
                null, null,
                new ApprovalListItemDTO.ReimbursementRequestItem(5L, "差旅费报销", new BigDecimal("1000.00"),
                        ReimbursementStatus.PENDING_MANAGER_APPROVAL,
                        new ApprovalListItemDTO.UserItem(2L, "申请人", "applicant"),
                        new ApprovalListItemDTO.ProjectItem(1L, "测试项目")));

        when(approvalFlowService.getApprovalListItemsPaged(1L, null, null, null, null, null, 0, 10))
                .thenReturn(new PageImpl<>(List.of(item), PageRequest.of(0, 10), 1));

        mockMvc.perform(get("/api/approval/my-approvals/paged")
                        .param("page", "0")
                        .param("size", "10")
                        .with(user(mockUser))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(1))
                .andExpect(jsonPath("$.content[0].requestType").value("REIMBURSEMENT"))
                .andExpect(jsonPath("$.content[0].status").value("PENDING"))
                .andExpect(jsonPath("$.content[0].workTimeRecord.project.name").value("测试项目"))
                .andExpect(jsonPath("$.content[0].workTimeRecord.user.realName").value("申请人"))
                .andExpect(jsonPath("$.content[0].workTimeRecord.workType").value("开发"))
                .andExpect(jsonPath("$.content[0].workTimeRecord.description").value("接口联调"))
                .andExpect(jsonPath("$.content[0].reimbursementRequest.title").value("差旅费报销"))
                .andExpect(jsonPath("$.content[0].reimbursementRequest.totalAmount").value(1000.00))
                .andExpect(jsonPath("$.content[0].reimbursementRequest.applicant.realName").value("申请人"))
                .andExpect(jsonPath("$.content[0].reimbursementRequest.status").value("PENDING_MANAGER_APPROVAL"))
                .andExpect(jsonPath("$.totalElements").value(1));

        verify(approvalFlowService).getApprovalListItemsPaged(1L, null, null, null, null, null, 0, 10);
    }

    @Test
    @WithMockUser(username = "approver", roles = {"USER"})
    public void testUpdateApprovalFlowStatus_validAndValidationErrorsAndAccessDenied() throws Exception {
        ApprovalFlow pendingFlow = new ApprovalFlow();
        pendingFlow.setId(10L);
        pendingFlow.setStatus("PENDING");

        ApprovalFlow approvedFlow = new ApprovalFlow();
        approvedFlow.setId(10L);
        approvedFlow.setStatus("APPROVED");

        when(approvalFlowService.getApprovalFlowById(10L)).thenReturn(pendingFlow);
        when(approvalFlowService.updateApprovalFlowStatus(10L, "APPROVED", "同意")).thenReturn(approvedFlow);

        mockMvc.perform(put("/api/approval/10")
                        .param("status", "APPROVED")
                        .param("comment", "同意")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.status").value("APPROVED"));

        mockMvc.perform(put("/api/approval/10")
                        .param("status", "INVALID")
                        .with(csrf()))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/approval/10")
                        .param("status", "APPROVED")
                        .param("comment", "a".repeat(501))
                        .with(csrf()))
                .andExpect(status().isBadRequest());

        ApprovalFlow finalizedFlow = new ApprovalFlow();
        finalizedFlow.setId(11L);
        finalizedFlow.setStatus("APPROVED");
        when(approvalFlowService.getApprovalFlowById(11L)).thenReturn(finalizedFlow);

        mockMvc.perform(put("/api/approval/11")
                        .param("status", "REJECTED")
                        .with(csrf()))
                .andExpect(status().isBadRequest());

        ApprovalFlow unassignedFlow = new ApprovalFlow();
        unassignedFlow.setId(12L);
        unassignedFlow.setStatus("PENDING");
        when(approvalFlowService.getApprovalFlowById(12L)).thenReturn(unassignedFlow);
        when(approvalFlowService.updateApprovalFlowStatus(12L, "APPROVED", null))
                .thenThrow(new AccessDeniedException("只有当前审批人可以处理"));

        mockMvc.perform(put("/api/approval/12")
                        .param("status", "APPROVED")
                        .with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "approver", roles = {"USER"})
    public void testBatchApproveAndBatchReject() throws Exception {
        mockMvc.perform(post("/api/approval/batch-approve")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/approval/batch-reject")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(approvalFlowService);

        when(approvalFlowService.batchUpdateApprovalStatus(List.of(1L, 2L), "APPROVED", "批量同意"))
                .thenReturn(2);
        when(approvalFlowService.batchUpdateApprovalStatus(List.of(3L, 4L), "REJECTED", "批量拒绝"))
                .thenReturn(2);

        mockMvc.perform(post("/api/approval/batch-approve")
                        .param("comment", "批量同意")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[1, 2]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.updatedCount").value(2));

        mockMvc.perform(post("/api/approval/batch-reject")
                        .param("comment", "批量拒绝")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[3, 4]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.updatedCount").value(2));

        verify(approvalFlowService).batchUpdateApprovalStatus(List.of(1L, 2L), "APPROVED", "批量同意");
        verify(approvalFlowService).batchUpdateApprovalStatus(List.of(3L, 4L), "REJECTED", "批量拒绝");
    }
}

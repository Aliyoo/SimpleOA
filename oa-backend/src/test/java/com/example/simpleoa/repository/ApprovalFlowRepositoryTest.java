package com.example.simpleoa.repository;

import com.example.simpleoa.dto.ApprovalListItemDTO;
import com.example.simpleoa.model.ApprovalFlow;
import com.example.simpleoa.model.BusinessTripRequest;
import com.example.simpleoa.model.BusinessTripStatus;
import com.example.simpleoa.model.LeaveRequest;
import com.example.simpleoa.model.LeaveStatus;
import com.example.simpleoa.model.LeaveType;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ReimbursementRequest;
import com.example.simpleoa.model.ReimbursementStatus;
import com.example.simpleoa.model.User;
import com.example.simpleoa.model.WorkTimeRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class ApprovalFlowRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private ApprovalFlowRepository approvalFlowRepository;

    private User approver;
    private ReimbursementRequest reimbursementRequest;

    @BeforeEach
    void setUp() {
        approver = createUser("manager", "项目经理", "manager@example.com");
        User applicant = createUser("applicant", "申请人", "applicant@example.com");

        Project project = new Project();
        project.setName("测试项目");
        project.setManager(approver);
        entityManager.persist(project);

        reimbursementRequest = new ReimbursementRequest();
        reimbursementRequest.setApplicant(applicant);
        reimbursementRequest.setProject(project);
        reimbursementRequest.setTitle("差旅报销");
        reimbursementRequest.setTotalAmount(new BigDecimal("100.00"));
        reimbursementRequest.setStatus(ReimbursementStatus.PENDING_MANAGER_APPROVAL);
        reimbursementRequest.setCreateTime(LocalDateTime.now().minusMinutes(10));
        reimbursementRequest.setUpdateTime(LocalDateTime.now().minusMinutes(1));
        entityManager.persist(reimbursementRequest);

        ApprovalFlow returnedFlow = new ApprovalFlow();
        returnedFlow.setApprover(approver);
        returnedFlow.setReimbursementRequest(reimbursementRequest);
        returnedFlow.setRequestType("REIMBURSEMENT");
        returnedFlow.setStatus("REJECTED");
        returnedFlow.setCreateTime(new Date(1_000L));
        entityManager.persist(returnedFlow);

        ApprovalFlow resubmittedFlow = new ApprovalFlow();
        resubmittedFlow.setApprover(approver);
        resubmittedFlow.setReimbursementRequest(reimbursementRequest);
        resubmittedFlow.setRequestType("REIMBURSEMENT");
        resubmittedFlow.setStatus("PENDING");
        resubmittedFlow.setCreateTime(new Date(2_000L));
        entityManager.persist(resubmittedFlow);

        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void findByApproverIdWithFilters_shouldOnlyReturnLatestReimbursementFlow() {
        List<ApprovalFlow> flows = approvalFlowRepository.findByApproverIdWithFilters(
                approver.getId(), null, null, "REIMBURSEMENT", null, null);

        assertThat(flows).hasSize(1);
        assertThat(flows.get(0).getStatus()).isEqualTo("PENDING");
        assertThat(flows.get(0).getReimbursementRequest().getId()).isEqualTo(reimbursementRequest.getId());
    }

    @Test
    void findByApproverIdWithFiltersPaged_shouldCountOnlyLatestReimbursementFlow() {
        Page<ApprovalFlow> page = approvalFlowRepository.findByApproverIdWithFiltersPaged(
                approver.getId(),
                null,
                null,
                "REIMBURSEMENT",
                null,
                null,
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "createTime")));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).hasSize(1);
        assertThat(page.getContent().get(0).getStatus()).isEqualTo("PENDING");
    }

    @Test
    void findApprovalListItemsPaged_shouldOnlyReturnLatestReimbursementFlow() {
        Page<ApprovalListItemDTO> page = approvalFlowRepository.findApprovalListItemsPaged(
                approver.getId(), null, null, "REIMBURSEMENT", null, null, PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(1);
        assertThat(page.getContent()).hasSize(1);
        ApprovalListItemDTO item = page.getContent().get(0);
        assertThat(item.getStatus()).isEqualTo("PENDING");
        assertThat(item.getReimbursementRequest()).isNotNull();
        assertThat(item.getReimbursementRequest().getId()).isEqualTo(reimbursementRequest.getId());
    }

    @Test
    void findApprovalListItemsPaged_shouldFilterByProjectIdOnlyForWorktime() {
        User applicant = createUser("emp1", "员工一", "emp1@example.com");

        Project projectA = persistProject("项目A");
        Project projectB = persistProject("项目B");

        persistWorkTimeFlow(applicant, projectA, new Date(3_000L));
        persistWorkTimeFlow(applicant, projectB, new Date(4_000L));

        entityManager.flush();
        entityManager.clear();

        // projectId 只命中该项目的工时审批
        Page<ApprovalListItemDTO> page = approvalFlowRepository.findApprovalListItemsPaged(
                approver.getId(), null, null, null, null, projectA.getId(), PageRequest.of(0, 10));

        assertThat(page.getContent()).hasSize(1);
        ApprovalListItemDTO item = page.getContent().get(0);
        assertThat(item.getRequestType()).isEqualTo("WORKTIME");
        assertThat(item.getWorkTimeRecord().getProject().getName()).isEqualTo("项目A");
        assertThat(item.getWorkTimeRecord().getWorkType()).isEqualTo("开发");
        assertThat(item.getWorkTimeRecord().getDescription()).isEqualTo("接口联调");

        // projectId 为 null 时不过滤，工时与报销行都在
        Page<ApprovalListItemDTO> all = approvalFlowRepository.findApprovalListItemsPaged(
                approver.getId(), null, null, null, null, null, PageRequest.of(0, 10));
        assertThat(all.getTotalElements()).isEqualTo(3); // 2 条工时 + 1 条报销（去重后）
    }

    @Test
    void findApprovalListItemsPaged_shouldFilterByRequestTypeStatusAndDate() {
        // 状态过滤：PENDING 只剩最新报销流程，REJECTED 的旧流程已被去重规则排除
        Page<ApprovalListItemDTO> pendingOnly = approvalFlowRepository.findApprovalListItemsPaged(
                approver.getId(), null, null, null, "PENDING", null, PageRequest.of(0, 10));
        assertThat(pendingOnly.getContent()).hasSize(1);
        assertThat(pendingOnly.getContent().get(0).getStatus()).isEqualTo("PENDING");

        Page<ApprovalListItemDTO> rejectedOnly = approvalFlowRepository.findApprovalListItemsPaged(
                approver.getId(), null, null, null, "REJECTED", null, PageRequest.of(0, 10));
        assertThat(rejectedOnly.getContent()).isEmpty();

        // requestType 过滤
        Page<ApprovalListItemDTO> leaves = approvalFlowRepository.findApprovalListItemsPaged(
                approver.getId(), null, null, "LEAVE", null, null, PageRequest.of(0, 10));
        assertThat(leaves.getContent()).isEmpty();

        // 日期过滤：只保留 createTime >= 1500 的记录
        Page<ApprovalListItemDTO> ranged = approvalFlowRepository.findApprovalListItemsPaged(
                approver.getId(), new Date(1_500L), null, null, null, null, PageRequest.of(0, 10));
        assertThat(ranged.getContent()).hasSize(1);
        assertThat(ranged.getContent().get(0).getStatus()).isEqualTo("PENDING");
    }

    @Test
    void findApprovalListItemsPaged_shouldAssembleNestedFields() {
        User applicant = createUser("emp2", "员工二", "emp2@example.com");
        Project project = persistProject("嵌套项目");

        LeaveRequest leaveRequest = new LeaveRequest();
        leaveRequest.setApplicant(applicant);
        leaveRequest.setProject(project);
        leaveRequest.setLeaveType(LeaveType.ANNUAL_LEAVE);
        leaveRequest.setStatus(LeaveStatus.PENDING_MANAGER_APPROVAL);
        leaveRequest.setStartDate(LocalDateTime.of(2025, 2, 1, 9, 0));
        leaveRequest.setEndDate(LocalDateTime.of(2025, 2, 3, 18, 0));
        leaveRequest.setReason("回家过年");
        leaveRequest.setLeaveDays(3.0);
        leaveRequest.setComment("注意交接工作");
        entityManager.persist(leaveRequest);

        ApprovalFlow leaveFlow = new ApprovalFlow();
        leaveFlow.setApprover(approver);
        leaveFlow.setLeaveRequest(leaveRequest);
        leaveFlow.setRequestType("LEAVE");
        leaveFlow.setStatus("PENDING");
        leaveFlow.setCreateTime(new Date(5_000L));
        entityManager.persist(leaveFlow);

        BusinessTripRequest tripRequest = new BusinessTripRequest();
        tripRequest.setApplicant(applicant);
        tripRequest.setDestination("上海");
        tripRequest.setStartDate(LocalDate.of(2025, 3, 1));
        tripRequest.setEndDate(LocalDate.of(2025, 3, 3));
        tripRequest.setStatus(BusinessTripStatus.PENDING);
        tripRequest.setPurpose("客户拜访");
        tripRequest.setDays(3);
        entityManager.persist(tripRequest);

        ApprovalFlow tripFlow = new ApprovalFlow();
        tripFlow.setApprover(approver);
        tripFlow.setBusinessTripRequest(tripRequest);
        tripFlow.setRequestType("BUSINESS_TRIP");
        tripFlow.setStatus("PENDING");
        tripFlow.setCreateTime(new Date(6_000L));
        entityManager.persist(tripFlow);

        entityManager.flush();
        entityManager.clear();

        Page<ApprovalListItemDTO> leavePage = approvalFlowRepository.findApprovalListItemsPaged(
                approver.getId(), null, null, "LEAVE", null, null, PageRequest.of(0, 10));
        assertThat(leavePage.getContent()).hasSize(1);
        ApprovalListItemDTO leaveItem = leavePage.getContent().get(0);
        assertThat(leaveItem.getLeaveRequest()).isNotNull();
        assertThat(leaveItem.getLeaveRequest().getLeaveType()).isEqualTo(LeaveType.ANNUAL_LEAVE);
        assertThat(leaveItem.getLeaveRequest().getStatus()).isEqualTo(LeaveStatus.PENDING_MANAGER_APPROVAL);
        assertThat(leaveItem.getLeaveRequest().getProjectId()).isEqualTo(project.getId());
        assertThat(leaveItem.getLeaveRequest().getProjectName()).isEqualTo("嵌套项目");
        assertThat(leaveItem.getLeaveRequest().getApplicant().getRealName()).isEqualTo("员工二");
        assertThat(leaveItem.getLeaveRequest().getApplicant().getUsername()).isEqualTo("emp2");
        assertThat(leaveItem.getLeaveRequest().getLeaveDays()).isEqualTo(3.0);
        assertThat(leaveItem.getLeaveRequest().getReason()).isEqualTo("回家过年");
        assertThat(leaveItem.getLeaveRequest().getComment()).isEqualTo("注意交接工作");

        Page<ApprovalListItemDTO> tripPage = approvalFlowRepository.findApprovalListItemsPaged(
                approver.getId(), null, null, "BUSINESS_TRIP", null, null, PageRequest.of(0, 10));
        assertThat(tripPage.getContent()).hasSize(1);
        ApprovalListItemDTO tripItem = tripPage.getContent().get(0);
        assertThat(tripItem.getBusinessTripRequest()).isNotNull();
        assertThat(tripItem.getBusinessTripRequest().getDestination()).isEqualTo("上海");
        assertThat(tripItem.getBusinessTripRequest().getStatus()).isEqualTo(BusinessTripStatus.PENDING);
        assertThat(tripItem.getBusinessTripRequest().getReason()).isEqualTo("客户拜访");
        assertThat(tripItem.getBusinessTripRequest().getDays()).isEqualTo(3);
        assertThat(tripItem.getBusinessTripRequest().getApplicant().getRealName()).isEqualTo("员工二");
    }

    @Test
    void findApprovalListItemsPaged_shouldKeepRowsWithoutProject() {
        User applicant = createUser("emp3", "员工三", "emp3@example.com");

        // 不关联项目的请假单
        LeaveRequest leaveRequest = new LeaveRequest();
        leaveRequest.setApplicant(applicant);
        leaveRequest.setLeaveType(LeaveType.SICK_LEAVE);
        leaveRequest.setStatus(LeaveStatus.PENDING_MANAGER_APPROVAL);
        leaveRequest.setStartDate(LocalDateTime.of(2025, 3, 1, 9, 0));
        leaveRequest.setEndDate(LocalDateTime.of(2025, 3, 1, 18, 0));
        leaveRequest.setReason("感冒");
        leaveRequest.setLeaveDays(1.0);
        entityManager.persist(leaveRequest);

        ApprovalFlow leaveFlow = new ApprovalFlow();
        leaveFlow.setApprover(approver);
        leaveFlow.setLeaveRequest(leaveRequest);
        leaveFlow.setRequestType("LEAVE");
        leaveFlow.setStatus("PENDING");
        leaveFlow.setCreateTime(new Date(6_000L));
        entityManager.persist(leaveFlow);

        // 不关联项目的报销单
        ReimbursementRequest reimbNoProject = new ReimbursementRequest();
        reimbNoProject.setApplicant(applicant);
        reimbNoProject.setTitle("无项目报销");
        reimbNoProject.setTotalAmount(new BigDecimal("50.00"));
        reimbNoProject.setStatus(ReimbursementStatus.PENDING_MANAGER_APPROVAL);
        reimbNoProject.setCreateTime(LocalDateTime.now());
        entityManager.persist(reimbNoProject);

        ApprovalFlow reimbFlow = new ApprovalFlow();
        reimbFlow.setApprover(approver);
        reimbFlow.setReimbursementRequest(reimbNoProject);
        reimbFlow.setRequestType("REIMBURSEMENT");
        reimbFlow.setStatus("PENDING");
        reimbFlow.setCreateTime(new Date(7_000L));
        entityManager.persist(reimbFlow);

        entityManager.flush();
        entityManager.clear();

        Page<ApprovalListItemDTO> page = approvalFlowRepository.findApprovalListItemsPaged(
                approver.getId(), null, null, null, null, null, PageRequest.of(0, 10));

        // setUp 的报销去重后剩 1 条 + 无项目请假 1 条 + 无项目报销 1 条
        assertThat(page.getTotalElements()).isEqualTo(3);
        assertThat(page.getContent()).anySatisfy(item -> {
            assertThat(item.getRequestType()).isEqualTo("LEAVE");
            assertThat(item.getLeaveRequest().getProjectId()).isNull();
            assertThat(item.getLeaveRequest().getProjectName()).isNull();
        });
        assertThat(page.getContent()).anySatisfy(item -> {
            assertThat(item.getRequestType()).isEqualTo("REIMBURSEMENT");
            assertThat(item.getReimbursementRequest().getTitle()).isEqualTo("无项目报销");
            assertThat(item.getReimbursementRequest().getProject()).isNull();
        });
    }

    private Project persistProject(String name) {
        Project project = new Project();
        project.setName(name);
        project.setManager(approver);
        entityManager.persist(project);
        return project;
    }

    private void persistWorkTimeFlow(User applicant, Project project, Date createTime) {
        WorkTimeRecord record = new WorkTimeRecord();
        record.setUser(applicant);
        record.setProject(project);
        record.setDate(LocalDate.of(2025, 1, 10));
        record.setHours(8.0);
        record.setWorkType("开发");
        record.setDescription("接口联调");
        entityManager.persist(record);

        ApprovalFlow flow = new ApprovalFlow();
        flow.setApprover(approver);
        flow.setWorkTimeRecord(record);
        flow.setRequestType("WORKTIME");
        flow.setStatus("PENDING");
        flow.setCreateTime(createTime);
        entityManager.persist(flow);
    }

    private User createUser(String username, String realName, String email) {
        User user = new User();
        user.setUsername(username);
        user.setRealName(realName);
        user.setPassword("password");
        user.setEmail(email);
        user.setRoles(Collections.emptyList());
        entityManager.persist(user);
        return user;
    }
}

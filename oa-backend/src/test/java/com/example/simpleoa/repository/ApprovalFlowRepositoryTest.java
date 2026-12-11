package com.example.simpleoa.repository;

import com.example.simpleoa.model.ApprovalFlow;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ReimbursementRequest;
import com.example.simpleoa.model.ReimbursementStatus;
import com.example.simpleoa.model.User;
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

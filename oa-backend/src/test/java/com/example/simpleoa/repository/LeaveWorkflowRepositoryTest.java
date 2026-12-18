package com.example.simpleoa.repository;

import com.example.simpleoa.converter.LeaveStatusConverter;
import com.example.simpleoa.model.ApprovalFlow;
import com.example.simpleoa.model.LeaveBalance;
import com.example.simpleoa.model.LeaveBalanceAdjustment;
import com.example.simpleoa.model.LeaveRequest;
import com.example.simpleoa.model.LeaveStatus;
import com.example.simpleoa.model.LeaveType;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(properties = "spring.datasource.url=jdbc:h2:mem:leave_workflow_repo_test;DB_CLOSE_DELAY=-1;MODE=MySQL;NON_KEYWORDS=YEAR")
class LeaveWorkflowRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private ApprovalFlowRepository approvalFlowRepository;

    @Autowired
    private LeaveRepository leaveRepository;

    @Autowired
    private LeaveBalanceRepository leaveBalanceRepository;

    @Autowired
    private LeaveBalanceAdjustmentRepository adjustmentRepository;

    @Autowired
    private UserRepository userRepository;

    private User applicant;
    private User manager;
    private LeaveRequest pendingLeave;
    private LeaveRequest approvedLeave;
    private ApprovalFlow pendingFlow;

    @BeforeEach
    void setUp() {
        Role staffRole = new Role();
        staffRole.setName("ROLE_USER");
        entityManager.persist(staffRole);

        Role managerRole = new Role();
        managerRole.setName("ROLE_MANAGER");
        entityManager.persist(managerRole);

        applicant = createUser("leave-applicant", "申请人", "applicant@test.com", "R&D", List.of(staffRole));
        manager = createUser("leave-manager", "研发经理", "manager@test.com", "R&D", List.of(managerRole));

        approvedLeave = new LeaveRequest();
        approvedLeave.setApplicant(applicant);
        approvedLeave.setLeaveType(LeaveType.ANNUAL_LEAVE);
        approvedLeave.setStartDate(LocalDateTime.of(2026, 6, 10, 9, 0));
        approvedLeave.setEndDate(LocalDateTime.of(2026, 6, 12, 18, 0));
        approvedLeave.setLeaveDays(3.0);
        approvedLeave.setReason("年假");
        approvedLeave.setStatus(LeaveStatus.APPROVED);
        entityManager.persist(approvedLeave);

        pendingLeave = new LeaveRequest();
        pendingLeave.setApplicant(applicant);
        pendingLeave.setLeaveType(LeaveType.SICK_LEAVE);
        pendingLeave.setStartDate(LocalDateTime.of(2026, 7, 1, 9, 0));
        pendingLeave.setEndDate(LocalDateTime.of(2026, 7, 2, 18, 0));
        pendingLeave.setLeaveDays(2.0);
        pendingLeave.setReason("病假");
        pendingLeave.setStatus(LeaveStatus.PENDING_MANAGER_APPROVAL);
        entityManager.persist(pendingLeave);

        ApprovalFlow completedFlow = new ApprovalFlow();
        completedFlow.setLeaveRequest(pendingLeave);
        completedFlow.setApprover(manager);
        completedFlow.setRequestType("LEAVE");
        completedFlow.setStatus("APPROVED");
        completedFlow.setCreateTime(new Date(1_000L));
        entityManager.persist(completedFlow);

        pendingFlow = new ApprovalFlow();
        pendingFlow.setLeaveRequest(pendingLeave);
        pendingFlow.setApprover(manager);
        pendingFlow.setRequestType("LEAVE");
        pendingFlow.setStatus("PENDING");
        pendingFlow.setCreateTime(new Date(2_000L));
        entityManager.persist(pendingFlow);

        LeaveBalance balance = new LeaveBalance();
        balance.setUser(applicant);
        balance.setYear(2026);
        balance.setLeaveType(LeaveType.ANNUAL_LEAVE);
        balance.setTotalDays(10);
        balance.setUsedDays(3);
        balance.calculateRemainingDays();
        entityManager.persist(balance);

        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void approvalFlowLockingQueriesReturnPendingNodesOnly() {
        Optional<ApprovalFlow> locked = approvalFlowRepository.findByIdForUpdate(pendingFlow.getId());
        assertThat(locked).isPresent();
        assertThat(locked.get().getStatus()).isEqualTo("PENDING");

        List<ApprovalFlow> pendingForLeave =
                approvalFlowRepository.findPendingByLeaveRequestIdForUpdate(pendingLeave.getId());
        assertThat(pendingForLeave).hasSize(1);
        assertThat(pendingForLeave.get(0).getId()).isEqualTo(pendingFlow.getId());
    }

    @Test
    void leaveRepositoryLockingOverlapAndStatusQueriesWorkAgainstH2() {
        assertThat(leaveRepository.findByIdForUpdate(pendingLeave.getId())).isPresent();

        // Inclusive overlap on end boundary of approvedLeave (2026-06-12 18:00)
        List<LeaveRequest> overlapping = leaveRepository.findOverlappingLeaves(
                LocalDateTime.of(2026, 6, 12, 18, 0),
                LocalDateTime.of(2026, 6, 15, 18, 0),
                LeaveStatus.APPROVED);
        assertThat(overlapping).extracting(LeaveRequest::getId).containsExactly(approvedLeave.getId());

        // Non-overlapping date range
        List<LeaveRequest> nonOverlapping = leaveRepository.findOverlappingLeaves(
                LocalDateTime.of(2026, 6, 13, 9, 0),
                LocalDateTime.of(2026, 6, 15, 18, 0),
                LeaveStatus.APPROVED);
        assertThat(nonOverlapping).isEmpty();

        List<LeaveRequest> byStatuses = leaveRepository.findByApplicantIdAndStatusIn(
                applicant.getId(), List.of(LeaveStatus.PENDING_MANAGER_APPROVAL));
        assertThat(byStatuses).extracting(LeaveRequest::getId).containsExactly(pendingLeave.getId());
    }

    @Test
    void leaveBalanceAndAdjustmentRepositoriesPersistAndQueryCorrectly() {
        Optional<LeaveBalance> lockedBalance = leaveBalanceRepository.findByUserIdAndYearAndLeaveTypeForUpdate(
                applicant.getId(), 2026, LeaveType.ANNUAL_LEAVE);
        assertThat(lockedBalance).isPresent();
        assertThat(lockedBalance.get().getRemainingDays()).isEqualTo(7);

        Integer remaining = leaveBalanceRepository.getRemainingDays(
                applicant.getId(), 2026, LeaveType.ANNUAL_LEAVE);
        assertThat(remaining).isEqualTo(7);

        LeaveBalanceAdjustment adjustment = LeaveBalanceAdjustment.builder()
                .userId(applicant.getId())
                .year(2026)
                .leaveType(LeaveType.ANNUAL_LEAVE.name())
                .adjustmentType("INCREASE")
                .adjustmentDays(BigDecimal.valueOf(2))
                .beforeTotalDays(BigDecimal.valueOf(10))
                .afterTotalDays(BigDecimal.valueOf(12))
                .beforeRemainingDays(BigDecimal.valueOf(7))
                .afterRemainingDays(BigDecimal.valueOf(9))
                .reason("年终调休补发")
                .approvedBy(manager.getId())
                .approvedAt(LocalDateTime.now())
                .createdBy(manager.getId())
                .build();
        LeaveBalanceAdjustment savedAdjustment = adjustmentRepository.save(adjustment);
        entityManager.flush();

        assertThat(savedAdjustment.getId()).isNotNull();
        assertThat(savedAdjustment.getCreatedAt()).isNotNull();
        assertThat(adjustmentRepository.countByUserIdAndYear(applicant.getId(), 2026)).isEqualTo(1L);
    }

    @Test
    void userRepositoryLockingAndDepartmentRoleQueriesWorkAgainstH2() {
        assertThat(userRepository.findByIdForUpdate(applicant.getId())).isPresent();

        List<User> deptManagers = userRepository.findByDepartmentAndRoles_Name("R&D", "ROLE_MANAGER");
        assertThat(deptManagers).extracting(User::getId).containsExactly(manager.getId());
    }

    @Test
    void leaveRequestWithProjectAndLeaderStatusPersistsAndFetchesEagerly() {
        Project project = new Project();
        project.setName("智慧园区一期");
        project.setManager(manager);
        entityManager.persist(project);

        LeaveRequest projectLeave = new LeaveRequest();
        projectLeave.setApplicant(applicant);
        projectLeave.setProject(project);
        projectLeave.setLeaveType(LeaveType.ANNUAL_LEAVE);
        projectLeave.setStartDate(LocalDateTime.of(2026, 8, 1, 9, 0));
        projectLeave.setEndDate(LocalDateTime.of(2026, 8, 2, 18, 0));
        projectLeave.setLeaveDays(2.0);
        projectLeave.setReason("项目制请假");
        projectLeave.setStatus(LeaveStatus.PENDING_LEADER_APPROVAL);
        entityManager.persist(projectLeave);

        ApprovalFlow leaderFlow = new ApprovalFlow();
        leaderFlow.setLeaveRequest(projectLeave);
        leaderFlow.setApprover(manager);
        leaderFlow.setRequestType("LEAVE");
        leaderFlow.setStatus("PENDING");
        leaderFlow.setCreateTime(new Date(3_000L));
        entityManager.persist(leaderFlow);

        entityManager.flush();
        entityManager.clear();

        List<LeaveRequest> leaves = leaveRepository.findByApplicantId(applicant.getId());
        LeaveRequest loaded = leaves.stream()
                .filter(lr -> lr.getId().equals(projectLeave.getId()))
                .findFirst()
                .orElseThrow();
        assertThat(loaded.getStatus()).isEqualTo(LeaveStatus.PENDING_LEADER_APPROVAL);
        assertThat(loaded.getProjectId()).isEqualTo(project.getId());
        assertThat(loaded.getProjectName()).isEqualTo("智慧园区一期");

        List<ApprovalFlow> approverFlows = approvalFlowRepository.findByApproverIdWithDetails(manager.getId());
        ApprovalFlow loadedFlow = approverFlows.stream()
                .filter(f -> f.getId().equals(leaderFlow.getId()))
                .findFirst()
                .orElseThrow();
        assertThat(loadedFlow.getLeaveRequest().getProjectName()).isEqualTo("智慧园区一期");

        LeaveStatusConverter converter = new LeaveStatusConverter();
        assertThat(converter.convertToEntityAttribute("待领导审批")).isEqualTo(LeaveStatus.PENDING_LEADER_APPROVAL);
    }

    private User createUser(String username, String realName, String email, String department, List<Role> roles) {
        User u = new User();
        u.setUsername(username);
        u.setRealName(realName);
        u.setPassword("password");
        u.setEmail(email);
        u.setDepartment(department);
        u.setEnabled(1);
        u.setRoles(roles);
        entityManager.persist(u);
        return u;
    }
}

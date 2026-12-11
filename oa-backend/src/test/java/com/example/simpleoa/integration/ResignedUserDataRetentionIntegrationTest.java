package com.example.simpleoa.integration;

import com.example.simpleoa.model.*;
import com.example.simpleoa.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 离职用户历史数据保留集成测试
 * Feature: personnel-management-enhancement, Property 3: 离职用户历史数据保留
 * Validates: Requirements 1.3, 2.1
 */
@DataJpaTest
@ActiveProfiles("test")
class ResignedUserDataRetentionIntegrationTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private LeaveRequestRepository leaveRequestRepository;

    @Autowired
    private BusinessTripRequestRepository businessTripRequestRepository;

    @Autowired
    private ReimbursementRequestRepository reimbursementRequestRepository;

    @Autowired
    private WorkTimeRecordRepository workTimeRecordRepository;

    /**
     * Property 3: 离职用户历史数据保留 - 请假记录保留
     * For any User marked as RESIGNED, all associated leave requests SHALL remain intact and queryable.
     */
    @Test
    void resignedUserLeaveRequestsAreRetained() {
        // 创建一个活跃用户
        User user = createUser("testuser", PersonnelStatus.ACTIVE);
        entityManager.persist(user);
        entityManager.flush();

        // 创建请假记录
        LeaveRequest leaveRequest = new LeaveRequest();
        leaveRequest.setApplicant(user);
        leaveRequest.setLeaveType(LeaveType.ANNUAL_LEAVE);
        leaveRequest.setStartDate(LocalDateTime.now());
        leaveRequest.setEndDate(LocalDateTime.now().plusDays(1));
        leaveRequest.setLeaveDays(1.0);
        leaveRequest.setReason("测试请假");
        leaveRequest.setStatus(LeaveStatus.APPROVED);
        leaveRequest.setCreateTime(LocalDateTime.now());
        entityManager.persist(leaveRequest);
        entityManager.flush();

        Long leaveRequestId = leaveRequest.getId();

        // 将用户标记为离职
        user.setPersonnelStatus(PersonnelStatus.RESIGNED);
        user.setResignationDate(java.sql.Date.valueOf(LocalDate.now()));
        user.setResignationReason("测试离职");
        entityManager.merge(user);
        entityManager.flush();
        entityManager.clear();

        // 验证请假记录仍然存在且可查询
        LeaveRequest foundLeaveRequest = leaveRequestRepository.findById(leaveRequestId).orElse(null);
        assertNotNull(foundLeaveRequest, "离职用户的请假记录应该保留");
        assertEquals(user.getId(), foundLeaveRequest.getApplicant().getId(), "请假记录应关联到正确的用户");

        // 验证可以通过用户ID查询到请假记录
        List<LeaveRequest> userLeaveRequests = leaveRequestRepository.findByUserId(user.getId());
        assertFalse(userLeaveRequests.isEmpty(), "应该能查询到离职用户的请假记录");
        assertEquals(1, userLeaveRequests.size(), "应该有1条请假记录");
    }

    /**
     * Property 3: 离职用户历史数据保留 - 出差记录保留
     * For any User marked as RESIGNED, all associated business trip requests SHALL remain intact and queryable.
     */
    @Test
    void resignedUserBusinessTripRequestsAreRetained() {
        // 创建一个活跃用户
        User user = createUser("testuser", PersonnelStatus.ACTIVE);
        entityManager.persist(user);
        entityManager.flush();

        // 创建出差记录
        BusinessTripRequest businessTripRequest = new BusinessTripRequest();
        businessTripRequest.setApplicant(user);
        businessTripRequest.setDestination("北京");
        businessTripRequest.setStartDate(LocalDate.now());
        businessTripRequest.setEndDate(LocalDate.now().plusDays(1));
        businessTripRequest.setStartTime(LocalDateTime.now());
        businessTripRequest.setEndTime(LocalDateTime.now().plusDays(1));
        businessTripRequest.setPurpose("测试出差");
        businessTripRequest.setStatus(BusinessTripStatus.APPROVED);
        entityManager.persist(businessTripRequest);
        entityManager.flush();

        Long businessTripRequestId = businessTripRequest.getId();

        // 将用户标记为离职
        user.setPersonnelStatus(PersonnelStatus.RESIGNED);
        user.setResignationDate(java.sql.Date.valueOf(LocalDate.now()));
        user.setResignationReason("测试离职");
        entityManager.merge(user);
        entityManager.flush();
        entityManager.clear();

        // 验证出差记录仍然存在且可查询
        BusinessTripRequest foundBusinessTripRequest = businessTripRequestRepository.findById(businessTripRequestId).orElse(null);
        assertNotNull(foundBusinessTripRequest, "离职用户的出差记录应该保留");
        assertEquals(user.getId(), foundBusinessTripRequest.getApplicant().getId(), "出差记录应关联到正确的用户");

        // 验证可以通过用户ID查询到出差记录
        List<BusinessTripRequest> userBusinessTripRequests = businessTripRequestRepository.findByApplicantId(user.getId());
        assertFalse(userBusinessTripRequests.isEmpty(), "应该能查询到离职用户的出差记录");
        assertEquals(1, userBusinessTripRequests.size(), "应该有1条出差记录");
    }

    /**
     * Property 3: 离职用户历史数据保留 - 报销记录保留
     * For any User marked as RESIGNED, all associated reimbursement requests SHALL remain intact and queryable.
     */
    @Test
    void resignedUserReimbursementRequestsAreRetained() {
        // 创建一个活跃用户
        User user = createUser("testuser", PersonnelStatus.ACTIVE);
        entityManager.persist(user);
        entityManager.flush();

        // 创建报销记录
        ReimbursementRequest reimbursementRequest = new ReimbursementRequest();
        reimbursementRequest.setApplicant(user);
        reimbursementRequest.setTitle("测试报销");
        reimbursementRequest.setTotalAmount(java.math.BigDecimal.valueOf(100.00));
        reimbursementRequest.setStatus(ReimbursementStatus.APPROVED);
        reimbursementRequest.setCreateTime(LocalDateTime.now());
        entityManager.persist(reimbursementRequest);
        entityManager.flush();

        Long reimbursementRequestId = reimbursementRequest.getId();

        // 将用户标记为离职
        user.setPersonnelStatus(PersonnelStatus.RESIGNED);
        user.setResignationDate(java.sql.Date.valueOf(LocalDate.now()));
        user.setResignationReason("测试离职");
        entityManager.merge(user);
        entityManager.flush();
        entityManager.clear();

        // 验证报销记录仍然存在且可查询
        ReimbursementRequest foundReimbursementRequest = reimbursementRequestRepository.findById(reimbursementRequestId).orElse(null);
        assertNotNull(foundReimbursementRequest, "离职用户的报销记录应该保留");
        assertEquals(user.getId(), foundReimbursementRequest.getApplicant().getId(), "报销记录应关联到正确的用户");

        // 验证可以通过用户ID查询到报销记录(使用分页)
        var userReimbursementRequests = reimbursementRequestRepository.findByApplicantId(user.getId(), PageRequest.of(0, 10));
        assertFalse(userReimbursementRequests.isEmpty(), "应该能查询到离职用户的报销记录");
        assertEquals(1, userReimbursementRequests.getTotalElements(), "应该有1条报销记录");
    }

    /**
     * Property 3: 离职用户历史数据保留 - 工时记录保留
     * For any User marked as RESIGNED, all associated work time records SHALL remain intact and queryable.
     */
    @Test
    void resignedUserWorkTimeRecordsAreRetained() {
        // 创建一个活跃用户
        User user = createUser("testuser", PersonnelStatus.ACTIVE);
        entityManager.persist(user);
        
        // 创建项目
        Project project = new Project();
        project.setName("测试项目");
        project.setStatus(ProjectStatus.IN_PROGRESS);
        entityManager.persist(project);
        entityManager.flush();

        // 创建工时记录
        WorkTimeRecord workTimeRecord = new WorkTimeRecord();
        workTimeRecord.setUser(user);
        workTimeRecord.setProject(project);
        workTimeRecord.setDate(LocalDate.now());
        workTimeRecord.setHours(8.0);
        workTimeRecord.setDescription("测试工时");
        workTimeRecord.setWorkType("开发");
        workTimeRecord.setApproved(true);
        entityManager.persist(workTimeRecord);
        entityManager.flush();

        Long workTimeRecordId = workTimeRecord.getId();

        // 将用户标记为离职
        user.setPersonnelStatus(PersonnelStatus.RESIGNED);
        user.setResignationDate(java.sql.Date.valueOf(LocalDate.now()));
        user.setResignationReason("测试离职");
        entityManager.merge(user);
        entityManager.flush();
        entityManager.clear();

        // 验证工时记录仍然存在且可查询
        WorkTimeRecord foundWorkTimeRecord = workTimeRecordRepository.findById(workTimeRecordId).orElse(null);
        assertNotNull(foundWorkTimeRecord, "离职用户的工时记录应该保留");
        assertEquals(user.getId(), foundWorkTimeRecord.getUser().getId(), "工时记录应关联到正确的用户");

        // 验证可以通过用户查询到工时记录
        List<WorkTimeRecord> userWorkTimeRecords = workTimeRecordRepository.findByUser(user);
        assertFalse(userWorkTimeRecords.isEmpty(), "应该能查询到离职用户的工时记录");
        assertEquals(1, userWorkTimeRecords.size(), "应该有1条工时记录");
    }

    // 辅助方法：创建用户
    private User createUser(String username, PersonnelStatus status) {
        User user = new User();
        user.setUsername(username + System.nanoTime());
        user.setRealName("Test User");
        user.setEmail(username + System.nanoTime() + "@test.com");
        user.setPassword("password");
        user.setEnabled(1);
        user.setPersonnelStatus(status);
        return user;
    }
}

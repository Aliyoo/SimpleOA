package com.example.simpleoa.integration;

import com.example.simpleoa.dto.PersonnelFilterDTO;
import com.example.simpleoa.model.*;
import com.example.simpleoa.repository.*;
import com.example.simpleoa.service.PersonnelSelectionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 历史查询包含离职用户集成测试
 * Feature: personnel-management-enhancement, Property 4: 历史查询包含离职用户记录
 * Validates: Requirements 2.2
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class HistoricalQueryIncludesResignedUsersTest {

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

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private PersonnelSelectionService personnelSelectionService;

    @Autowired
    private CacheManager cacheManager;

    @BeforeEach
    void clearPersonnelFilterCache() {
        Cache cache = cacheManager.getCache("user:filter");
        if (cache != null) {
            try {
                cache.clear();
            } catch (RuntimeException ignored) {
                // 测试环境未启动 Redis 时，缓存注解会按配置降级为直接查询
            }
        }
    }

    /**
     * Property 4: 历史查询包含离职用户记录 - 人员筛选器测试
     * For any historical data query with includeResigned=true, 
     * the result set SHALL include records associated with RESIGNED users.
     */
    @Test
    void filterUsersWithIncludeResignedTrueReturnsResignedUsers() {
        // 创建活跃用户
        User activeUser = createUser("active_user", PersonnelStatus.ACTIVE);
        final User savedActiveUser = userRepository.save(activeUser);

        // 创建离职用户
        User resignedUser = createUser("resigned_user", PersonnelStatus.RESIGNED);
        resignedUser.setResignationDate(java.sql.Date.valueOf(LocalDate.now().minusDays(30)));
        resignedUser.setResignationReason("个人原因");
        final User savedResignedUser = userRepository.save(resignedUser);

        // 测试1: includeResigned=false（默认），不应包含离职用户
        PersonnelFilterDTO filterExcludeResigned = new PersonnelFilterDTO();
        filterExcludeResigned.setIncludeResigned(false);
        List<User> usersExcludingResigned = personnelSelectionService.filterUsers(filterExcludeResigned);
        
        assertTrue(usersExcludingResigned.stream().anyMatch(u -> u.getId().equals(savedActiveUser.getId())),
                "筛选结果应包含活跃用户");
        assertFalse(usersExcludingResigned.stream().anyMatch(u -> u.getId().equals(savedResignedUser.getId())),
                "默认筛选不应包含离职用户");

        // 测试2: includeResigned=true，应包含离职用户
        PersonnelFilterDTO filterIncludeResigned = new PersonnelFilterDTO();
        filterIncludeResigned.setIncludeResigned(true);
        List<User> usersIncludingResigned = personnelSelectionService.filterUsers(filterIncludeResigned);
        
        assertTrue(usersIncludingResigned.stream().anyMatch(u -> u.getId().equals(savedActiveUser.getId())),
                "筛选结果应包含活跃用户");
        assertTrue(usersIncludingResigned.stream().anyMatch(u -> u.getId().equals(savedResignedUser.getId())),
                "includeResigned=true时应包含离职用户");
    }

    /**
     * Property 4: 历史查询包含离职用户记录 - 请假记录查询测试
     * Each record SHALL indicate the user's current status.
     */
    @Test
    void leaveRequestQueryIncludesResignedUserWithStatusIndication() {
        // 创建离职用户
        User resignedUser = createUser("resigned_leave_user", PersonnelStatus.RESIGNED);
        resignedUser.setResignationDate(java.sql.Date.valueOf(LocalDate.now().minusDays(30)));
        resignedUser.setResignationReason("个人原因");
        resignedUser = userRepository.save(resignedUser);

        // 创建该用户的请假记录（在离职前创建的）
        LeaveRequest leaveRequest = new LeaveRequest();
        leaveRequest.setApplicant(resignedUser);
        leaveRequest.setLeaveType(LeaveType.ANNUAL_LEAVE);
        leaveRequest.setStartDate(LocalDateTime.now().minusDays(60));
        leaveRequest.setEndDate(LocalDateTime.now().minusDays(59));
        leaveRequest.setLeaveDays(1.0);
        leaveRequest.setReason("年假");
        leaveRequest.setStatus(LeaveStatus.APPROVED);
        leaveRequest.setCreateTime(LocalDateTime.now().minusDays(60));
        leaveRequest = leaveRequestRepository.save(leaveRequest);

        // 查询该用户的请假记录
        List<LeaveRequest> leaveRequests = leaveRequestRepository.findByUserId(resignedUser.getId());
        
        assertFalse(leaveRequests.isEmpty(), "应该能查询到离职用户的请假记录");
        assertEquals(1, leaveRequests.size(), "应该有1条请假记录");
        
        LeaveRequest foundRequest = leaveRequests.get(0);
        assertNotNull(foundRequest.getApplicant(), "请假记录应关联用户");
        assertEquals(PersonnelStatus.RESIGNED, foundRequest.getApplicant().getPersonnelStatus(),
                "查询结果应显示用户当前状态为离职");
        assertNotNull(foundRequest.getApplicant().getResignationDate(),
                "查询结果应包含离职日期");
    }

    /**
     * Property 4: 历史查询包含离职用户记录 - 出差记录查询测试
     */
    @Test
    void businessTripQueryIncludesResignedUserWithStatusIndication() {
        // 创建离职用户
        User resignedUser = createUser("resigned_trip_user", PersonnelStatus.RESIGNED);
        resignedUser.setResignationDate(java.sql.Date.valueOf(LocalDate.now().minusDays(30)));
        resignedUser.setResignationReason("个人原因");
        resignedUser = userRepository.save(resignedUser);

        // 创建该用户的出差记录
        BusinessTripRequest businessTripRequest = new BusinessTripRequest();
        businessTripRequest.setApplicant(resignedUser);
        businessTripRequest.setDestination("上海");
        businessTripRequest.setStartDate(LocalDate.now().minusDays(60));
        businessTripRequest.setEndDate(LocalDate.now().minusDays(58));
        businessTripRequest.setStartTime(LocalDateTime.now().minusDays(60));
        businessTripRequest.setEndTime(LocalDateTime.now().minusDays(58));
        businessTripRequest.setPurpose("客户拜访");
        businessTripRequest.setStatus(BusinessTripStatus.APPROVED);
        businessTripRequest = businessTripRequestRepository.save(businessTripRequest);

        // 查询该用户的出差记录
        List<BusinessTripRequest> businessTripRequests = businessTripRequestRepository.findByApplicantId(resignedUser.getId());
        
        assertFalse(businessTripRequests.isEmpty(), "应该能查询到离职用户的出差记录");
        assertEquals(1, businessTripRequests.size(), "应该有1条出差记录");
        
        BusinessTripRequest foundRequest = businessTripRequests.get(0);
        assertNotNull(foundRequest.getApplicant(), "出差记录应关联用户");
        assertEquals(PersonnelStatus.RESIGNED, foundRequest.getApplicant().getPersonnelStatus(),
                "查询结果应显示用户当前状态为离职");
    }

    /**
     * Property 4: 历史查询包含离职用户记录 - 工时记录查询测试
     */
    @Test
    void workTimeQueryIncludesResignedUserWithStatusIndication() {
        // 创建离职用户
        User resignedUser = createUser("resigned_worktime_user", PersonnelStatus.RESIGNED);
        resignedUser.setResignationDate(java.sql.Date.valueOf(LocalDate.now().minusDays(30)));
        resignedUser.setResignationReason("个人原因");
        resignedUser = userRepository.save(resignedUser);

        // 创建项目
        Project project = new Project();
        project.setName("历史项目");
        project.setStatus(ProjectStatus.IN_PROGRESS);
        project = projectRepository.save(project);

        // 创建该用户的工时记录
        WorkTimeRecord workTimeRecord = new WorkTimeRecord();
        workTimeRecord.setUser(resignedUser);
        workTimeRecord.setProject(project);
        workTimeRecord.setDate(LocalDate.now().minusDays(60));
        workTimeRecord.setHours(8.0);
        workTimeRecord.setDescription("开发工作");
        workTimeRecord.setWorkType("开发");
        workTimeRecord.setApproved(true);
        workTimeRecord = workTimeRecordRepository.save(workTimeRecord);

        // 查询该用户的工时记录
        List<WorkTimeRecord> workTimeRecords = workTimeRecordRepository.findByUser(resignedUser);
        
        assertFalse(workTimeRecords.isEmpty(), "应该能查询到离职用户的工时记录");
        assertEquals(1, workTimeRecords.size(), "应该有1条工时记录");
        
        WorkTimeRecord foundRecord = workTimeRecords.get(0);
        assertNotNull(foundRecord.getUser(), "工时记录应关联用户");
        assertEquals(PersonnelStatus.RESIGNED, foundRecord.getUser().getPersonnelStatus(),
                "查询结果应显示用户当前状态为离职");
    }

    /**
     * Property 4: 历史查询包含离职用户记录 - 混合状态用户查询测试
     * 验证查询结果同时包含活跃和离职用户，且能正确区分状态
     */
    @Test
    void mixedStatusUsersQueryShowsCorrectStatus() {
        // 创建活跃用户
        User activeUser = createUser("active_mixed_user", PersonnelStatus.ACTIVE);
        final User savedActiveUser = userRepository.save(activeUser);

        // 创建离职用户
        User resignedUser = createUser("resigned_mixed_user", PersonnelStatus.RESIGNED);
        resignedUser.setResignationDate(java.sql.Date.valueOf(LocalDate.now().minusDays(30)));
        resignedUser.setResignationReason("个人原因");
        final User savedResignedUser = userRepository.save(resignedUser);

        // 创建试用期用户
        User probationUser = createUser("probation_mixed_user", PersonnelStatus.PROBATION);
        final User savedProbationUser = userRepository.save(probationUser);

        // 使用includeResigned=true查询所有用户
        PersonnelFilterDTO filter = new PersonnelFilterDTO();
        filter.setIncludeResigned(true);
        List<User> allUsers = personnelSelectionService.filterUsers(filter);

        // 验证所有用户都被查询到
        assertTrue(allUsers.stream().anyMatch(u -> u.getId().equals(savedActiveUser.getId())),
                "应包含活跃用户");
        assertTrue(allUsers.stream().anyMatch(u -> u.getId().equals(savedResignedUser.getId())),
                "应包含离职用户");
        assertTrue(allUsers.stream().anyMatch(u -> u.getId().equals(savedProbationUser.getId())),
                "应包含试用期用户");

        // 验证每个用户的状态正确
        User foundActiveUser = allUsers.stream()
                .filter(u -> u.getId().equals(savedActiveUser.getId()))
                .findFirst()
                .orElse(null);
        assertNotNull(foundActiveUser);
        assertEquals(PersonnelStatus.ACTIVE, foundActiveUser.getPersonnelStatus(),
                "活跃用户状态应为ACTIVE");

        User foundResignedUser = allUsers.stream()
                .filter(u -> u.getId().equals(savedResignedUser.getId()))
                .findFirst()
                .orElse(null);
        assertNotNull(foundResignedUser);
        assertEquals(PersonnelStatus.RESIGNED, foundResignedUser.getPersonnelStatus(),
                "离职用户状态应为RESIGNED");
        assertNotNull(foundResignedUser.getResignationDate(),
                "离职用户应有离职日期");

        User foundProbationUser = allUsers.stream()
                .filter(u -> u.getId().equals(savedProbationUser.getId()))
                .findFirst()
                .orElse(null);
        assertNotNull(foundProbationUser);
        assertEquals(PersonnelStatus.PROBATION, foundProbationUser.getPersonnelStatus(),
                "试用期用户状态应为PROBATION");
    }

    /**
     * Property 4: 历史查询包含离职用户记录 - 指定状态列表查询测试
     * 验证可以通过指定状态列表来查询特定状态的用户
     */
    @Test
    void filterBySpecificStatusesIncludesResignedWhenSpecified() {
        // 创建不同状态的用户
        User activeUser = createUser("active_status_user", PersonnelStatus.ACTIVE);
        final User savedActiveUser = userRepository.save(activeUser);

        User resignedUser = createUser("resigned_status_user", PersonnelStatus.RESIGNED);
        resignedUser.setResignationDate(java.sql.Date.valueOf(LocalDate.now().minusDays(30)));
        resignedUser.setResignationReason("个人原因");
        final User savedResignedUser = userRepository.save(resignedUser);

        User suspendedUser = createUser("suspended_status_user", PersonnelStatus.SUSPENDED);
        final User savedSuspendedUser = userRepository.save(suspendedUser);

        // 测试1: 只查询ACTIVE和RESIGNED状态
        PersonnelFilterDTO filter1 = new PersonnelFilterDTO();
        filter1.setStatuses(Arrays.asList(PersonnelStatus.ACTIVE, PersonnelStatus.RESIGNED));
        List<User> activeAndResignedUsers = personnelSelectionService.filterUsers(filter1);

        assertTrue(activeAndResignedUsers.stream().anyMatch(u -> u.getId().equals(savedActiveUser.getId())),
                "应包含活跃用户");
        assertTrue(activeAndResignedUsers.stream().anyMatch(u -> u.getId().equals(savedResignedUser.getId())),
                "应包含离职用户");
        assertFalse(activeAndResignedUsers.stream().anyMatch(u -> u.getId().equals(savedSuspendedUser.getId())),
                "不应包含停职用户");

        // 测试2: 只查询RESIGNED状态
        PersonnelFilterDTO filter2 = new PersonnelFilterDTO();
        filter2.setStatuses(Arrays.asList(PersonnelStatus.RESIGNED));
        List<User> resignedOnlyUsers = personnelSelectionService.filterUsers(filter2);

        assertFalse(resignedOnlyUsers.stream().anyMatch(u -> u.getId().equals(savedActiveUser.getId())),
                "不应包含活跃用户");
        assertTrue(resignedOnlyUsers.stream().anyMatch(u -> u.getId().equals(savedResignedUser.getId())),
                "应包含离职用户");
        assertFalse(resignedOnlyUsers.stream().anyMatch(u -> u.getId().equals(savedSuspendedUser.getId())),
                "不应包含停职用户");
    }

    // 辅助方法：创建用户
    private User createUser(String username, PersonnelStatus status) {
        User user = new User();
        user.setUsername(username + "_" + System.nanoTime());
        user.setRealName("Test User " + username);
        user.setEmail(username + "_" + System.nanoTime() + "@test.com");
        user.setPassword("password");
        user.setEnabled(status == PersonnelStatus.ACTIVE || status == PersonnelStatus.PROBATION ? 1 : 0);
        user.setPersonnelStatus(status);
        user.setEmployeeNumber("EMP" + System.nanoTime());
        user.setDepartment("测试部门");
        return user;
    }
}

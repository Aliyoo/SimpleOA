package com.example.simpleoa.service.impl;

import com.example.simpleoa.dto.PersonnelFilterDTO;
import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.UserRepository;
import com.example.simpleoa.service.PersonnelSelectionService;
import net.jqwik.api.*;
import net.jqwik.api.constraints.NotBlank;
import net.jqwik.api.constraints.Size;
import org.mockito.Mockito;

import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * PersonnelSelectionService属性测试
 * Feature: personnel-management-enhancement
 * 
 * Property 8: 可分配用户只返回活跃状态
 * Validates: Requirements 4.1
 */
class PersonnelSelectionServicePropertyTest {

    private static final List<PersonnelStatus> DEFAULT_STATUSES =
            Arrays.asList(PersonnelStatus.ACTIVE, PersonnelStatus.PROBATION);

    /**
     * Property 8: 可分配用户只返回活跃状态
     * For any call to getAssignableUsers() without parameters, 
     * the returned list SHALL only contain users with personnelStatus in (ACTIVE, PROBATION).
     * 
     * Validates: Requirements 4.1
     */
    @Property(tries = 100)
    void getAssignableUsersOnlyReturnsActiveAndProbationStatus(
            @ForAll("userListWithMixedStatuses") List<User> allUsers) {
        
        // 准备：筛选出ACTIVE和PROBATION状态的用户
        List<User> expectedUsers = allUsers.stream()
                .filter(u -> u.getPersonnelStatus() == PersonnelStatus.ACTIVE 
                          || u.getPersonnelStatus() == PersonnelStatus.PROBATION)
                .collect(Collectors.toList());
        
        // Mock UserRepository
        UserRepository mockRepo = Mockito.mock(UserRepository.class);
        when(mockRepo.findByPersonnelStatusInOrNull(DEFAULT_STATUSES)).thenReturn(expectedUsers);
        
        // 创建服务实例
        PersonnelSelectionServiceImpl service = new PersonnelSelectionServiceImpl();
        setField(service, "userRepository", mockRepo);
        
        // 执行
        List<User> result = service.getAssignableUsers();
        verify(mockRepo).findByPersonnelStatusInOrNull(DEFAULT_STATUSES);
        
        // 验证：返回的所有用户状态都是ACTIVE或PROBATION
        for (User user : result) {
            assertTrue(
                user.getPersonnelStatus() == PersonnelStatus.ACTIVE 
                || user.getPersonnelStatus() == PersonnelStatus.PROBATION,
                "可分配用户列表只应包含ACTIVE或PROBATION状态的用户，但发现: " + user.getPersonnelStatus()
            );
        }
        
        // 验证：不包含RESIGNED或SUSPENDED状态的用户
        boolean hasResigned = result.stream()
                .anyMatch(u -> u.getPersonnelStatus() == PersonnelStatus.RESIGNED);
        boolean hasSuspended = result.stream()
                .anyMatch(u -> u.getPersonnelStatus() == PersonnelStatus.SUSPENDED);
        
        assertFalse(hasResigned, "可分配用户列表不应包含RESIGNED状态的用户");
        assertFalse(hasSuspended, "可分配用户列表不应包含SUSPENDED状态的用户");
    }

    /**
     * Property 8 扩展: 验证返回结果数量正确
     * For any user list, getAssignableUsers() SHALL return exactly the users 
     * with ACTIVE or PROBATION status.
     */
    @Property(tries = 100)
    void getAssignableUsersReturnsCorrectCount(
            @ForAll("userListWithMixedStatuses") List<User> allUsers) {
        
        // 计算预期的可分配用户数量
        long expectedCount = allUsers.stream()
                .filter(u -> u.getPersonnelStatus() == PersonnelStatus.ACTIVE 
                          || u.getPersonnelStatus() == PersonnelStatus.PROBATION)
                .count();
        
        // 准备Mock数据
        List<User> expectedUsers = allUsers.stream()
                .filter(u -> u.getPersonnelStatus() == PersonnelStatus.ACTIVE 
                          || u.getPersonnelStatus() == PersonnelStatus.PROBATION)
                .collect(Collectors.toList());
        
        UserRepository mockRepo = Mockito.mock(UserRepository.class);
        when(mockRepo.findByPersonnelStatusInOrNull(DEFAULT_STATUSES)).thenReturn(expectedUsers);
        
        PersonnelSelectionServiceImpl service = new PersonnelSelectionServiceImpl();
        setField(service, "userRepository", mockRepo);
        
        // 执行
        List<User> result = service.getAssignableUsers();
        verify(mockRepo).findByPersonnelStatusInOrNull(DEFAULT_STATUSES);
        
        // 验证
        assertEquals(expectedCount, result.size(),
                "可分配用户数量应等于ACTIVE和PROBATION状态用户的总数");
    }

    /**
     * Property 11: 包含离职用户选项生效
     * For any call to getAssignableUsers() with includeStatuses containing RESIGNED, 
     * the returned list SHALL include users with RESIGNED status.
     * 
     * Validates: Requirements 4.5
     */
    @Property(tries = 100)
    void getAssignableUsersWithCustomStatusesIncludesResigned(
            @ForAll("userListWithMixedStatuses") List<User> allUsers) {
        
        // 包含RESIGNED状态
        List<PersonnelStatus> includeStatuses = Arrays.asList(
                PersonnelStatus.ACTIVE, 
                PersonnelStatus.PROBATION, 
                PersonnelStatus.RESIGNED
        );
        
        // 准备Mock数据
        List<User> expectedUsers = allUsers.stream()
                .filter(u -> includeStatuses.contains(u.getPersonnelStatus()))
                .collect(Collectors.toList());
        
        UserRepository mockRepo = Mockito.mock(UserRepository.class);
        when(mockRepo.findByPersonnelStatusInOrNull(includeStatuses)).thenReturn(expectedUsers);
        
        PersonnelSelectionServiceImpl service = new PersonnelSelectionServiceImpl();
        setField(service, "userRepository", mockRepo);
        
        // 执行
        List<User> result = service.getAssignableUsers(includeStatuses);
        verify(mockRepo).findByPersonnelStatusInOrNull(includeStatuses);
        
        // 验证：如果原始数据中有RESIGNED用户，结果中也应该有
        boolean hasResignedInSource = allUsers.stream()
                .anyMatch(u -> u.getPersonnelStatus() == PersonnelStatus.RESIGNED);
        boolean hasResignedInResult = result.stream()
                .anyMatch(u -> u.getPersonnelStatus() == PersonnelStatus.RESIGNED);
        
        if (hasResignedInSource) {
            assertTrue(hasResignedInResult,
                    "当includeStatuses包含RESIGNED时，结果应包含RESIGNED状态的用户");
        }
    }

    // ========== Arbitraries (数据生成器) ==========

    /**
     * 生成包含各种状态的用户列表
     */
    @Provide
    Arbitrary<List<User>> userListWithMixedStatuses() {
        return Arbitraries.integers().between(0, 20)
                .flatMap(size -> Arbitraries.of(PersonnelStatus.class)
                        .list().ofSize(size)
                        .map(statuses -> {
                            List<User> users = new ArrayList<>();
                            for (int i = 0; i < statuses.size(); i++) {
                                User user = createTestUser((long) i, statuses.get(i));
                                users.add(user);
                            }
                            return users;
                        }));
    }

    /**
     * 创建测试用户
     */
    private User createTestUser(Long id, PersonnelStatus status) {
        User user = new User();
        user.setId(id);
        user.setUsername("user" + id);
        user.setRealName("测试用户" + id);
        user.setEmail("user" + id + "@test.com");
        user.setPassword("password");
        user.setPersonnelStatus(status);
        user.setEnabled(status == PersonnelStatus.RESIGNED ? 0 : 1);
        user.setDepartment("测试部门");
        user.setEmployeeNumber("EMP" + String.format("%04d", id));
        user.setRoles(new ArrayList<>());
        return user;
    }

    /**
     * 通过反射设置私有字段
     */
    private void setField(Object target, String fieldName, Object value) {
        try {
            java.lang.reflect.Field field = target.getClass().getDeclaredField(fieldName);
            field.setAccessible(true);
            field.set(target, value);
        } catch (Exception e) {
            throw new RuntimeException("Failed to set field: " + fieldName, e);
        }
    }
}

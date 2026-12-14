package com.example.simpleoa.service;

import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.User;
import com.example.simpleoa.model.UserStatusAudit;
import com.example.simpleoa.repository.UserRepository;
import net.jqwik.api.*;
import net.jqwik.api.constraints.LongRange;
import net.jqwik.api.constraints.StringLength;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * UserService人员状态变更属性测试
 * Feature: personnel-management-enhancement
 * 
 * Property 14: 离职必须提供原因
 * Validates: Requirements 6.3
 */
class UserServicePersonnelStatusPropertyTest {

    /**
     * Property 14: 离职必须提供原因
     * For any attempt to change a user's status to RESIGNED without providing 
     * a resignationReason, the operation SHALL fail with a validation error.
     * 
     * Validates: Requirements 6.3
     */
    @Property(tries = 100)
    void updatePersonnelStatusToResignedRequiresReason(
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        // Mock依赖
        UserRepository mockUserRepo = Mockito.mock(UserRepository.class);
        UserStatusAuditService mockAuditService = Mockito.mock(UserStatusAuditService.class);
        
        // 创建测试用户
        User existingUser = createTestUser(userId, PersonnelStatus.ACTIVE);
        when(mockUserRepo.findById(userId)).thenReturn(Optional.of(existingUser));
        
        // 创建UserService（需要通过反射或构造函数注入mock）
        UserService service = createUserServiceWithMocks(mockUserRepo, mockAuditService);
        
        // 验证：离职时不提供原因应抛出异常
        assertThrows(IllegalArgumentException.class, () -> {
            service.updatePersonnelStatus(userId, PersonnelStatus.RESIGNED, null, operatorId);
        }, "离职时不提供原因应抛出IllegalArgumentException");
        
        // 验证：离职时提供空字符串原因也应抛出异常
        assertThrows(IllegalArgumentException.class, () -> {
            service.updatePersonnelStatus(userId, PersonnelStatus.RESIGNED, "", operatorId);
        }, "离职时提供空字符串原因应抛出IllegalArgumentException");
        
        // 验证：离职时提供纯空白字符串原因也应抛出异常
        assertThrows(IllegalArgumentException.class, () -> {
            service.updatePersonnelStatus(userId, PersonnelStatus.RESIGNED, "   ", operatorId);
        }, "离职时提供纯空白字符串原因应抛出IllegalArgumentException");

        // 验证：6参数重载在提供变更原因但缺少离职原因时也应抛出异常
        assertThrows(IllegalArgumentException.class, () -> {
            service.updatePersonnelStatus(userId, PersonnelStatus.RESIGNED, "正常变更原因", null, null, operatorId);
        }, "6参数重载缺少离职原因应抛出IllegalArgumentException");
        assertThrows(IllegalArgumentException.class, () -> {
            service.updatePersonnelStatus(userId, PersonnelStatus.RESIGNED, "正常变更原因", "   ", null, operatorId);
        }, "6参数重载提供空白离职原因应抛出IllegalArgumentException");
    }

    /**
     * Property 14 扩展: 离职时提供有效原因应成功
     * For any attempt to change a user's status to RESIGNED with a valid 
     * resignationReason, the operation SHALL succeed.
     */
    @Property(tries = 100)
    void updatePersonnelStatusToResignedSucceedsWithValidReason(
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll @StringLength(min = 1, max = 100) String reason,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        // 跳过纯空白字符串
        Assume.that(!reason.trim().isEmpty());
        
        // Mock依赖
        UserRepository mockUserRepo = Mockito.mock(UserRepository.class);
        UserStatusAuditService mockAuditService = Mockito.mock(UserStatusAuditService.class);
        
        // 创建测试用户
        User existingUser = createTestUser(userId, PersonnelStatus.ACTIVE);
        when(mockUserRepo.findById(userId)).thenReturn(Optional.of(existingUser));
        when(mockUserRepo.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(mockAuditService.createAuditRecord(any(), any(), any(), any(), any()))
                .thenReturn(new UserStatusAudit());
        
        // 创建UserService
        UserService service = createUserServiceWithMocks(mockUserRepo, mockAuditService);
        
        // 执行
        User result = service.updatePersonnelStatus(userId, PersonnelStatus.RESIGNED, reason, operatorId);
        
        // 验证：状态已更新为RESIGNED
        assertEquals(PersonnelStatus.RESIGNED, result.getPersonnelStatus(),
                "状态应更新为RESIGNED");
        
        // 验证：离职原因已设置
        assertEquals(reason, result.getResignationReason(),
                "离职原因应已设置");
        
        // 验证：离职日期已设置
        assertNotNull(result.getResignationDate(),
                "离职日期应已自动设置");
        
        // 验证：enabled字段已同步更新
        assertEquals(0, result.getEnabled(),
                "enabled字段应同步更新为0");

        verify(mockAuditService).createAuditRecord(
                eq(userId), eq(PersonnelStatus.ACTIVE), eq(PersonnelStatus.RESIGNED), eq(reason), eq(operatorId));
    }

    /**
     * Property 14 扩展: 非离职状态变更校验变更原因且不要求离职原因，并清除离职信息
     */
    @Property(tries = 100)
    void updatePersonnelStatusToNonResignedRequiresChangeReasonAndClearsResignationInfo(
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll("nonResignedStatuses") PersonnelStatus newStatus,
            @ForAll @StringLength(min = 1, max = 100) String changeReason,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        Assume.that(!changeReason.trim().isEmpty());

        // Mock依赖
        UserRepository mockUserRepo = Mockito.mock(UserRepository.class);
        UserStatusAuditService mockAuditService = Mockito.mock(UserStatusAuditService.class);
        
        // 创建测试用户（当前状态为RESIGNED）
        User existingUser = createTestUser(userId, PersonnelStatus.RESIGNED);
        existingUser.setResignationDate(new java.util.Date());
        existingUser.setResignationReason("原离职原因");
        when(mockUserRepo.findById(userId)).thenReturn(Optional.of(existingUser));
        when(mockUserRepo.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(mockAuditService.createAuditRecord(any(), any(), any(), any(), any()))
                .thenReturn(new UserStatusAudit());
        
        // 创建UserService
        UserService service = createUserServiceWithMocks(mockUserRepo, mockAuditService);

        // 缺少changeReason应抛出IllegalArgumentException
        assertThrows(IllegalArgumentException.class,
                () -> service.updatePersonnelStatus(userId, newStatus, null, operatorId));
        
        // 提供changeReason且resignationReason为null应成功更新并清除离职信息
        User result = service.updatePersonnelStatus(userId, newStatus, changeReason, null, null, operatorId);
        
        // 验证：状态已更新
        assertEquals(newStatus, result.getPersonnelStatus(),
                "状态应更新为" + newStatus);
        
        // 验证：离职相关信息已清除
        assertNull(result.getResignationDate(),
                "非离职状态时离职日期应为null");
        assertNull(result.getResignationReason(),
                "非离职状态时离职原因应为null");
        
        // 验证：enabled字段已同步更新
        assertEquals(1, result.getEnabled(),
                "enabled字段应同步更新为1");

        verify(mockAuditService).createAuditRecord(
                eq(userId), eq(PersonnelStatus.RESIGNED), eq(newStatus), eq(changeReason), eq(operatorId));
    }

    /**
     * Property 2: 离职状态自动记录离职日期
     * For any User whose status changes to RESIGNED, the resignationDate field 
     * SHALL be automatically set to the current date if not explicitly provided.
     * 
     * Validates: Requirements 1.2
     */
    @Property(tries = 100)
    void updatePersonnelStatusToResignedAutoSetsResignationDate(
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll @StringLength(min = 1, max = 100) String reason,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        // 跳过纯空白字符串
        Assume.that(!reason.trim().isEmpty());
        
        // Mock依赖
        UserRepository mockUserRepo = Mockito.mock(UserRepository.class);
        UserStatusAuditService mockAuditService = Mockito.mock(UserStatusAuditService.class);
        
        // 创建测试用户（没有设置离职日期）
        User existingUser = createTestUser(userId, PersonnelStatus.ACTIVE);
        existingUser.setResignationDate(null);
        when(mockUserRepo.findById(userId)).thenReturn(Optional.of(existingUser));
        when(mockUserRepo.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(mockAuditService.createAuditRecord(any(), any(), any(), any(), any()))
                .thenReturn(new UserStatusAudit());
        
        // 创建UserService
        UserService service = createUserServiceWithMocks(mockUserRepo, mockAuditService);
        
        // 执行
        User result = service.updatePersonnelStatus(userId, PersonnelStatus.RESIGNED, reason, operatorId);
        
        // 验证：离职日期已自动设置
        assertNotNull(result.getResignationDate(),
                "离职日期应已自动设置");
        
        // 验证：离职日期在合理范围内（当前时间前后1天）
        long now = System.currentTimeMillis();
        long resignationTime = result.getResignationDate().getTime();
        assertTrue(Math.abs(now - resignationTime) < 86400000,
                "离职日期应接近当前日期");

        verify(mockAuditService).createAuditRecord(
                eq(userId), eq(PersonnelStatus.ACTIVE), eq(PersonnelStatus.RESIGNED), eq(reason), eq(operatorId));
    }

    /**
     * Property 扩展: 状态未变化时不创建审计记录
     * For any attempt to change a user's status to the same status, 
     * no audit record SHALL be created.
     */
    @Property(tries = 100)
    void updatePersonnelStatusNoChangeDoesNotCreateAudit(
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll("personnelStatuses") PersonnelStatus currentStatus,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        // Mock依赖
        UserRepository mockUserRepo = Mockito.mock(UserRepository.class);
        UserStatusAuditService mockAuditService = Mockito.mock(UserStatusAuditService.class);
        
        // 创建测试用户
        User existingUser = createTestUser(userId, currentStatus);
        when(mockUserRepo.findById(userId)).thenReturn(Optional.of(existingUser));
        
        // 创建UserService
        UserService service = createUserServiceWithMocks(mockUserRepo, mockAuditService);
        
        // 执行：状态不变（传入有效changeReason以到达状态比较分支）
        User result = service.updatePersonnelStatus(userId, currentStatus, "测试原因", operatorId);
        assertSame(existingUser, result);
        
        // 验证：没有创建审计记录
        verify(mockAuditService, never()).createAuditRecord(any(), any(), any(), any(), any());
        
        // 验证：用户没有被保存
        verify(mockUserRepo, never()).save(any());
    }

    // ========== 辅助方法 ==========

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
     * 创建带有Mock依赖的UserService
     */
    private UserService createUserServiceWithMocks(UserRepository userRepo, 
                                                    UserStatusAuditService auditService) {
        return new UserService(
                userRepo,
                Mockito.mock(org.springframework.security.crypto.password.PasswordEncoder.class),
                Mockito.mock(com.example.simpleoa.repository.RoleRepository.class),
                Mockito.mock(com.example.simpleoa.repository.PermissionRepository.class),
                auditService
        );
    }

    // ========== Arbitraries (数据生成器) ==========

    /**
     * 生成PersonnelStatus枚举值
     */
    @Provide
    Arbitrary<PersonnelStatus> personnelStatuses() {
        return Arbitraries.of(PersonnelStatus.class);
    }

    /**
     * 生成非RESIGNED的PersonnelStatus枚举值
     */
    @Provide
    Arbitrary<PersonnelStatus> nonResignedStatuses() {
        return Arbitraries.of(PersonnelStatus.ACTIVE, PersonnelStatus.PROBATION, PersonnelStatus.SUSPENDED);
    }
}

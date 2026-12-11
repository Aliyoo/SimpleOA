package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.UserStatusAudit;
import com.example.simpleoa.repository.UserStatusAuditRepository;
import net.jqwik.api.*;
import net.jqwik.api.constraints.LongRange;
import net.jqwik.api.constraints.StringLength;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * UserStatusAuditService属性测试
 * Feature: personnel-management-enhancement
 * 
 * Property 13: 状态变更审计记录完整性
 * Validates: Requirements 6.1
 */
class UserStatusAuditServicePropertyTest {

    /**
     * Property 13: 状态变更审计记录完整性
     * For any user status change operation, a UserStatusAudit record SHALL be created 
     * with non-null userId, newStatus, operatorId, and createdAt fields, 
     * and the oldStatus SHALL match the user's previous status.
     * 
     * Validates: Requirements 6.1
     */
    @Property(tries = 100)
    void createAuditRecordHasRequiredFields(
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll("personnelStatuses") PersonnelStatus oldStatus,
            @ForAll("personnelStatuses") PersonnelStatus newStatus,
            @ForAll @StringLength(min = 1, max = 100) String changeReason,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        // Mock UserStatusAuditRepository
        UserStatusAuditRepository mockRepo = Mockito.mock(UserStatusAuditRepository.class);
        
        // 捕获保存的审计记录
        ArgumentCaptor<UserStatusAudit> auditCaptor = ArgumentCaptor.forClass(UserStatusAudit.class);
        when(mockRepo.save(auditCaptor.capture())).thenAnswer(invocation -> {
            UserStatusAudit audit = invocation.getArgument(0);
            audit.setId(1L); // 模拟数据库生成ID
            return audit;
        });
        
        // 创建服务实例
        UserStatusAuditServiceImpl service = new UserStatusAuditServiceImpl(mockRepo);
        
        // 执行
        UserStatusAudit result = service.createAuditRecord(userId, oldStatus, newStatus, changeReason, operatorId);
        
        // 验证：必填字段非空
        assertNotNull(result.getUserId(), "userId不应为null");
        assertNotNull(result.getNewStatus(), "newStatus不应为null");
        assertNotNull(result.getOperatorId(), "operatorId不应为null");
        assertNotNull(result.getCreatedAt(), "createdAt不应为null");
        
        // 验证：字段值正确
        assertEquals(userId, result.getUserId(), "userId应与输入一致");
        assertEquals(oldStatus, result.getOldStatus(), "oldStatus应与输入一致");
        assertEquals(newStatus, result.getNewStatus(), "newStatus应与输入一致");
        assertEquals(changeReason, result.getChangeReason(), "changeReason应与输入一致");
        assertEquals(operatorId, result.getOperatorId(), "operatorId应与输入一致");
        
        // 验证：createdAt在合理范围内（当前时间前后1秒）
        long now = System.currentTimeMillis();
        long createdAtTime = result.getCreatedAt().getTime();
        assertTrue(Math.abs(now - createdAtTime) < 1000, 
                "createdAt应接近当前时间");
    }

    /**
     * Property 13 扩展: oldStatus可以为null（首次创建用户时）
     * For any UserStatusAudit record, the oldStatus field MAY be null 
     * (for initial user creation scenarios).
     */
    @Property(tries = 100)
    void createAuditRecordAllowsNullOldStatus(
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll("personnelStatuses") PersonnelStatus newStatus,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        UserStatusAuditRepository mockRepo = Mockito.mock(UserStatusAuditRepository.class);
        when(mockRepo.save(any(UserStatusAudit.class))).thenAnswer(invocation -> {
            UserStatusAudit audit = invocation.getArgument(0);
            audit.setId(1L);
            return audit;
        });
        
        UserStatusAuditServiceImpl service = new UserStatusAuditServiceImpl(mockRepo);
        
        // 执行：oldStatus为null
        UserStatusAudit result = service.createAuditRecord(userId, null, newStatus, "初始创建", operatorId);
        
        // 验证：oldStatus可以为null
        assertNull(result.getOldStatus(), "首次创建时oldStatus可以为null");
        assertNotNull(result.getNewStatus(), "newStatus不应为null");
    }

    /**
     * Property 13 扩展: changeReason可以为null（非离职场景）
     * For any UserStatusAudit record where newStatus is not RESIGNED, 
     * the changeReason field MAY be null.
     */
    @Property(tries = 100)
    void createAuditRecordAllowsNullChangeReasonForNonResigned(
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll("personnelStatuses") PersonnelStatus oldStatus,
            @ForAll("nonResignedStatuses") PersonnelStatus newStatus,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        UserStatusAuditRepository mockRepo = Mockito.mock(UserStatusAuditRepository.class);
        when(mockRepo.save(any(UserStatusAudit.class))).thenAnswer(invocation -> {
            UserStatusAudit audit = invocation.getArgument(0);
            audit.setId(1L);
            return audit;
        });
        
        UserStatusAuditServiceImpl service = new UserStatusAuditServiceImpl(mockRepo);
        
        // 执行：changeReason为null
        UserStatusAudit result = service.createAuditRecord(userId, oldStatus, newStatus, null, operatorId);
        
        // 验证：非离职场景changeReason可以为null
        assertNull(result.getChangeReason(), "非离职场景changeReason可以为null");
    }

    /**
     * Property 13 扩展: 验证参数校验 - userId不能为null
     */
    @Property(tries = 100)
    void createAuditRecordRejectsNullUserId(
            @ForAll("personnelStatuses") PersonnelStatus newStatus,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        UserStatusAuditRepository mockRepo = Mockito.mock(UserStatusAuditRepository.class);
        UserStatusAuditServiceImpl service = new UserStatusAuditServiceImpl(mockRepo);
        
        // 验证：userId为null时抛出异常
        assertThrows(IllegalArgumentException.class, () -> {
            service.createAuditRecord(null, null, newStatus, "测试", operatorId);
        }, "userId为null时应抛出IllegalArgumentException");
    }

    /**
     * Property 13 扩展: 验证参数校验 - newStatus不能为null
     */
    @Property(tries = 100)
    void createAuditRecordRejectsNullNewStatus(
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        UserStatusAuditRepository mockRepo = Mockito.mock(UserStatusAuditRepository.class);
        UserStatusAuditServiceImpl service = new UserStatusAuditServiceImpl(mockRepo);
        
        // 验证：newStatus为null时抛出异常
        assertThrows(IllegalArgumentException.class, () -> {
            service.createAuditRecord(userId, null, null, "测试", operatorId);
        }, "newStatus为null时应抛出IllegalArgumentException");
    }

    /**
     * Property 13 扩展: 验证参数校验 - operatorId不能为null
     */
    @Property(tries = 100)
    void createAuditRecordRejectsNullOperatorId(
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll("personnelStatuses") PersonnelStatus newStatus
    ) {
        UserStatusAuditRepository mockRepo = Mockito.mock(UserStatusAuditRepository.class);
        UserStatusAuditServiceImpl service = new UserStatusAuditServiceImpl(mockRepo);
        
        // 验证：operatorId为null时抛出异常
        assertThrows(IllegalArgumentException.class, () -> {
            service.createAuditRecord(userId, null, newStatus, "测试", null);
        }, "operatorId为null时应抛出IllegalArgumentException");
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

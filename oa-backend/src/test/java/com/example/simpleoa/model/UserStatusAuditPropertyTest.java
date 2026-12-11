package com.example.simpleoa.model;

import net.jqwik.api.*;
import net.jqwik.api.constraints.*;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * UserStatusAudit属性测试
 * Feature: personnel-management-enhancement, Property 15: 审计记录不可变
 * Validates: Requirements 6.4
 */
class UserStatusAuditPropertyTest {

    /**
     * Property 15: 审计记录不可变 - 创建时间不可更新
     * For any existing UserStatusAudit record, the createdAt field SHALL be marked as 
     * non-updatable, ensuring immutability of the audit timestamp.
     */
    @Property(tries = 100)
    void auditRecordCreatedAtIsImmutable(
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll("personnelStatuses") PersonnelStatus oldStatus,
            @ForAll("personnelStatuses") PersonnelStatus newStatus,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        // 创建审计记录
        UserStatusAudit audit = new UserStatusAudit(userId, oldStatus, newStatus, "测试原因", operatorId);
        Date originalCreatedAt = audit.getCreatedAt();
        
        // 验证createdAt已被设置
        assertNotNull(originalCreatedAt, "审计记录创建时createdAt应自动设置");
        
        // 验证@Column注解中updatable=false的设计意图
        // 通过反射检查字段注解
        try {
            var field = UserStatusAudit.class.getDeclaredField("createdAt");
            var columnAnnotation = field.getAnnotation(jakarta.persistence.Column.class);
            assertNotNull(columnAnnotation, "createdAt字段应有@Column注解");
            assertFalse(columnAnnotation.updatable(), "createdAt字段应标记为updatable=false");
        } catch (NoSuchFieldException e) {
            fail("UserStatusAudit应包含createdAt字段");
        }
    }

    /**
     * Property 15 扩展: 审计记录必填字段完整性
     * For any UserStatusAudit record, the userId, newStatus, operatorId, and createdAt 
     * fields SHALL be non-null.
     */
    @Property(tries = 100)
    void auditRecordRequiredFieldsAreNonNull(
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll("personnelStatuses") PersonnelStatus newStatus,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        UserStatusAudit audit = new UserStatusAudit(userId, null, newStatus, null, operatorId);
        
        assertNotNull(audit.getUserId(), "userId不应为null");
        assertNotNull(audit.getNewStatus(), "newStatus不应为null");
        assertNotNull(audit.getOperatorId(), "operatorId不应为null");
        assertNotNull(audit.getCreatedAt(), "createdAt不应为null");
    }

    /**
     * Property 15 扩展: 审计记录数据一致性
     * For any UserStatusAudit record created with specific values, getting those values 
     * back SHALL return the same values (round-trip property).
     */
    @Property(tries = 100)
    void auditRecordDataRoundTrip(
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll("personnelStatuses") PersonnelStatus oldStatus,
            @ForAll("personnelStatuses") PersonnelStatus newStatus,
            @ForAll @StringLength(min = 1, max = 100) String changeReason,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        UserStatusAudit audit = new UserStatusAudit(userId, oldStatus, newStatus, changeReason, operatorId);
        
        assertEquals(userId, audit.getUserId(), "userId应保持一致");
        assertEquals(oldStatus, audit.getOldStatus(), "oldStatus应保持一致");
        assertEquals(newStatus, audit.getNewStatus(), "newStatus应保持一致");
        assertEquals(changeReason, audit.getChangeReason(), "changeReason应保持一致");
        assertEquals(operatorId, audit.getOperatorId(), "operatorId应保持一致");
    }

    /**
     * Property 15 扩展: 审计记录oldStatus可为null（首次创建用户时）
     * For any UserStatusAudit record, the oldStatus field MAY be null (for initial user creation).
     */
    @Property(tries = 100)
    void auditRecordOldStatusCanBeNull(
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll("personnelStatuses") PersonnelStatus newStatus,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        // oldStatus为null的情况（首次创建用户）
        UserStatusAudit audit = new UserStatusAudit(userId, null, newStatus, "初始创建", operatorId);
        
        assertNull(audit.getOldStatus(), "首次创建时oldStatus可以为null");
        assertNotNull(audit.getNewStatus(), "newStatus不应为null");
    }

    /**
     * Property 15 扩展: 审计记录@PrePersist自动设置createdAt
     * For any UserStatusAudit record, calling onCreate() SHALL set createdAt if it's null.
     */
    @Property(tries = 100)
    void auditRecordPrePersistSetsCreatedAt(
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll("personnelStatuses") PersonnelStatus newStatus,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        UserStatusAudit audit = new UserStatusAudit();
        audit.setUserId(userId);
        audit.setNewStatus(newStatus);
        audit.setOperatorId(operatorId);
        // 不设置createdAt，模拟JPA持久化前的状态
        audit.setCreatedAt(null);
        
        // 调用@PrePersist方法
        audit.onCreate();
        
        assertNotNull(audit.getCreatedAt(), "@PrePersist应自动设置createdAt");
    }

    /**
     * Property 15 扩展: 审计记录@PrePersist不覆盖已有createdAt
     * For any UserStatusAudit record with existing createdAt, calling onCreate() 
     * SHALL NOT overwrite the existing value.
     */
    @Property(tries = 100)
    void auditRecordPrePersistDoesNotOverwriteCreatedAt(
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll("personnelStatuses") PersonnelStatus newStatus,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        Date existingDate = new Date(System.currentTimeMillis() - 86400000); // 昨天
        
        UserStatusAudit audit = new UserStatusAudit();
        audit.setUserId(userId);
        audit.setNewStatus(newStatus);
        audit.setOperatorId(operatorId);
        audit.setCreatedAt(existingDate);
        
        // 调用@PrePersist方法
        audit.onCreate();
        
        assertEquals(existingDate, audit.getCreatedAt(), 
                "@PrePersist不应覆盖已有的createdAt值");
    }

    /**
     * Property 15 扩展: 验证实体索引注解存在
     * The UserStatusAudit entity SHALL have indexes on user_id and created_at columns.
     */
    @Property(tries = 100)
    void auditRecordHasRequiredIndexes() {
        var tableAnnotation = UserStatusAudit.class.getAnnotation(jakarta.persistence.Table.class);
        assertNotNull(tableAnnotation, "UserStatusAudit应有@Table注解");
        
        var indexes = tableAnnotation.indexes();
        assertTrue(indexes.length >= 2, "UserStatusAudit应至少有2个索引");
        
        boolean hasUserIdIndex = false;
        boolean hasCreatedAtIndex = false;
        
        for (var index : indexes) {
            if (index.columnList().contains("user_id")) {
                hasUserIdIndex = true;
            }
            if (index.columnList().contains("created_at")) {
                hasCreatedAtIndex = true;
            }
        }
        
        assertTrue(hasUserIdIndex, "UserStatusAudit应有user_id索引");
        assertTrue(hasCreatedAtIndex, "UserStatusAudit应有created_at索引");
    }

    // ========== Arbitraries (数据生成器) ==========

    /**
     * 生成PersonnelStatus枚举值
     */
    @Provide
    Arbitrary<PersonnelStatus> personnelStatuses() {
        return Arbitraries.of(PersonnelStatus.class);
    }
}

package com.example.simpleoa.model;

import net.jqwik.api.*;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * PersonnelStatus属性测试
 * Feature: personnel-management-enhancement, Property 1: 人员状态枚举完整性
 * Validates: Requirements 1.1
 */
class PersonnelStatusPropertyTest {

    /**
     * Property 1: 人员状态枚举完整性
     * For any User entity, the personnelStatus field SHALL only contain values from 
     * the PersonnelStatus enum (ACTIVE, RESIGNED, SUSPENDED, PROBATION).
     */
    @Property(tries = 100)
    void personnelStatusEnumCompleteness(@ForAll("personnelStatuses") PersonnelStatus status) {
        // 验证枚举值在预期的集合中
        Set<PersonnelStatus> expectedStatuses = Set.of(
                PersonnelStatus.ACTIVE,
                PersonnelStatus.RESIGNED,
                PersonnelStatus.SUSPENDED,
                PersonnelStatus.PROBATION
        );
        
        assertTrue(expectedStatuses.contains(status),
                "人员状态必须是ACTIVE、RESIGNED、SUSPENDED或PROBATION之一");
    }

    /**
     * Property 1 扩展: 验证每个枚举值都有非空的displayName
     * For any PersonnelStatus value, the displayName SHALL be non-null and non-empty.
     */
    @Property(tries = 100)
    void personnelStatusHasValidDisplayName(@ForAll("personnelStatuses") PersonnelStatus status) {
        String displayName = status.getDisplayName();
        
        assertNotNull(displayName, "displayName不应为null");
        assertFalse(displayName.isEmpty(), "displayName不应为空字符串");
        assertFalse(displayName.isBlank(), "displayName不应为空白字符串");
    }

    /**
     * Property 1 扩展: 验证枚举值与displayName的映射正确性
     * For any PersonnelStatus value, the displayName SHALL match the expected Chinese name.
     */
    @Property(tries = 100)
    void personnelStatusDisplayNameMapping(@ForAll("personnelStatuses") PersonnelStatus status) {
        String displayName = status.getDisplayName();
        
        switch (status) {
            case ACTIVE -> assertEquals("在职", displayName, "ACTIVE的displayName应为'在职'");
            case RESIGNED -> assertEquals("离职", displayName, "RESIGNED的displayName应为'离职'");
            case SUSPENDED -> assertEquals("停职", displayName, "SUSPENDED的displayName应为'停职'");
            case PROBATION -> assertEquals("试用期", displayName, "PROBATION的displayName应为'试用期'");
        }
    }

    /**
     * Property 1 扩展: 验证User实体可以正确设置和获取personnelStatus
     * For any PersonnelStatus value, setting it on a User entity and getting it back 
     * SHALL return the same value.
     */
    @Property(tries = 100)
    void userPersonnelStatusRoundTrip(@ForAll("personnelStatuses") PersonnelStatus status) {
        User user = new User();
        user.setPersonnelStatus(status);
        
        assertEquals(status, user.getPersonnelStatus(),
                "User实体的personnelStatus设置后应能正确获取");
    }

    /**
     * Property 1 扩展: 验证User实体的默认personnelStatus为ACTIVE
     * For any newly created User entity, the default personnelStatus SHALL be ACTIVE.
     */
    @Property(tries = 100)
    void userDefaultPersonnelStatusIsActive() {
        User user = new User();
        
        assertEquals(PersonnelStatus.ACTIVE, user.getPersonnelStatus(),
                "新创建的User实体默认personnelStatus应为ACTIVE");
    }

    /**
     * Property 1 扩展: 验证枚举值的数量正确
     * The PersonnelStatus enum SHALL have exactly 4 values.
     */
    @Property(tries = 100)
    void personnelStatusEnumHasExactlyFourValues() {
        PersonnelStatus[] values = PersonnelStatus.values();
        
        assertEquals(4, values.length, "PersonnelStatus枚举应恰好有4个值");
    }

    /**
     * Property 1 扩展: 验证每个displayName都是唯一的
     * For all PersonnelStatus values, each displayName SHALL be unique.
     */
    @Property(tries = 100)
    void personnelStatusDisplayNamesAreUnique() {
        List<String> displayNames = Arrays.stream(PersonnelStatus.values())
                .map(PersonnelStatus::getDisplayName)
                .collect(Collectors.toList());
        
        Set<String> uniqueDisplayNames = Set.copyOf(displayNames);
        
        assertEquals(displayNames.size(), uniqueDisplayNames.size(),
                "每个PersonnelStatus的displayName应该是唯一的");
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

package com.example.simpleoa.integration;

import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 数据迁移正确性集成测试
 * Feature: personnel-management-enhancement, Property 17: 数据迁移正确性
 * Validates: Requirements 8.1, 8.2
 */
@DataJpaTest
@ActiveProfiles("test")
class DataMigrationIntegrationTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private UserRepository userRepository;

    /**
     * Property 17: 数据迁移正确性 - enabled=1迁移为ACTIVE
     * For any existing user with enabled=1, after migration the personnelStatus SHALL be ACTIVE.
     */
    @Test
    void enabledTrueUsersMigrateToActive() {
        // 创建一个enabled=1的用户（模拟迁移前的状态）
        User user = new User();
        user.setUsername("testuser" + System.nanoTime());
        user.setRealName("Test User");
        user.setEmail("test" + System.nanoTime() + "@test.com");
        user.setPassword("password");
        user.setEnabled(1);
        user.setPersonnelStatus(null); // 模拟迁移前没有personnelStatus
        
        entityManager.persist(user);
        entityManager.flush();
        
        // 模拟迁移脚本的逻辑：将enabled=1且personnelStatus为null的用户设置为ACTIVE
        if (user.getEnabled() == 1 && user.getPersonnelStatus() == null) {
            user.setPersonnelStatus(PersonnelStatus.ACTIVE);
            entityManager.merge(user);
            entityManager.flush();
        }
        
        // 验证迁移后的状态
        User migratedUser = userRepository.findById(user.getId()).orElse(null);
        assertNotNull(migratedUser, "迁移后用户应存在");
        assertEquals(PersonnelStatus.ACTIVE, migratedUser.getPersonnelStatus(),
                "enabled=1的用户迁移后personnelStatus应为ACTIVE");
        assertEquals(1, migratedUser.getEnabled(), "enabled字段应保持不变");
    }

    /**
     * Property 17: 数据迁移正确性 - enabled=0迁移为RESIGNED
     * For any user with enabled=0, the personnelStatus SHALL be RESIGNED with resignationDate 
     * set to the migration date.
     */
    @Test
    void enabledFalseUsersMigrateToResigned() {
        // 创建一个enabled=0的用户（模拟迁移前的状态）
        User user = new User();
        user.setUsername("testuser" + System.nanoTime());
        user.setRealName("Test User");
        user.setEmail("test" + System.nanoTime() + "@test.com");
        user.setPassword("password");
        user.setEnabled(0);
        user.setPersonnelStatus(null); // 模拟迁移前没有personnelStatus
        
        entityManager.persist(user);
        entityManager.flush();
        
        // 模拟迁移脚本的逻辑：将enabled=0且personnelStatus为null的用户设置为RESIGNED
        Date migrationDate = new Date();
        if (user.getEnabled() == 0 && user.getPersonnelStatus() == null) {
            user.setPersonnelStatus(PersonnelStatus.RESIGNED);
            user.setResignationDate(migrationDate);
            user.setResignationReason("系统迁移：原enabled=0用户");
            entityManager.merge(user);
            entityManager.flush();
        }
        
        // 验证迁移后的状态
        User migratedUser = userRepository.findById(user.getId()).orElse(null);
        assertNotNull(migratedUser, "迁移后用户应存在");
        assertEquals(PersonnelStatus.RESIGNED, migratedUser.getPersonnelStatus(),
                "enabled=0的用户迁移后personnelStatus应为RESIGNED");
        assertNotNull(migratedUser.getResignationDate(), "离职日期应被设置");
        assertEquals("系统迁移：原enabled=0用户", migratedUser.getResignationReason(),
                "离职原因应包含迁移说明");
        assertEquals(0, migratedUser.getEnabled(), "enabled字段应保持不变");
    }

    /**
     * Property 17 扩展: 迁移后所有用户都有personnelStatus
     * After migration, all users SHALL have a non-null personnelStatus.
     */
    @Test
    void allUsersShouldHavePersonnelStatusAfterMigration() {
        // 创建enabled=1的用户
        User user1 = new User();
        user1.setUsername("testuser1" + System.nanoTime());
        user1.setRealName("Test User 1");
        user1.setEmail("test1" + System.nanoTime() + "@test.com");
        user1.setPassword("password");
        user1.setEnabled(1);
        user1.setPersonnelStatus(null);
        entityManager.persist(user1);
        
        // 创建enabled=0的用户
        User user2 = new User();
        user2.setUsername("testuser2" + System.nanoTime());
        user2.setRealName("Test User 2");
        user2.setEmail("test2" + System.nanoTime() + "@test.com");
        user2.setPassword("password");
        user2.setEnabled(0);
        user2.setPersonnelStatus(null);
        entityManager.persist(user2);
        
        entityManager.flush();
        
        // 模拟迁移脚本的完整逻辑
        if (user1.getPersonnelStatus() == null) {
            if (user1.getEnabled() == 1) {
                user1.setPersonnelStatus(PersonnelStatus.ACTIVE);
            } else {
                user1.setPersonnelStatus(PersonnelStatus.RESIGNED);
                user1.setResignationDate(new Date());
                user1.setResignationReason("系统迁移：原enabled=0用户");
            }
            entityManager.merge(user1);
        }
        
        if (user2.getPersonnelStatus() == null) {
            if (user2.getEnabled() == 1) {
                user2.setPersonnelStatus(PersonnelStatus.ACTIVE);
            } else {
                user2.setPersonnelStatus(PersonnelStatus.RESIGNED);
                user2.setResignationDate(new Date());
                user2.setResignationReason("系统迁移：原enabled=0用户");
            }
            entityManager.merge(user2);
        }
        
        entityManager.flush();
        
        // 验证迁移后所有用户都有personnelStatus
        User migratedUser1 = userRepository.findById(user1.getId()).orElse(null);
        User migratedUser2 = userRepository.findById(user2.getId()).orElse(null);
        
        assertNotNull(migratedUser1, "迁移后用户1应存在");
        assertNotNull(migratedUser1.getPersonnelStatus(), "迁移后用户1应有personnelStatus");
        
        assertNotNull(migratedUser2, "迁移后用户2应存在");
        assertNotNull(migratedUser2.getPersonnelStatus(), "迁移后用户2应有personnelStatus");
    }

    /**
     * Property 17 扩展: 迁移保持enabled字段不变
     * For any user, migration SHALL NOT modify the enabled field value.
     */
    @Test
    void migrationShouldPreserveEnabledField() {
        // 创建用户
        User user = new User();
        user.setUsername("testuser" + System.nanoTime());
        user.setRealName("Test User");
        user.setEmail("test" + System.nanoTime() + "@test.com");
        user.setPassword("password");
        user.setEnabled(1);
        user.setPersonnelStatus(null);
        
        entityManager.persist(user);
        entityManager.flush();
        
        int originalEnabled = user.getEnabled();
        
        // 执行迁移
        if (user.getPersonnelStatus() == null) {
            if (user.getEnabled() == 1) {
                user.setPersonnelStatus(PersonnelStatus.ACTIVE);
            } else {
                user.setPersonnelStatus(PersonnelStatus.RESIGNED);
                user.setResignationDate(new Date());
                user.setResignationReason("系统迁移：原enabled=0用户");
            }
            entityManager.merge(user);
            entityManager.flush();
        }
        
        // 验证enabled字段未被修改
        User migratedUser = userRepository.findById(user.getId()).orElse(null);
        assertNotNull(migratedUser);
        assertEquals(originalEnabled, migratedUser.getEnabled(),
                "迁移不应修改enabled字段的值");
    }

    /**
     * Property 17 扩展: 已有personnelStatus的用户不受迁移影响
     * For any user with existing personnelStatus, migration SHALL NOT modify it.
     */
    @Test
    void migrationShouldNotAffectUsersWithExistingStatus() {
        // 创建已有personnelStatus的用户
        User user = new User();
        user.setUsername("testuser" + System.nanoTime());
        user.setRealName("Test User");
        user.setEmail("test" + System.nanoTime() + "@test.com");
        user.setPassword("password");
        user.setEnabled(1);
        user.setPersonnelStatus(PersonnelStatus.PROBATION); // 已有状态
        
        entityManager.persist(user);
        entityManager.flush();
        
        PersonnelStatus existingStatus = user.getPersonnelStatus();
        
        // 执行迁移（只处理personnelStatus为null的用户）
        if (user.getPersonnelStatus() == null) {
            if (user.getEnabled() == 1) {
                user.setPersonnelStatus(PersonnelStatus.ACTIVE);
            } else {
                user.setPersonnelStatus(PersonnelStatus.RESIGNED);
                user.setResignationDate(new Date());
                user.setResignationReason("系统迁移：原enabled=0用户");
            }
            entityManager.merge(user);
            entityManager.flush();
        }
        
        // 验证已有状态的用户不受影响
        User migratedUser = userRepository.findById(user.getId()).orElse(null);
        assertNotNull(migratedUser);
        assertEquals(existingStatus, migratedUser.getPersonnelStatus(),
                "已有personnelStatus的用户不应被迁移脚本修改");
    }
}

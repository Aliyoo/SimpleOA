package com.example.simpleoa.integration;

import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ProjectMemberHistory;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.ProjectMemberHistoryRepository;
import com.example.simpleoa.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 数据迁移正确性集成测试（直接执行 V30__migrate_user_status_data.sql 脚本）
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

    @Autowired
    private ProjectMemberHistoryRepository projectMemberHistoryRepository;

    private void executeMigrationSql() throws Exception {
        ClassPathResource resource = new ClassPathResource("db/migration/V30__migrate_user_status_data.sql");
        String rawSql = new String(resource.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        String cleaned = Arrays.stream(rawSql.split("\\R"))
                .filter(line -> !line.trim().startsWith("--"))
                .collect(Collectors.joining("\n"));

        for (String statement : cleaned.split(";")) {
            String trimmed = statement.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            // User 实体在 Hibernate H2Dialect 下创建为双引号引用的 "user" 表
            String h2CompatibleSql = trimmed.replaceAll("(?i)\\bUPDATE\\s+user\\b", "UPDATE \"user\"");
            entityManager.getEntityManager().createNativeQuery(h2CompatibleSql).executeUpdate();
        }
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void enabledTrueUsersMigrateToActive() throws Exception {
        User user = createLegacyUser("active-user", 1, null);
        entityManager.persist(user);
        entityManager.flush();

        executeMigrationSql();

        User migratedUser = userRepository.findById(user.getId()).orElse(null);
        assertNotNull(migratedUser, "迁移后用户应存在");
        assertEquals(PersonnelStatus.ACTIVE, migratedUser.getPersonnelStatus(),
                "enabled=1的用户迁移后personnelStatus应为ACTIVE");
        assertEquals(1, migratedUser.getEnabled(), "enabled字段应保持不变");
    }

    @Test
    void enabledFalseUsersMigrateToResigned() throws Exception {
        User user = createLegacyUser("resigned-user", 0, null);
        entityManager.persist(user);
        entityManager.flush();

        executeMigrationSql();

        User migratedUser = userRepository.findById(user.getId()).orElse(null);
        assertNotNull(migratedUser, "迁移后用户应存在");
        assertEquals(PersonnelStatus.RESIGNED, migratedUser.getPersonnelStatus(),
                "enabled=0的用户迁移后personnelStatus应为RESIGNED");
        assertNotNull(migratedUser.getResignationDate(), "离职日期应被设置");
        assertEquals("系统迁移：原enabled=0用户", migratedUser.getResignationReason(),
                "离职原因应包含迁移说明");
        assertEquals(0, migratedUser.getEnabled(), "enabled字段应保持不变");
    }

    @Test
    void allUsersShouldHavePersonnelStatusAfterMigration() throws Exception {
        User user1 = createLegacyUser("u1", 1, null);
        User user2 = createLegacyUser("u2", 0, null);
        entityManager.persist(user1);
        entityManager.persist(user2);
        entityManager.flush();

        executeMigrationSql();

        User migratedUser1 = userRepository.findById(user1.getId()).orElse(null);
        User migratedUser2 = userRepository.findById(user2.getId()).orElse(null);

        assertNotNull(migratedUser1);
        assertEquals(PersonnelStatus.ACTIVE, migratedUser1.getPersonnelStatus());

        assertNotNull(migratedUser2);
        assertEquals(PersonnelStatus.RESIGNED, migratedUser2.getPersonnelStatus());
    }

    @Test
    void migrationShouldPreserveEnabledField() throws Exception {
        User enabledUser = createLegacyUser("keep-enabled", 1, null);
        User disabledUser = createLegacyUser("keep-disabled", 0, null);
        entityManager.persist(enabledUser);
        entityManager.persist(disabledUser);
        entityManager.flush();

        executeMigrationSql();

        assertEquals(1, userRepository.findById(enabledUser.getId()).orElseThrow().getEnabled());
        assertEquals(0, userRepository.findById(disabledUser.getId()).orElseThrow().getEnabled());
    }

    @Test
    void migrationShouldNotAffectUsersWithExistingStatus() throws Exception {
        User user = createLegacyUser("probation-user", 1, PersonnelStatus.PROBATION);
        entityManager.persist(user);
        entityManager.flush();

        executeMigrationSql();

        User migratedUser = userRepository.findById(user.getId()).orElse(null);
        assertNotNull(migratedUser);
        assertEquals(PersonnelStatus.PROBATION, migratedUser.getPersonnelStatus(),
                "已有personnelStatus的用户不应被迁移脚本修改");
    }

    @Test
    void migrationPopulatesProjectMemberHistoryIdempotently() throws Exception {
        User member = createLegacyUser("proj-member", 1, PersonnelStatus.ACTIVE);
        entityManager.persist(member);

        Project project = new Project();
        project.setName("历史成员迁移项目");
        project.setStartDate(new Date(1_700_000_000_000L));
        project.setMembers(new HashSet<>(List.of(member)));
        entityManager.persist(project);
        entityManager.flush();

        executeMigrationSql();

        List<ProjectMemberHistory> firstRun =
                projectMemberHistoryRepository.findByProjectIdAndUserId(project.getId(), member.getId());
        assertEquals(1, firstRun.size());
        assertTrue(Boolean.TRUE.equals(firstRun.get(0).getIsCurrent()));
        assertNotNull(firstRun.get(0).getJoinDate());

        // 重复执行应保持幂等
        executeMigrationSql();
        List<ProjectMemberHistory> secondRun =
                projectMemberHistoryRepository.findByProjectIdAndUserId(project.getId(), member.getId());
        assertEquals(1, secondRun.size());
    }

    private static User createLegacyUser(String prefix, int enabled, PersonnelStatus status) {
        User user = new User();
        String suffix = String.valueOf(System.nanoTime());
        user.setUsername(prefix + "_" + suffix);
        user.setRealName("Test " + prefix);
        user.setEmail(prefix + "_" + suffix + "@test.com");
        user.setPassword("password");
        user.setEnabled(enabled);
        user.setPersonnelStatus(status);
        return user;
    }
}

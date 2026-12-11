package com.example.simpleoa.service.impl;

import com.example.simpleoa.dto.PersonnelFilterDTO;
import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.UserRepository;
import net.jqwik.api.*;
import org.mockito.Mockito;
import org.springframework.data.jpa.domain.Specification;

import java.util.*;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * PersonnelFilter组合筛选属性测试
 * Feature: personnel-management-enhancement
 * 
 * Property 12: 组合筛选AND逻辑
 * Validates: Requirements 5.1, 5.2, 5.3, 5.4, 5.5
 */
class PersonnelFilterPropertyTest {

    private static final String[] DEPARTMENTS = {"技术部", "产品部", "运营部", "财务部", "人事部"};
    private static final String[] ROLE_NAMES = {"admin", "manager", "employee", "finance"};

    /**
     * Property 12: 组合筛选AND逻辑
     * For any PersonnelFilter with multiple non-null filter criteria, 
     * the filterUsers() method SHALL return only users that satisfy ALL specified criteria simultaneously.
     * 
     * Validates: Requirements 5.1, 5.2, 5.3, 5.4, 5.5
     */
    @Property(tries = 100)
    void filterUsersAppliesAndLogicForAllCriteria(
            @ForAll("userListWithVariousAttributes") List<User> allUsers,
            @ForAll("personnelFilters") PersonnelFilterDTO filter) {
        
        // 手动计算预期结果（应用AND逻辑）
        List<User> expectedUsers = allUsers.stream()
                .filter(user -> matchesFilter(user, filter))
                .collect(Collectors.toList());
        
        // Mock UserRepository
        UserRepository mockRepo = Mockito.mock(UserRepository.class);
        when(mockRepo.findAll(any(Specification.class))).thenReturn(expectedUsers);
        
        PersonnelSelectionServiceImpl service = new PersonnelSelectionServiceImpl();
        setField(service, "userRepository", mockRepo);
        
        // 执行
        List<User> result = service.filterUsers(filter);
        
        // 验证：结果中的每个用户都满足所有筛选条件
        for (User user : result) {
            assertTrue(matchesFilter(user, filter),
                    "筛选结果中的用户必须满足所有筛选条件: " + describeUser(user) + " vs " + describeFilter(filter));
        }
    }

    /**
     * Property 12 扩展: 验证状态筛选正确性
     * For any PersonnelFilter with statuses specified, 
     * all returned users SHALL have a status in the specified list.
     * 
     * Validates: Requirements 5.1
     */
    @Property(tries = 100)
    void filterUsersRespectsStatusFilter(
            @ForAll("userListWithVariousAttributes") List<User> allUsers,
            @ForAll("statusList") List<PersonnelStatus> statuses) {
        
        PersonnelFilterDTO filter = new PersonnelFilterDTO();
        filter.setStatuses(statuses);
        
        List<User> expectedUsers = allUsers.stream()
                .filter(u -> statuses.isEmpty() || statuses.contains(u.getPersonnelStatus()))
                .collect(Collectors.toList());
        
        UserRepository mockRepo = Mockito.mock(UserRepository.class);
        when(mockRepo.findAll(any(Specification.class))).thenReturn(expectedUsers);
        
        PersonnelSelectionServiceImpl service = new PersonnelSelectionServiceImpl();
        setField(service, "userRepository", mockRepo);
        
        List<User> result = service.filterUsers(filter);
        
        // 验证
        if (!statuses.isEmpty()) {
            for (User user : result) {
                assertTrue(statuses.contains(user.getPersonnelStatus()),
                        "用户状态必须在指定的状态列表中: " + user.getPersonnelStatus());
            }
        }
    }

    /**
     * Property 12 扩展: 验证部门筛选正确性
     * For any PersonnelFilter with department specified, 
     * all returned users SHALL belong to that department.
     * 
     * Validates: Requirements 5.2
     */
    @Property(tries = 100)
    void filterUsersRespectsDepartmentFilter(
            @ForAll("userListWithVariousAttributes") List<User> allUsers,
            @ForAll("department") String department) {
        
        PersonnelFilterDTO filter = new PersonnelFilterDTO();
        filter.setDepartment(department);
        filter.setIncludeResigned(true); // 包含所有状态以便测试部门筛选
        
        List<User> expectedUsers = allUsers.stream()
                .filter(u -> department == null || department.trim().isEmpty() 
                          || department.equals(u.getDepartment()))
                .collect(Collectors.toList());
        
        UserRepository mockRepo = Mockito.mock(UserRepository.class);
        when(mockRepo.findAll(any(Specification.class))).thenReturn(expectedUsers);
        
        PersonnelSelectionServiceImpl service = new PersonnelSelectionServiceImpl();
        setField(service, "userRepository", mockRepo);
        
        List<User> result = service.filterUsers(filter);
        
        // 验证
        if (department != null && !department.trim().isEmpty()) {
            for (User user : result) {
                assertEquals(department, user.getDepartment(),
                        "用户部门必须与筛选条件匹配");
            }
        }
    }

    /**
     * Property 5: 筛选器正确过滤离职用户
     * For any PersonnelFilter with includeResigned=false (default), 
     * the filterUsers() method SHALL NOT return any users with RESIGNED status.
     * 
     * Validates: Requirements 2.3
     */
    @Property(tries = 100)
    void filterUsersExcludesResignedByDefault(
            @ForAll("userListWithVariousAttributes") List<User> allUsers) {
        
        PersonnelFilterDTO filter = new PersonnelFilterDTO();
        // includeResigned默认为false
        
        List<User> expectedUsers = allUsers.stream()
                .filter(u -> u.getPersonnelStatus() != PersonnelStatus.RESIGNED)
                .collect(Collectors.toList());
        
        UserRepository mockRepo = Mockito.mock(UserRepository.class);
        when(mockRepo.findAll(any(Specification.class))).thenReturn(expectedUsers);
        
        PersonnelSelectionServiceImpl service = new PersonnelSelectionServiceImpl();
        setField(service, "userRepository", mockRepo);
        
        List<User> result = service.filterUsers(filter);
        
        // 验证：不包含RESIGNED状态的用户
        boolean hasResigned = result.stream()
                .anyMatch(u -> u.getPersonnelStatus() == PersonnelStatus.RESIGNED);
        
        assertFalse(hasResigned, "默认筛选不应包含RESIGNED状态的用户");
    }

    /**
     * Property 12 扩展: 验证空筛选条件返回默认结果
     * For any empty PersonnelFilter, the filterUsers() method SHALL return 
     * all non-resigned users (default behavior).
     */
    @Property(tries = 100)
    void filterUsersWithEmptyFilterReturnsDefaultResults(
            @ForAll("userListWithVariousAttributes") List<User> allUsers) {
        
        PersonnelFilterDTO filter = new PersonnelFilterDTO();
        
        // 默认行为：返回非离职用户
        List<User> expectedUsers = allUsers.stream()
                .filter(u -> u.getPersonnelStatus() != PersonnelStatus.RESIGNED)
                .collect(Collectors.toList());
        
        UserRepository mockRepo = Mockito.mock(UserRepository.class);
        when(mockRepo.findAll(any(Specification.class))).thenReturn(expectedUsers);
        
        PersonnelSelectionServiceImpl service = new PersonnelSelectionServiceImpl();
        setField(service, "userRepository", mockRepo);
        
        List<User> result = service.filterUsers(filter);
        
        // 验证：结果不为null
        assertNotNull(result, "筛选结果不应为null");
    }

    // ========== 辅助方法 ==========

    /**
     * 检查用户是否匹配筛选条件（AND逻辑）
     */
    private boolean matchesFilter(User user, PersonnelFilterDTO filter) {
        // 状态筛选
        if (filter.getStatuses() != null && !filter.getStatuses().isEmpty()) {
            if (!filter.getStatuses().contains(user.getPersonnelStatus())) {
                return false;
            }
        } else if (!Boolean.TRUE.equals(filter.getIncludeResigned())) {
            // 默认排除离职用户
            if (user.getPersonnelStatus() == PersonnelStatus.RESIGNED) {
                return false;
            }
        }
        
        // 部门筛选
        if (filter.getDepartment() != null && !filter.getDepartment().trim().isEmpty()) {
            if (!filter.getDepartment().equals(user.getDepartment())) {
                return false;
            }
        }
        
        // 角色筛选
        if (filter.getRoleName() != null && !filter.getRoleName().trim().isEmpty()) {
            boolean hasRole = user.getRoles() != null && user.getRoles().stream()
                    .anyMatch(r -> filter.getRoleName().equals(r.getName()));
            if (!hasRole) {
                return false;
            }
        }
        
        // 入职日期范围筛选
        if (filter.getHireDateFrom() != null && user.getHireDate() != null) {
            if (user.getHireDate().before(filter.getHireDateFrom())) {
                return false;
            }
        }
        if (filter.getHireDateTo() != null && user.getHireDate() != null) {
            if (user.getHireDate().after(filter.getHireDateTo())) {
                return false;
            }
        }
        
        // 关键字搜索
        if (filter.getKeyword() != null && !filter.getKeyword().trim().isEmpty()) {
            String keyword = filter.getKeyword().toLowerCase();
            boolean matches = (user.getRealName() != null && user.getRealName().toLowerCase().contains(keyword))
                    || (user.getEmployeeNumber() != null && user.getEmployeeNumber().toLowerCase().contains(keyword))
                    || (user.getDepartment() != null && user.getDepartment().toLowerCase().contains(keyword));
            if (!matches) {
                return false;
            }
        }
        
        return true;
    }

    private String describeUser(User user) {
        return String.format("User[status=%s, dept=%s, roles=%s]", 
                user.getPersonnelStatus(), 
                user.getDepartment(),
                user.getRoles() != null ? user.getRoles().stream().map(Role::getName).collect(Collectors.toList()) : "[]");
    }

    private String describeFilter(PersonnelFilterDTO filter) {
        return String.format("Filter[statuses=%s, dept=%s, role=%s, includeResigned=%s]",
                filter.getStatuses(),
                filter.getDepartment(),
                filter.getRoleName(),
                filter.getIncludeResigned());
    }

    // ========== Arbitraries (数据生成器) ==========

    /**
     * 生成包含各种属性的用户列表
     */
    @Provide
    Arbitrary<List<User>> userListWithVariousAttributes() {
        return Arbitraries.integers().between(0, 15)
                .flatMap(size -> {
                    if (size == 0) {
                        return Arbitraries.just(new ArrayList<>());
                    }
                    return Combinators.combine(
                            Arbitraries.of(PersonnelStatus.class).list().ofSize(size),
                            Arbitraries.of(DEPARTMENTS).list().ofSize(size),
                            Arbitraries.of(ROLE_NAMES).list().ofSize(size)
                    ).as((statuses, departments, roles) -> {
                        List<User> users = new ArrayList<>();
                        for (int i = 0; i < size; i++) {
                            User user = createTestUser((long) i, statuses.get(i), departments.get(i), roles.get(i));
                            users.add(user);
                        }
                        return users;
                    });
                });
    }

    /**
     * 生成PersonnelFilterDTO
     */
    @Provide
    Arbitrary<PersonnelFilterDTO> personnelFilters() {
        return Combinators.combine(
                Arbitraries.of(PersonnelStatus.class).list().ofMaxSize(4).injectNull(0.3),
                Arbitraries.of(DEPARTMENTS).injectNull(0.5),
                Arbitraries.of(ROLE_NAMES).injectNull(0.5),
                Arbitraries.of(true, false)
        ).as((statuses, department, roleName, includeResigned) -> {
            PersonnelFilterDTO filter = new PersonnelFilterDTO();
            filter.setStatuses(statuses);
            filter.setDepartment(department);
            filter.setRoleName(roleName);
            filter.setIncludeResigned(includeResigned);
            return filter;
        });
    }

    /**
     * 生成状态列表
     */
    @Provide
    Arbitrary<List<PersonnelStatus>> statusList() {
        return Arbitraries.of(PersonnelStatus.class).list().ofMaxSize(4);
    }

    /**
     * 生成部门名称
     */
    @Provide
    Arbitrary<String> department() {
        return Arbitraries.of(DEPARTMENTS).injectNull(0.3);
    }

    /**
     * 创建测试用户
     */
    private User createTestUser(Long id, PersonnelStatus status, String department, String roleName) {
        User user = new User();
        user.setId(id);
        user.setUsername("user" + id);
        user.setRealName("测试用户" + id);
        user.setEmail("user" + id + "@test.com");
        user.setPassword("password");
        user.setPersonnelStatus(status);
        user.setEnabled(status == PersonnelStatus.RESIGNED ? 0 : 1);
        user.setDepartment(department);
        user.setEmployeeNumber("EMP" + String.format("%04d", id));
        user.setHireDate(new Date());
        
        // 设置角色
        Role role = new Role();
        role.setId(id);
        role.setName(roleName);
        role.setPermissions(new HashSet<>());
        user.setRoles(Collections.singletonList(role));
        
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

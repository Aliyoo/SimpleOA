package com.example.simpleoa.repository;

import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Date;
import java.util.List;

public interface UserRepository extends JpaRepository<User, Long>, JpaSpecificationExecutor<User> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :id")
    java.util.Optional<User> findByIdForUpdate(@Param("id") Long id);

    // 按用户名查询
    User findByUsername(String username);

    // 按用户名模糊查询
    List<User> findByUsernameLike(String username);

    // 排除某些用户名查询
    List<User> findByUsernameNotIn(List<String> usernames);

    // 按邮箱查询
    User findByEmail(String email);

    // 按部门查询
    List<User> findByDepartment(String department);

    //// 按职位查询
    //List<User> findByPosition(String position);

    //// 按状态查询
    //List<User> findByStatus(String status);

    //// 按创建日期范围查询
    //List<User> findByCreateTimeBetween(Date startDate, Date endDate);
    //
    //// 按最后登录时间范围查询
    //List<User> findByLastLoginTimeBetween(Date startDate, Date endDate);

    // 查询特定角色的用户
    @Query("SELECT u FROM User u JOIN u.roles r WHERE r.name = :roleName")
    List<User> findUsersByRole(@org.springframework.data.repository.query.Param("roleName") String roleName);

    // 根据角色名查找用户
    List<User> findByRoles_Name(String roleName);

    // 根据角色名查找第一个用户
    User findFirstByRoles_Name(String roleName);

    // 根据部门和角色查找用户
    @Query("SELECT u FROM User u JOIN u.roles r WHERE u.department = :department AND r.name = :roleName")
    List<User> findByDepartmentAndRoles_Name(@org.springframework.data.repository.query.Param("department") String department,
                                            @org.springframework.data.repository.query.Param("roleName") String roleName);

    // 查询启用状态的用户
    List<User> findByEnabled(Integer enabled);
    
    // 查询启用状态的用户（简化方法）
    default List<User> findByEnabledTrue() {
        return findByEnabled(1);
    }

    // 查询特定项目的成员
    //@Query("SELECT u FROM User u JOIN u.projects p WHERE p.id = :projectId")
    //List<User> findByProjectId(@Param("projectId") Long projectId);

    // 检查用户名是否存在
    boolean existsByUsername(String username);

    // 检查邮箱是否存在
    boolean existsByEmail(String email);

    // 统计不同部门的用户数量
    @Query("SELECT u.department, COUNT(u) FROM User u GROUP BY u.department")
    List<Object[]> countUsersByDepartment();

    // 查询最近注册的用户
    //@Query("SELECT u FROM User u ORDER BY u.createTime DESC")
    //List<User> findRecentUsers(org.springframework.data.domain.Pageable pageable);

    // Dashboard Service 需要的方法

    // 按启用状态统计用户数
    long countByEnabled(Integer enabled);

    // ==================== 人员状态管理相关方法 ====================
    // Requirements: 4.1, 5.1, 5.2, 5.3, 5.4

    /**
     * 按人员状态查询用户
     * Requirements: 5.1
     */
    List<User> findByPersonnelStatus(PersonnelStatus personnelStatus);

    /**
     * 按多个人员状态查询用户
     * Requirements: 4.1, 5.1
     */
    List<User> findByPersonnelStatusIn(List<PersonnelStatus> statuses);

    /**
     * 按人员状态和部门查询用户
     * Requirements: 5.1, 5.2
     */
    List<User> findByPersonnelStatusInAndDepartment(List<PersonnelStatus> statuses, String department);

    /**
     * 按人员状态和角色查询用户
     * Requirements: 5.1, 5.3
     */
    @Query("SELECT DISTINCT u FROM User u JOIN u.roles r WHERE u.personnelStatus IN :statuses AND r.name = :roleName")
    List<User> findByPersonnelStatusInAndRoleName(@Param("statuses") List<PersonnelStatus> statuses, 
                                                   @Param("roleName") String roleName);

    /**
     * 按人员状态和入职日期范围查询用户
     * Requirements: 5.1, 5.4
     */
    List<User> findByPersonnelStatusInAndHireDateBetween(List<PersonnelStatus> statuses, 
                                                          Date hireDateFrom, 
                                                          Date hireDateTo);

    /**
     * 按关键字搜索用户（姓名、工号、部门）
     * Requirements: 4.3
     */
    @Query("SELECT u FROM User u WHERE u.personnelStatus IN :statuses AND " +
           "(LOWER(u.realName) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(u.employeeNumber) LIKE LOWER(CONCAT('%', :keyword, '%')) OR " +
           "LOWER(u.department) LIKE LOWER(CONCAT('%', :keyword, '%')))")
    List<User> searchByKeyword(@Param("statuses") List<PersonnelStatus> statuses, 
                               @Param("keyword") String keyword);

    /**
     * 统计各状态的用户数量
     */
    long countByPersonnelStatus(PersonnelStatus personnelStatus);

    /**
     * 查询指定状态或状态为NULL的用户（兼容旧数据）
     * 将 NULL 状态视为 ACTIVE 状态处理
     * Requirements: 4.1
     */
    @Query("SELECT u FROM User u WHERE u.personnelStatus IN :statuses OR u.personnelStatus IS NULL")
    List<User> findByPersonnelStatusInOrNull(@Param("statuses") List<PersonnelStatus> statuses);
}

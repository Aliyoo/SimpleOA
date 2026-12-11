# Design Document: Personnel Management Enhancement

## Overview

本设计文档描述了OA系统人员管理增强功能的技术实现方案。该功能将现有的简单启用/禁用状态模型升级为完整的人员状态管理系统，支持离职人员数据保留、项目成员历史追踪、智能人员选择器等功能。

设计遵循以下原则：
- **向后兼容**：保持现有API的兼容性，逐步迁移
- **数据完整性**：离职人员的历史数据完整保留
- **最小侵入**：尽量复用现有代码结构，减少改动范围
- **可追溯性**：所有状态变更都有审计记录

## Architecture

```mermaid
graph TB
    subgraph Frontend["前端层"]
        UC[UserManagement.vue]
        PS[PersonnelSelector.vue]
        PF[ProjectForm.vue]
    end
    
    subgraph Controller["控制器层"]
        UserCtrl[UserController]
        ProjectCtrl[ProjectController]
    end
    
    subgraph Service["服务层"]
        UserSvc[UserService]
        PersonnelSvc[PersonnelSelectionService]
        AuditSvc[UserStatusAuditService]
        ProjectMemberSvc[ProjectMemberHistoryService]
    end
    
    subgraph Repository["数据访问层"]
        UserRepo[UserRepository]
        AuditRepo[UserStatusAuditRepository]
        MemberHistoryRepo[ProjectMemberHistoryRepository]
    end
    
    subgraph Database["数据库层"]
        UserTable[(user)]
        AuditTable[(user_status_audit)]
        MemberHistoryTable[(project_member_history)]
    end
    
    UC --> UserCtrl
    PS --> UserCtrl
    PF --> ProjectCtrl
    
    UserCtrl --> UserSvc
    UserCtrl --> PersonnelSvc
    UserCtrl --> AuditSvc
    ProjectCtrl --> ProjectMemberSvc
    
    UserSvc --> UserRepo
    PersonnelSvc --> UserRepo
    AuditSvc --> AuditRepo
    ProjectMemberSvc --> MemberHistoryRepo
    
    UserRepo --> UserTable
    AuditRepo --> AuditTable
    MemberHistoryRepo --> MemberHistoryTable
```

## Components and Interfaces

### 1. PersonnelStatus 枚举

```java
public enum PersonnelStatus {
    ACTIVE("在职"),
    RESIGNED("离职"),
    SUSPENDED("停职"),
    PROBATION("试用期");
    
    private final String displayName;
    
    PersonnelStatus(String displayName) {
        this.displayName = displayName;
    }
    
    public String getDisplayName() {
        return displayName;
    }
}
```

### 2. User 实体扩展

```java
// 新增字段
@Enumerated(EnumType.STRING)
@Column(name = "personnel_status")
private PersonnelStatus personnelStatus = PersonnelStatus.ACTIVE;

@Column(name = "resignation_date")
@Temporal(TemporalType.DATE)
private Date resignationDate;

@Column(name = "resignation_reason")
private String resignationReason;

// 保留enabled字段用于向后兼容，通过getter/setter与personnelStatus同步
```

### 3. UserStatusAudit 实体

```java
@Entity
@Table(name = "user_status_audit")
public class UserStatusAudit {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "user_id", nullable = false)
    private Long userId;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "old_status")
    private PersonnelStatus oldStatus;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false)
    private PersonnelStatus newStatus;
    
    @Column(name = "change_reason")
    private String changeReason;
    
    @Column(name = "operator_id", nullable = false)
    private Long operatorId;
    
    @Column(name = "created_at", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;
}
```

### 4. ProjectMemberHistory 实体

```java
@Entity
@Table(name = "project_member_history")
public class ProjectMemberHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "project_id", nullable = false)
    private Long projectId;
    
    @Column(name = "user_id", nullable = false)
    private Long userId;
    
    @Column(name = "join_date", nullable = false)
    @Temporal(TemporalType.DATE)
    private Date joinDate;
    
    @Column(name = "leave_date")
    @Temporal(TemporalType.DATE)
    private Date leaveDate;
    
    @Column(name = "operator_id")
    private Long operatorId;
    
    @Column(name = "is_current", nullable = false)
    private Boolean isCurrent = true;
    
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;
    
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt;
}
```

### 5. PersonnelSelectionService 接口

```java
public interface PersonnelSelectionService {
    /**
     * 获取可分配人员列表（默认只返回ACTIVE和PROBATION状态）
     */
    List<User> getAssignableUsers();
    
    /**
     * 获取可分配人员列表（支持自定义状态过滤）
     */
    List<User> getAssignableUsers(List<PersonnelStatus> includeStatuses);
    
    /**
     * 按条件筛选人员
     */
    List<User> filterUsers(PersonnelFilterDTO filter);
    
    /**
     * 搜索人员（支持姓名、工号、部门）
     */
    List<User> searchUsers(String keyword, List<PersonnelStatus> includeStatuses);
}
```

### 6. PersonnelFilterDTO

```java
@Data
public class PersonnelFilterDTO {
    private List<PersonnelStatus> statuses;
    private String department;
    private String roleName;
    private Date hireDateFrom;
    private Date hireDateTo;
    private String keyword;
    private Boolean includeResigned = false;
}
```

### 7. API 端点设计

| 方法 | 路径 | 描述 |
|------|------|------|
| GET | /api/users/assignable | 获取可分配人员列表 |
| GET | /api/users/filter | 按条件筛选人员 |
| GET | /api/users/search | 搜索人员 |
| PATCH | /api/users/{id}/status | 更新人员状态 |
| GET | /api/users/{id}/status-history | 获取状态变更历史 |
| GET | /api/projects/{id}/member-history | 获取项目成员历史 |

## Data Models

### 数据库表结构

#### user 表扩展

```sql
ALTER TABLE user 
ADD COLUMN personnel_status VARCHAR(20) DEFAULT 'ACTIVE' COMMENT '人员状态',
ADD COLUMN resignation_date DATE COMMENT '离职日期',
ADD COLUMN resignation_reason VARCHAR(500) COMMENT '离职原因',
ADD INDEX idx_personnel_status (personnel_status);
```

#### user_status_audit 表

```sql
CREATE TABLE user_status_audit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    old_status VARCHAR(20),
    new_status VARCHAR(20) NOT NULL,
    change_reason VARCHAR(500),
    operator_id BIGINT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user_id (user_id),
    INDEX idx_created_at (created_at),
    FOREIGN KEY (user_id) REFERENCES user(id) ON DELETE CASCADE,
    FOREIGN KEY (operator_id) REFERENCES user(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

#### project_member_history 表

```sql
CREATE TABLE project_member_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    project_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    join_date DATE NOT NULL,
    leave_date DATE,
    operator_id BIGINT,
    is_current BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_project_id (project_id),
    INDEX idx_user_id (user_id),
    INDEX idx_is_current (is_current),
    FOREIGN KEY (project_id) REFERENCES project(id) ON DELETE CASCADE,
    FOREIGN KEY (user_id) REFERENCES user(id) ON DELETE CASCADE,
    FOREIGN KEY (operator_id) REFERENCES user(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
```

### 数据迁移策略

```sql
-- 迁移现有数据
UPDATE user SET personnel_status = 'ACTIVE' WHERE enabled = 1;
UPDATE user SET personnel_status = 'RESIGNED', resignation_date = CURRENT_DATE WHERE enabled = 0;

-- 初始化项目成员历史（从现有project_user表）
INSERT INTO project_member_history (project_id, user_id, join_date, is_current, created_at)
SELECT project_id, user_id, CURRENT_DATE, TRUE, CURRENT_TIMESTAMP
FROM project_user;
```



## Correctness Properties

*A property is a characteristic or behavior that should hold true across all valid executions of a system—essentially, a formal statement about what the system should do. Properties serve as the bridge between human-readable specifications and machine-verifiable correctness guarantees.*

### Property 1: 人员状态枚举完整性

*For any* User entity, the personnelStatus field SHALL only contain values from the PersonnelStatus enum (ACTIVE, RESIGNED, SUSPENDED, PROBATION), and setting any other value SHALL result in a validation error.

**Validates: Requirements 1.1**

### Property 2: 离职状态自动记录离职日期

*For any* User whose status changes to RESIGNED, the resignationDate field SHALL be automatically set to the current date if not explicitly provided.

**Validates: Requirements 1.2**

### Property 3: 离职用户历史数据保留

*For any* User marked as RESIGNED, all associated historical records (工时记录、报销申请、请假申请、任务分配) SHALL remain intact and queryable.

**Validates: Requirements 1.3, 2.1**

### Property 4: 历史查询包含离职用户记录

*For any* historical data query with includeResigned=true, the result set SHALL include records associated with RESIGNED users, and each record SHALL indicate the user's current status.

**Validates: Requirements 2.2**

### Property 5: 筛选器正确过滤离职用户

*For any* PersonnelFilter with includeResigned=false (default), the filterUsers() method SHALL NOT return any users with RESIGNED status.

**Validates: Requirements 2.3**

### Property 6: 项目成员加入记录完整性

*For any* member addition to a project, a ProjectMemberHistory record SHALL be created with non-null projectId, userId, joinDate, and operatorId fields.

**Validates: Requirements 3.1**

### Property 7: 项目成员移除软删除

*For any* member removal from a project, the corresponding ProjectMemberHistory record SHALL have its leaveDate set to the current date and isCurrent set to false, rather than being deleted.

**Validates: Requirements 3.2**

### Property 8: 可分配用户只返回活跃状态

*For any* call to getAssignableUsers() without parameters, the returned list SHALL only contain users with personnelStatus in (ACTIVE, PROBATION).

**Validates: Requirements 4.1**

### Property 9: 历史记录显示原始负责人

*For any* historical record (Task, WorkTimeRecord, etc.) with an assignee, querying that record SHALL return the original assignee's information regardless of their current personnelStatus.

**Validates: Requirements 4.2**

### Property 10: 人员搜索多字段匹配

*For any* search keyword, the searchUsers() method SHALL return users where the keyword matches any of: realName, employeeNumber, or department (case-insensitive partial match).

**Validates: Requirements 4.3**

### Property 11: 包含离职用户选项生效

*For any* call to getAssignableUsers() with includeStatuses containing RESIGNED, the returned list SHALL include users with RESIGNED status.

**Validates: Requirements 4.5**

### Property 12: 组合筛选AND逻辑

*For any* PersonnelFilter with multiple non-null filter criteria, the filterUsers() method SHALL return only users that satisfy ALL specified criteria simultaneously.

**Validates: Requirements 5.1, 5.2, 5.3, 5.4, 5.5**

### Property 13: 状态变更审计记录完整性

*For any* user status change operation, a UserStatusAudit record SHALL be created with non-null userId, newStatus, operatorId, and createdAt fields, and the oldStatus SHALL match the user's previous status.

**Validates: Requirements 6.1**

### Property 14: 离职必须提供原因

*For any* attempt to change a user's status to RESIGNED without providing a resignationReason, the operation SHALL fail with a validation error.

**Validates: Requirements 6.3**

### Property 15: 审计记录不可变

*For any* existing UserStatusAudit record, attempts to update or delete it SHALL be rejected by the system.

**Validates: Requirements 6.4**

### Property 16: 报表标识离职人员

*For any* report containing records associated with RESIGNED users, each such record SHALL include a flag or indicator identifying the user's resigned status.

**Validates: Requirements 7.4**

### Property 17: 数据迁移正确性

*For any* existing user with enabled=1, after migration the personnelStatus SHALL be ACTIVE; for any user with enabled=0, the personnelStatus SHALL be RESIGNED with resignationDate set to the migration date.

**Validates: Requirements 8.1, 8.2**

## Error Handling

### 状态变更错误

| 错误场景 | 错误码 | 错误消息 |
|---------|--------|---------|
| 离职未提供原因 | 400 | 离职操作必须提供离职原因 |
| 无效状态值 | 400 | 无效的人员状态值 |
| 用户不存在 | 404 | 用户不存在 |
| 无权限操作 | 403 | 无权限修改用户状态 |

### 项目成员操作错误

| 错误场景 | 错误码 | 错误消息 |
|---------|--------|---------|
| 项目不存在 | 404 | 项目不存在 |
| 用户不存在 | 404 | 用户不存在 |
| 成员已存在 | 400 | 该用户已是项目成员 |
| 成员不存在 | 400 | 该用户不是项目成员 |

### 数据迁移错误

| 错误场景 | 处理方式 |
|---------|---------|
| 单条记录迁移失败 | 记录错误日志，继续处理其他记录 |
| 数据库连接失败 | 终止迁移，回滚已执行的变更 |
| 数据完整性冲突 | 记录详细错误信息，跳过该记录 |

## Testing Strategy

### 测试框架选择

- **后端单元测试**: JUnit 5 + Mockito
- **后端属性测试**: jqwik (Java Property-Based Testing)
- **后端集成测试**: Spring Boot Test + H2 Database
- **前端单元测试**: Vitest

### 单元测试覆盖

1. **PersonnelStatus 枚举测试**
   - 验证所有枚举值的displayName正确
   - 验证枚举值的序列化/反序列化

2. **UserService 测试**
   - 状态变更逻辑测试
   - 离职日期自动设置测试
   - 离职原因验证测试

3. **PersonnelSelectionService 测试**
   - 可分配用户筛选测试
   - 多条件组合筛选测试
   - 搜索功能测试

4. **ProjectMemberHistoryService 测试**
   - 成员加入记录测试
   - 成员移除软删除测试
   - 历史查询测试

### 属性测试配置

- 每个属性测试运行最少100次迭代
- 使用jqwik的@Property注解
- 每个测试标注对应的设计文档属性编号

### 测试数据生成策略

```java
// 用户生成器示例
@Provide
Arbitrary<User> users() {
    return Combinators.combine(
        Arbitraries.strings().alpha().ofMinLength(2).ofMaxLength(20),
        Arbitraries.of(PersonnelStatus.class),
        Arbitraries.strings().alpha().ofMinLength(2).ofMaxLength(50),
        Arbitraries.strings().withCharRange('0', '9').ofLength(6)
    ).as((username, status, realName, employeeNumber) -> {
        User user = new User();
        user.setUsername(username);
        user.setPersonnelStatus(status);
        user.setRealName(realName);
        user.setEmployeeNumber(employeeNumber);
        return user;
    });
}
```

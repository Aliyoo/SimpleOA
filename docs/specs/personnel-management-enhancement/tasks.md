# Implementation Plan: Personnel Management Enhancement

## Overview

本实现计划将人员管理增强功能分解为可执行的编码任务。采用渐进式开发策略，先完成后端核心功能，再实现前端交互，最后进行数据迁移。

## Tasks

- [x] 1. 创建核心数据模型和枚举
  - [x] 1.1 创建 PersonnelStatus 枚举类
    - 在 `com.example.simpleoa.model` 包下创建枚举
    - 包含 ACTIVE、RESIGNED、SUSPENDED、PROBATION 四个值
    - 每个值包含 displayName 属性
    - _Requirements: 1.1_

  - [x] 1.2 扩展 User 实体
    - 添加 personnelStatus 字段（枚举类型，默认 ACTIVE）
    - 添加 resignationDate 字段（Date 类型）
    - 添加 resignationReason 字段（String 类型）
    - 保持 enabled 字段向后兼容
    - _Requirements: 1.1, 1.2_

  - [x] 1.3 编写 PersonnelStatus 属性测试
    - **Property 1: 人员状态枚举完整性**
    - **Validates: Requirements 1.1**

- [x] 2. 创建审计相关实体和仓库
  - [x] 2.1 创建 UserStatusAudit 实体
    - 包含 id、userId、oldStatus、newStatus、changeReason、operatorId、createdAt 字段
    - 添加必要的索引注解
    - _Requirements: 6.1_

  - [x] 2.2 创建 UserStatusAuditRepository
    - 继承 JpaRepository
    - 添加 findByUserId 方法
    - 添加 findByUserIdOrderByCreatedAtDesc 方法
    - _Requirements: 6.1, 6.2_

  - [x] 2.3 编写审计记录不可变性测试
    - **Property 15: 审计记录不可变**
    - **Validates: Requirements 6.4**

- [x] 3. 创建项目成员历史实体和仓库
  - [x] 3.1 创建 ProjectMemberHistory 实体
    - 包含 id、projectId、userId、joinDate、leaveDate、operatorId、isCurrent、createdAt、updatedAt 字段
    - 添加必要的索引注解
    - _Requirements: 3.1, 3.2_

  - [x] 3.2 创建 ProjectMemberHistoryRepository
    - 继承 JpaRepository
    - 添加 findByProjectId 方法
    - 添加 findByProjectIdAndIsCurrent 方法
    - 添加 findByProjectIdAndUserId 方法
    - _Requirements: 3.1, 3.2, 3.3_

- [x] 4. Checkpoint - 确保数据模型编译通过
  - 运行 `mvn compile` 确保无编译错误
  - 如有问题请咨询用户

- [x] 5. 创建数据库迁移脚本
  - [x] 5.1 创建 V27__add_personnel_status_fields.sql
    - ALTER user 表添加 personnel_status、resignation_date、resignation_reason 字段
    - 添加 personnel_status 索引
    - _Requirements: 1.1, 1.2_

  - [x] 5.2 创建 V28__create_user_status_audit_table.sql
    - 创建 user_status_audit 表
    - 添加外键约束和索引
    - _Requirements: 6.1_

  - [x] 5.3 创建 V29__create_project_member_history_table.sql
    - 创建 project_member_history 表
    - 添加外键约束和索引
    - _Requirements: 3.1, 3.2_

  - [x] 5.4 创建 V30__migrate_user_status_data.sql
    - 将 enabled=1 的用户迁移为 ACTIVE 状态
    - 将 enabled=0 的用户迁移为 RESIGNED 状态
    - 初始化项目成员历史数据
    - _Requirements: 8.1, 8.2_

- [x] 6. 实现用户状态管理服务
  - [x] 6.1 创建 PersonnelFilterDTO
    - 包含 statuses、department、roleName、hireDateFrom、hireDateTo、keyword、includeResigned 字段
    - _Requirements: 5.1, 5.2, 5.3, 5.4, 5.5_

  - [x] 6.2 扩展 UserRepository
    - 添加 findByPersonnelStatus 方法
    - 添加 findByPersonnelStatusIn 方法
    - 添加按多条件筛选的查询方法
    - _Requirements: 4.1, 5.1, 5.2, 5.3, 5.4_

  - [x] 6.3 创建 PersonnelSelectionService 接口和实现
    - 实现 getAssignableUsers() 方法
    - 实现 getAssignableUsers(List<PersonnelStatus>) 方法
    - 实现 filterUsers(PersonnelFilterDTO) 方法
    - 实现 searchUsers(String, List<PersonnelStatus>) 方法
    - _Requirements: 4.1, 4.3, 4.5, 5.1, 5.2, 5.3, 5.4, 5.5_

  - [x] 6.4 编写可分配用户筛选属性测试
    - **Property 8: 可分配用户只返回活跃状态**
    - **Validates: Requirements 4.1**

  - [x] 6.5 编写组合筛选属性测试
    - **Property 12: 组合筛选AND逻辑**
    - **Validates: Requirements 5.1, 5.2, 5.3, 5.4, 5.5**

- [x] 7. 实现用户状态审计服务
  - [x] 7.1 创建 UserStatusAuditService 接口和实现
    - 实现 createAuditRecord() 方法
    - 实现 getStatusHistory(Long userId) 方法
    - _Requirements: 6.1, 6.2_

  - [x] 7.2 扩展 UserService 状态变更逻辑
    - 实现 updatePersonnelStatus() 方法
    - 添加离职原因验证
    - 自动设置离职日期
    - 调用审计服务记录变更
    - _Requirements: 1.2, 1.5, 6.1, 6.3_

  - [x] 7.3 编写状态变更审计属性测试
    - **Property 13: 状态变更审计记录完整性**
    - **Validates: Requirements 6.1**

  - [x] 7.4 编写离职原因验证属性测试
    - **Property 14: 离职必须提供原因**
    - **Validates: Requirements 6.3**

- [x] 8. Checkpoint - 确保服务层测试通过
  - 运行 `mvn test` 确保所有测试通过
  - 如有问题请咨询用户

- [-] 9. 实现项目成员历史服务
  - [x] 9.1 创建 ProjectMemberHistoryService 接口和实现
    - 实现 recordMemberJoin() 方法
    - 实现 recordMemberLeave() 方法
    - 实现 getProjectMemberHistory() 方法
    - 实现 getCurrentMembers() 方法
    - _Requirements: 3.1, 3.2, 3.3_

  - [x] 9.2 修改 ProjectService 集成成员历史
    - 修改 addMember() 方法调用历史记录服务
    - 修改 removeMember() 方法调用历史记录服务
    - _Requirements: 3.1, 3.2_

  - [x] 9.3 编写项目成员加入记录属性测试
    - **Property 6: 项目成员加入记录完整性**
    - **Validates: Requirements 3.1**

  - [x] 9.4 编写项目成员移除软删除属性测试
    - **Property 7: 项目成员移除软删除**
    - **Validates: Requirements 3.2**

- [x] 10. 实现 API 控制器
  - [x] 10.1 扩展 UserController
    - 添加 GET /api/users/assignable 端点
    - 添加 GET /api/users/filter 端点
    - 添加 GET /api/users/search 端点
    - 添加 PATCH /api/users/{id}/personnel-status 端点
    - 添加 GET /api/users/{id}/status-history 端点
    - _Requirements: 1.5, 4.1, 4.3, 5.1, 5.2, 5.3, 5.4, 5.5, 6.2_

  - [x] 10.2 扩展 ProjectController
    - 添加 GET /api/projects/{id}/member-history 端点
    - _Requirements: 3.3_

- [x] 11. Checkpoint - 确保 API 测试通过
  - 运行 `mvn test` 确保所有测试通过
  - 如有问题请咨询用户

- [x] 12. 实现前端人员选择器组件
  - [x] 12.1 创建 PersonnelSelector.vue 组件
    - 支持单选和多选模式
    - 显示人员状态标识
    - 支持搜索功能
    - 支持按状态筛选
    - _Requirements: 4.1, 4.3, 4.4, 4.5_

  - [x] 12.2 创建 PersonnelFilter.vue 组件
    - 支持按状态筛选
    - 支持按部门筛选
    - 支持按角色筛选
    - 支持按入职日期范围筛选
    - 提供"全部在职人员"快捷预设
    - _Requirements: 5.1, 5.2, 5.3, 5.4, 5.6_

- [x] 13. 更新现有前端页面
  - [x] 13.1 更新 UserManagement.vue
    - 显示人员状态列
    - 添加状态筛选功能
    - 添加状态变更操作
    - 显示离职日期和原因
    - _Requirements: 1.4, 6.2_

  - [x] 13.2 更新 ProjectForm.vue
    - 使用新的 PersonnelSelector 组件
    - 显示成员状态标识
    - _Requirements: 4.1, 4.4_

  - [x] 13.3 更新 Projects.vue
    - 添加查看成员历史功能
    - 显示离职成员标识
    - _Requirements: 3.4, 7.2_

- [x] 14. Checkpoint - 确保前端编译通过
  - 运行 `pnpm build` 确保无编译错误
  - 如有问题请咨询用户

- [-] 15. 编写集成测试
  - [x] 15.1 编写数据迁移正确性测试
    - **Property 17: 数据迁移正确性**
    - **Validates: Requirements 8.1, 8.2**

  - [x] 15.2 编写离职用户数据保留测试
    - **Property 3: 离职用户历史数据保留**
    - **Validates: Requirements 1.3, 2.1**

  - [x] 15.3 编写历史查询包含离职用户测试
    - **Property 4: 历史查询包含离职用户记录**
    - **Validates: Requirements 2.2**

- [x] 16. Final Checkpoint - 确保所有测试通过
  - 运行 `mvn test` 确保后端测试通过
  - 运行 `pnpm test` 确保前端测试通过
  - 如有问题请咨询用户

## Notes

- 所有任务都是必须完成的，包括属性测试任务
- 每个任务都引用了具体的需求条款以确保可追溯性
- Checkpoint 任务用于阶段性验证，确保增量开发的稳定性
- 属性测试使用 jqwik 框架，每个测试至少运行100次迭代
- 数据迁移脚本需要在测试环境验证后再应用到生产环境

# Requirements Document

## Introduction

本需求文档定义了OA系统人员管理增强功能的需求规格。当前系统的人员管理功能较为简陋，仅通过`enabled`字段（0/1）来标识用户状态，无法有效处理离职人员、历史参与人员等复杂业务场景。本次增强将完善人员状态管理、历史数据追溯、以及各业务模块中的人员选择逻辑。

## Glossary

- **User**: 系统用户实体，包含基本信息、状态、角色等属性
- **Personnel_Status**: 人员状态枚举，包括在职(ACTIVE)、离职(RESIGNED)、停职(SUSPENDED)、试用期(PROBATION)等
- **Historical_Member**: 历史参与人员，指曾经参与过某项目/任务但当前已不在该项目/任务中的人员
- **Selectable_User_Service**: 可选人员服务，根据业务场景提供不同的人员选择列表
- **Project_Member_History**: 项目成员历史记录，追踪项目成员的加入和退出时间
- **Personnel_Filter**: 人员筛选器，支持按状态、部门、角色等条件筛选人员

## Requirements

### Requirement 1: 人员状态管理

**User Story:** As a 系统管理员, I want to 管理人员的多种状态（在职、离职、停职、试用期）, so that 能够准确反映人员的实际工作状态并支持相应的业务逻辑。

#### Acceptance Criteria

1. THE User_Model SHALL support a status field with values: ACTIVE, RESIGNED, SUSPENDED, PROBATION
2. WHEN a user's status changes to RESIGNED, THE System SHALL record the resignation date
3. WHEN a user's status is RESIGNED, THE System SHALL preserve all historical data associated with that user
4. WHEN displaying user lists, THE System SHALL show the user's current status with appropriate visual indicators
5. THE System SHALL provide an API endpoint to update user status with proper validation

### Requirement 2: 离职人员数据保留

**User Story:** As a 项目经理, I want to 查看离职人员的历史工作记录, so that 能够追溯项目的完整历史和进行工作交接。

#### Acceptance Criteria

1. WHEN a user is marked as RESIGNED, THE System SHALL retain all their historical records (工时、报销、请假、任务等)
2. WHEN querying historical data, THE System SHALL include records from resigned users with clear status indication
3. THE System SHALL provide a filter option to include or exclude resigned users in historical queries
4. WHEN displaying historical records, THE System SHALL show the user's status at the time of the record

### Requirement 3: 项目成员历史追踪

**User Story:** As a 项目经理, I want to 查看项目成员的变更历史, so that 能够了解项目团队的演变过程。

#### Acceptance Criteria

1. WHEN a member is added to a project, THE System SHALL record the join date and operator
2. WHEN a member is removed from a project, THE System SHALL record the leave date and operator instead of deleting the record
3. THE System SHALL provide an API to query project member history including both current and former members
4. WHEN displaying project details, THE System SHALL show current members and provide access to historical member list

### Requirement 4: 智能人员选择器

**User Story:** As a 普通用户, I want to 在各业务模块中选择合适的人员, so that 能够快速准确地完成人员分配操作。

#### Acceptance Criteria

1. WHEN selecting personnel for new assignments (项目成员、任务负责人), THE Selectable_User_Service SHALL return only ACTIVE and PROBATION status users by default
2. WHEN viewing historical records, THE System SHALL display the original assignee regardless of their current status
3. THE Personnel_Selector SHALL support search by name, employee number, and department
4. THE Personnel_Selector SHALL display user status indicators to help users make informed selections
5. WHERE the business context requires, THE Personnel_Selector SHALL allow including resigned users (e.g., for historical data correction)

### Requirement 5: 人员筛选与搜索增强

**User Story:** As a 系统用户, I want to 按多种条件筛选和搜索人员, so that 能够快速找到需要的人员信息。

#### Acceptance Criteria

1. THE Personnel_Filter SHALL support filtering by status (ACTIVE, RESIGNED, SUSPENDED, PROBATION)
2. THE Personnel_Filter SHALL support filtering by department
3. THE Personnel_Filter SHALL support filtering by role
4. THE Personnel_Filter SHALL support filtering by hire date range
5. WHEN multiple filters are applied, THE System SHALL combine them with AND logic
6. THE System SHALL provide a quick filter preset for "all active personnel"

### Requirement 6: 人员状态变更审计

**User Story:** As a 系统管理员, I want to 追踪人员状态的变更历史, so that 能够审计人员管理操作并满足合规要求。

#### Acceptance Criteria

1. WHEN a user's status changes, THE System SHALL create an audit record with timestamp, operator, old status, and new status
2. THE System SHALL provide an API to query user status change history
3. WHEN a user is marked as RESIGNED, THE System SHALL require a resignation reason
4. THE Audit_Log SHALL be immutable and cannot be deleted or modified

### Requirement 7: 业务模块人员显示优化

**User Story:** As a 业务用户, I want to 在各业务模块中清晰地看到人员状态, so that 能够了解相关人员的当前情况。

#### Acceptance Criteria

1. WHEN displaying assignee information in any business module, THE System SHALL show the user's current status if not ACTIVE
2. WHEN a task/project assignee has RESIGNED status, THE System SHALL display a visual indicator (如灰色标签或图标)
3. THE System SHALL provide tooltip information showing user's status and relevant dates (如离职日期)
4. WHEN generating reports, THE System SHALL clearly indicate which records involve resigned personnel

### Requirement 8: 数据迁移与兼容性

**User Story:** As a 系统管理员, I want to 平滑迁移现有数据到新的人员状态模型, so that 不影响现有业务数据的完整性。

#### Acceptance Criteria

1. THE Migration_Script SHALL convert existing enabled=1 users to ACTIVE status
2. THE Migration_Script SHALL convert existing enabled=0 users to RESIGNED status (with migration date as resignation date)
3. THE System SHALL maintain backward compatibility with existing API endpoints during transition period
4. IF migration encounters errors, THEN THE System SHALL log detailed error information and continue with remaining records

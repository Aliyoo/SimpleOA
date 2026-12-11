-- 人员管理增强 - 添加人员状态相关字段
-- Requirements: 1.1, 1.2

-- 添加人员状态字段
-- 状态值: ACTIVE(在职), RESIGNED(离职), SUSPENDED(停职), PROBATION(试用期)
ALTER TABLE user 
ADD COLUMN personnel_status VARCHAR(20) DEFAULT 'ACTIVE' COMMENT '人员状态(ACTIVE/RESIGNED/SUSPENDED/PROBATION)';

-- 添加离职日期字段
ALTER TABLE user 
ADD COLUMN resignation_date DATE COMMENT '离职日期';

-- 添加离职原因字段
ALTER TABLE user 
ADD COLUMN resignation_reason VARCHAR(500) COMMENT '离职原因';

-- 添加人员状态索引，优化按状态查询性能
CREATE INDEX idx_user_personnel_status ON user(personnel_status);

-- 人员管理增强 - 创建项目成员历史表
-- Requirements: 3.1, 3.2

-- 创建项目成员历史表
-- 用于追踪项目成员的加入和退出历史，支持软删除
CREATE TABLE IF NOT EXISTS project_member_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '记录ID，主键，自增',
    project_id BIGINT NOT NULL COMMENT '项目ID，非空',
    user_id BIGINT NOT NULL COMMENT '用户ID，非空',
    join_date DATE NOT NULL COMMENT '加入日期，非空',
    leave_date DATE COMMENT '离开日期',
    operator_id BIGINT COMMENT '操作人ID',
    is_current BOOLEAN DEFAULT TRUE COMMENT '是否当前成员，默认为TRUE',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间，默认当前时间',
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间，默认当前时间且自动更新',
    
    -- 索引优化
    INDEX idx_project_member_history_project_id (project_id),
    INDEX idx_project_member_history_user_id (user_id),
    INDEX idx_project_member_history_is_current (is_current),
    INDEX idx_project_member_history_project_user (project_id, user_id),
    
    -- 外键约束
    FOREIGN KEY (project_id) REFERENCES project(id) ON DELETE CASCADE,
    FOREIGN KEY (user_id) REFERENCES user(id) ON DELETE CASCADE,
    FOREIGN KEY (operator_id) REFERENCES user(id) ON DELETE SET NULL
) ENGINE=InnoDB 
  DEFAULT CHARSET=utf8mb4 
  COLLATE=utf8mb4_unicode_ci 
  COMMENT='项目成员历史表';

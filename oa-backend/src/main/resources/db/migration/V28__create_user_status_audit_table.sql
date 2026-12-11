-- 人员管理增强 - 创建用户状态审计表
-- Requirements: 6.1

-- 创建用户状态审计表
-- 用于记录用户状态变更历史，支持审计追溯
CREATE TABLE IF NOT EXISTS user_status_audit (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '审计记录ID，主键，自增',
    user_id BIGINT NOT NULL COMMENT '用户ID，非空',
    old_status VARCHAR(20) COMMENT '变更前状态',
    new_status VARCHAR(20) NOT NULL COMMENT '变更后状态，非空',
    change_reason VARCHAR(500) COMMENT '变更原因',
    operator_id BIGINT NOT NULL COMMENT '操作人ID，非空',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间，默认当前时间',
    
    -- 索引优化
    INDEX idx_user_status_audit_user_id (user_id),
    INDEX idx_user_status_audit_created_at (created_at),
    INDEX idx_user_status_audit_operator_id (operator_id),
    
    -- 外键约束
    FOREIGN KEY (user_id) REFERENCES user(id) ON DELETE CASCADE,
    FOREIGN KEY (operator_id) REFERENCES user(id) ON DELETE CASCADE
) ENGINE=InnoDB 
  DEFAULT CHARSET=utf8mb4 
  COLLATE=utf8mb4_unicode_ci 
  COMMENT='用户状态审计表';

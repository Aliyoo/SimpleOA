-- P3-B: 预算初次审批、变更审批与版本快照留痕
-- 前置依赖：V33（已创建 approval_flow.budget_id 列与外键 fk_approval_flow_budget，本脚本不重复添加该列）。
-- 兼容性：budget.approval_status 默认 'APPROVED'，确保全部存量预算免审且不影响现行报销。

ALTER TABLE budget
ADD COLUMN approval_status VARCHAR(50) NOT NULL DEFAULT 'APPROVED' COMMENT '预算审批状态：DRAFT/PENDING_DIRECTOR_APPROVAL/PENDING_VP_APPROVAL/APPROVED/REJECTED',
ADD COLUMN version INT NOT NULL DEFAULT 1 COMMENT '预算当前版本号',
ADD COLUMN last_approval_comment VARCHAR(500) NULL COMMENT '最近一次审批意见';

CREATE TABLE budget_revision (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    budget_id BIGINT NOT NULL COMMENT '关联预算ID',
    version INT NOT NULL COMMENT '版本号',
    change_type VARCHAR(30) NOT NULL COMMENT '变更类型：INITIAL/CHANGE',
    budget_name VARCHAR(255) NOT NULL COMMENT '预算名称快照',
    total_amount DOUBLE NOT NULL COMMENT '本次预算总额',
    previous_total_amount DOUBLE NULL COMMENT '变更前预算总额',
    status_snapshot VARCHAR(50) NULL COMMENT '预算状态快照',
    change_reason VARCHAR(500) NULL COMMENT '提交/变更说明',
    submitted_by BIGINT NULL COMMENT '提交人ID',
    create_time DATETIME NOT NULL COMMENT '记录时间',
    CONSTRAINT fk_budget_revision_budget FOREIGN KEY (budget_id) REFERENCES budget(id),
    CONSTRAINT fk_budget_revision_user FOREIGN KEY (submitted_by) REFERENCES user(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='预算版本快照留痕表';

CREATE INDEX idx_budget_revision_budget_version ON budget_revision(budget_id, version);
CREATE INDEX idx_approval_flow_budget_status ON approval_flow(budget_id, status);

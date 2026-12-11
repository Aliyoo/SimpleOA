-- 1. 项目表新增字段及索引
ALTER TABLE project 
ADD COLUMN project_type VARCHAR(50) COMMENT '项目类型',
ADD COLUMN total_budget DOUBLE COMMENT '项目总预算',
ADD COLUMN is_formal BOOLEAN NOT NULL DEFAULT FALSE COMMENT '是否为正式项目',
ADD COLUMN change_time DATETIME COMMENT '变更为正式项目的时间';

CREATE INDEX idx_project_status ON project(status);
CREATE INDEX idx_project_manager ON project(manager_id);
CREATE INDEX idx_project_created_at ON project(created_at);

-- 2. 创建合同表 ProjectContract
CREATE TABLE project_contract (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    project_id BIGINT NOT NULL COMMENT '归属项目ID',
    name VARCHAR(255) NOT NULL COMMENT '合同名称',
    client_name VARCHAR(255) NOT NULL COMMENT '合同甲方/客户名称',
    amount DOUBLE NOT NULL COMMENT '合同金额',
    status VARCHAR(50) NOT NULL DEFAULT 'UNSIGNED' COMMENT '合同状态（如已签约、未签约）',
    sign_date DATE COMMENT '合同签订时间',
    plan_initial_acceptance_date DATE COMMENT '计划初验时间',
    initial_acceptance_status VARCHAR(50) COMMENT '初验状态',
    initial_acceptance_date DATE COMMENT '实际初验时间',
    plan_final_acceptance_date DATE COMMENT '计划终验时间',
    final_acceptance_status VARCHAR(50) COMMENT '终验状态',
    final_acceptance_date DATE COMMENT '实际终验时间',
    created_by BIGINT COMMENT '创建人ID',
    create_time DATETIME COMMENT '创建时间',
    CONSTRAINT fk_project_contract_project FOREIGN KEY (project_id) REFERENCES project(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='项目合同明细表';

CREATE INDEX idx_project_contract_project ON project_contract(project_id);

-- 3. 创建付款条件表 ContractPaymentTerm
CREATE TABLE contract_payment_term (
    id BIGINT AUTO_INCREMENT PRIMARY KEY COMMENT '主键ID',
    contract_id BIGINT NOT NULL COMMENT '所属合同ID',
    term_name VARCHAR(255) NOT NULL COMMENT '付款期数项名称（如第1笔付款）',
    amount DOUBLE NOT NULL COMMENT '应付金额',
    payment_condition TEXT COMMENT '对应付款条件/里程碑机制',
    CONSTRAINT fk_payment_term_contract FOREIGN KEY (contract_id) REFERENCES project_contract(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='合同付款条件分期表';

CREATE INDEX idx_payment_term_contract ON contract_payment_term(contract_id);

-- 4. 回款表和审批流增加字段
ALTER TABLE payment_collection
ADD COLUMN project_contract_id BIGINT COMMENT '关联的项目合同ID';

ALTER TABLE payment_collection
ADD CONSTRAINT fk_payment_col_contract FOREIGN KEY (project_contract_id) REFERENCES project_contract(id);

ALTER TABLE approval_flow
ADD COLUMN budget_id BIGINT COMMENT '关联的预算ID(用于审核预算)';

ALTER TABLE approval_flow
ADD CONSTRAINT fk_approval_flow_budget FOREIGN KEY (budget_id) REFERENCES budget(id);

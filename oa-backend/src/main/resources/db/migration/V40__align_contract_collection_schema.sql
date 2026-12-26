-- P2-A: 对齐合同付款条件与回款作废/关联模型
-- 注意：payment_collection.project_contract_id 由 V33 引入；本脚本不重复添加该列。

-- 1. 合同付款条件支持计划收款日期与排序
ALTER TABLE contract_payment_term
ADD COLUMN planned_date DATE NULL COMMENT '计划收款日期',
ADD COLUMN term_order INT NULL COMMENT '付款条件排序号';

CREATE INDEX idx_contract_payment_term_planned_date ON contract_payment_term(planned_date);

-- 2. 回款记录支持作废审计；project_contract_id 已在 V33 定义
ALTER TABLE payment_collection
ADD COLUMN void_reason TEXT NULL COMMENT '作废原因',
ADD COLUMN voided_by BIGINT NULL COMMENT '作废操作人ID',
ADD COLUMN void_time DATETIME NULL COMMENT '作废时间';

CREATE INDEX idx_payment_collection_project_date ON payment_collection(project_id, collection_date);

ALTER TABLE payment_collection
ADD CONSTRAINT fk_payment_collection_voided_by FOREIGN KEY (voided_by) REFERENCES user(id);

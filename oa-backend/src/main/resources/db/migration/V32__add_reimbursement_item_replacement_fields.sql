-- 为报销明细增加是否替票与备注字段
ALTER TABLE reimbursement_item
    ADD COLUMN IF NOT EXISTS has_replacement_ticket TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否替票' AFTER amount;

ALTER TABLE reimbursement_item
    ADD COLUMN IF NOT EXISTS remark VARCHAR(500) COMMENT '替票备注' AFTER has_replacement_ticket;

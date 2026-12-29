-- P2-C/P2-D: 统一客户回款至 payment_collection 并幂等迁移旧 payment 表中的历史客户回款
-- 前置依赖：V33（payment_collection.project_contract_id）与 V40（void_reason/voided_by/void_time）。
-- 兼容性：不修改、不删除 payment 表中的任何记录，报销打款（reimbursement_request_id IS NOT NULL）不受影响。

-- 1. 增加来源追踪列与查询索引
ALTER TABLE payment_collection
ADD COLUMN migrated_from_payment_id BIGINT NULL COMMENT '迁移自旧payment表的源记录ID';

CREATE UNIQUE INDEX uk_payment_collection_migrated_payment
ON payment_collection(migrated_from_payment_id);

CREATE INDEX idx_payment_collection_contract_status
ON payment_collection(project_contract_id, status);

-- 2. 幂等迁移历史客户回款（project_id 非空且未关联报销单）
INSERT INTO payment_collection (
    project_id,
    amount,
    collection_date,
    collection_method,
    payment_reference,
    status,
    remarks,
    project_contract_id,
    recorded_by,
    record_time,
    void_reason,
    migrated_from_payment_id
)
SELECT
    p.project_id,
    CAST(p.amount AS DOUBLE),
    p.payment_date,
    p.method,
    p.payment_id,
    CASE WHEN UPPER(COALESCE(p.status, '')) = 'CANCELLED' THEN 'VOID' ELSE 'RECORDED' END,
    p.remark,
    NULL,
    p.processor_id,
    NOW(),
    CASE WHEN UPPER(COALESCE(p.status, '')) = 'CANCELLED' THEN '从旧回款记录迁移（原状态已取消）' ELSE NULL END,
    p.id
FROM payment p
WHERE p.project_id IS NOT NULL
  AND p.reimbursement_request_id IS NULL
  AND p.amount IS NOT NULL
  AND p.payment_date IS NOT NULL
  AND NOT EXISTS (
      SELECT 1 FROM payment_collection pc WHERE pc.migrated_from_payment_id = p.id
  );

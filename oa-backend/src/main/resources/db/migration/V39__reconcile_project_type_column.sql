-- 项目类型字段 canonical 对齐：运行期 API/实体字段仍为 type，但数据库统一使用 V33 的 project_type。
-- 对已按 JPA 生成 legacy type 列的库，先复制历史值。legacy type 列暂时保留用于回滚核对，待生产验证后再单独评估删除。
UPDATE project
SET project_type = type
WHERE (project_type IS NULL OR project_type = '')
  AND type IS NOT NULL
  AND type <> '';

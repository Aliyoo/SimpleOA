-- 为请假申请表增加可选关联项目字段（支持项目制审批）
ALTER TABLE leave_request
    ADD COLUMN project_id BIGINT NULL COMMENT '关联项目ID';

CREATE INDEX idx_leave_request_project_id ON leave_request (project_id);

ALTER TABLE leave_request
    ADD CONSTRAINT fk_leave_request_project
        FOREIGN KEY (project_id) REFERENCES project (id)
            ON DELETE SET NULL;

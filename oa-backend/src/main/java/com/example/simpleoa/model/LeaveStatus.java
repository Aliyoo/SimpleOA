package com.example.simpleoa.model;

public enum LeaveStatus {
    DRAFT,                      // 草稿
    PENDING_MANAGER_APPROVAL,   // 待经理审批
    PENDING_LEADER_APPROVAL,    // 待领导审批（三段式预留节点）
    PENDING_HR_APPROVAL,        // 待人事审批
    APPROVED,                   // 审批通过
    REJECTED,                   // 已驳回
    CANCELLED                   // 已撤销
}

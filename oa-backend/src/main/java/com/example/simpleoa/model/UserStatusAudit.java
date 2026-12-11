package com.example.simpleoa.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.util.Date;

/**
 * 用户状态变更审计记录实体
 * 用于追踪人员状态的变更历史，满足合规要求
 * 
 * 注意：审计记录一旦创建不可修改或删除
 */
@Entity
@Table(name = "user_status_audit", indexes = {
    @Index(name = "idx_user_status_audit_user_id", columnList = "user_id"),
    @Index(name = "idx_user_status_audit_created_at", columnList = "created_at")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserStatusAudit {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    /**
     * 被变更状态的用户ID
     */
    @Column(name = "user_id", nullable = false)
    private Long userId;
    
    /**
     * 变更前的状态（首次创建时可为null）
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "old_status", length = 20)
    private PersonnelStatus oldStatus;
    
    /**
     * 变更后的状态
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 20)
    private PersonnelStatus newStatus;
    
    /**
     * 变更原因（离职时必填）
     */
    @Column(name = "change_reason", length = 500)
    private String changeReason;
    
    /**
     * 执行变更操作的用户ID
     */
    @Column(name = "operator_id", nullable = false)
    private Long operatorId;
    
    /**
     * 审计记录创建时间
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;
    
    /**
     * 创建审计记录的便捷构造方法
     */
    public UserStatusAudit(Long userId, PersonnelStatus oldStatus, PersonnelStatus newStatus, 
                           String changeReason, Long operatorId) {
        this.userId = userId;
        this.oldStatus = oldStatus;
        this.newStatus = newStatus;
        this.changeReason = changeReason;
        this.operatorId = operatorId;
        this.createdAt = new Date();
    }
    
    /**
     * 在持久化前自动设置创建时间
     */
    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = new Date();
        }
    }
}

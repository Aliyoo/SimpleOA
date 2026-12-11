package com.example.simpleoa.model;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.util.Date;

/**
 * 项目成员历史记录实体
 * 用于追踪项目成员的加入和退出时间，支持项目团队演变历史查询
 * 
 * Requirements: 3.1, 3.2
 */
@Entity
@Table(name = "project_member_history", indexes = {
    @Index(name = "idx_pmh_project_id", columnList = "project_id"),
    @Index(name = "idx_pmh_user_id", columnList = "user_id"),
    @Index(name = "idx_pmh_is_current", columnList = "is_current")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProjectMemberHistory {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    /**
     * 项目ID
     */
    @Column(name = "project_id", nullable = false)
    private Long projectId;
    
    /**
     * 成员用户ID
     */
    @Column(name = "user_id", nullable = false)
    private Long userId;
    
    /**
     * 加入项目日期
     */
    @Column(name = "join_date", nullable = false)
    @Temporal(TemporalType.DATE)
    private Date joinDate;
    
    /**
     * 离开项目日期（成员移除时设置）
     */
    @Column(name = "leave_date")
    @Temporal(TemporalType.DATE)
    private Date leaveDate;
    
    /**
     * 操作人ID（添加或移除成员的操作者）
     */
    @Column(name = "operator_id")
    private Long operatorId;
    
    /**
     * 是否为当前成员
     * true: 当前在项目中
     * false: 已从项目中移除
     */
    @Column(name = "is_current", nullable = false)
    private Boolean isCurrent = true;
    
    /**
     * 记录创建时间
     */
    @Column(name = "created_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date createdAt;
    
    /**
     * 记录更新时间
     */
    @Column(name = "updated_at")
    @Temporal(TemporalType.TIMESTAMP)
    private Date updatedAt;
    
    /**
     * 创建成员加入记录的便捷构造方法
     */
    public ProjectMemberHistory(Long projectId, Long userId, Date joinDate, Long operatorId) {
        this.projectId = projectId;
        this.userId = userId;
        this.joinDate = joinDate;
        this.operatorId = operatorId;
        this.isCurrent = true;
        this.createdAt = new Date();
        this.updatedAt = new Date();
    }
    
    /**
     * 在持久化前自动设置创建时间和更新时间
     */
    @PrePersist
    protected void onCreate() {
        Date now = new Date();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        if (this.updatedAt == null) {
            this.updatedAt = now;
        }
    }
    
    /**
     * 在更新前自动设置更新时间
     */
    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = new Date();
    }
    
    /**
     * 标记成员离开项目
     * @param leaveDate 离开日期
     */
    public void markAsLeft(Date leaveDate) {
        this.leaveDate = leaveDate;
        this.isCurrent = false;
    }
}

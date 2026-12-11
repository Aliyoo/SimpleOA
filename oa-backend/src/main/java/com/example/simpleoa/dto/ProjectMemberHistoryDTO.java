package com.example.simpleoa.dto;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.util.Date;

/**
 * 项目成员历史记录DTO
 * 包含成员和操作人的详细信息
 * 
 * Requirements: 3.3
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProjectMemberHistoryDTO {
    
    /**
     * 历史记录ID
     */
    private Long id;
    
    /**
     * 项目ID
     */
    private Long projectId;
    
    /**
     * 成员用户ID
     */
    private Long userId;
    
    /**
     * 成员用户名
     */
    private String userName;
    
    /**
     * 成员真实姓名
     */
    private String userRealName;
    
    /**
     * 成员部门
     */
    private String userDepartment;
    
    /**
     * 加入项目日期
     */
    private Date joinDate;
    
    /**
     * 离开项目日期
     */
    private Date leaveDate;
    
    /**
     * 操作人ID
     */
    private Long operatorId;
    
    /**
     * 操作人用户名
     */
    private String operatorName;
    
    /**
     * 操作人真实姓名
     */
    private String operatorRealName;
    
    /**
     * 是否为当前成员
     */
    private Boolean isCurrent;
    
    /**
     * 记录创建时间
     */
    private Date createdAt;
    
    /**
     * 记录更新时间
     */
    private Date updatedAt;
    
    /**
     * 操作类型描述（加入/离开）
     */
    public String getActionType() {
        return leaveDate == null ? "加入项目" : "离开项目";
    }
}

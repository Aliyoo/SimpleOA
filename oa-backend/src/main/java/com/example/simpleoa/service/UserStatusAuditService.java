package com.example.simpleoa.service;

import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.UserStatusAudit;

import java.util.List;

/**
 * 用户状态审计服务接口
 * 提供用户状态变更的审计记录功能
 */
public interface UserStatusAuditService {
    
    /**
     * 创建审计记录
     * 
     * @param userId 被变更状态的用户ID
     * @param oldStatus 变更前的状态
     * @param newStatus 变更后的状态
     * @param changeReason 变更原因
     * @param operatorId 执行变更操作的用户ID
     * @return 创建的审计记录
     */
    UserStatusAudit createAuditRecord(Long userId, PersonnelStatus oldStatus, 
                                       PersonnelStatus newStatus, String changeReason, 
                                       Long operatorId);
    
    /**
     * 获取用户的状态变更历史
     * 
     * @param userId 用户ID
     * @return 按时间降序排列的状态变更记录列表
     */
    List<UserStatusAudit> getStatusHistory(Long userId);
}

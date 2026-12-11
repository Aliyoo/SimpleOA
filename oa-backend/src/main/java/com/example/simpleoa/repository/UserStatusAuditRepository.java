package com.example.simpleoa.repository;

import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.UserStatusAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Date;
import java.util.List;

/**
 * 用户状态审计记录仓库
 * 提供审计记录的查询功能
 * 
 * 注意：此仓库不应提供update或delete方法，审计记录应保持不可变
 */
public interface UserStatusAuditRepository extends JpaRepository<UserStatusAudit, Long> {
    
    /**
     * 根据用户ID查询所有状态变更记录
     * 
     * @param userId 用户ID
     * @return 该用户的所有状态变更记录
     */
    List<UserStatusAudit> findByUserId(Long userId);
    
    /**
     * 根据用户ID查询状态变更记录，按创建时间降序排列
     * 用于获取用户的状态变更历史，最新的记录在前
     * 
     * @param userId 用户ID
     * @return 按时间降序排列的状态变更记录
     */
    List<UserStatusAudit> findByUserIdOrderByCreatedAtDesc(Long userId);
    
    /**
     * 根据操作者ID查询其执行的所有状态变更记录
     * 
     * @param operatorId 操作者ID
     * @return 该操作者执行的所有状态变更记录
     */
    List<UserStatusAudit> findByOperatorId(Long operatorId);
    
    /**
     * 根据新状态查询所有变更记录
     * 
     * @param newStatus 变更后的状态
     * @return 所有变更到该状态的记录
     */
    List<UserStatusAudit> findByNewStatus(PersonnelStatus newStatus);
    
    /**
     * 根据时间范围查询审计记录
     * 
     * @param startDate 开始时间
     * @param endDate 结束时间
     * @return 指定时间范围内的审计记录
     */
    List<UserStatusAudit> findByCreatedAtBetween(Date startDate, Date endDate);
}

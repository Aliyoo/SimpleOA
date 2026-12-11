package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.UserStatusAudit;
import com.example.simpleoa.repository.UserStatusAuditRepository;
import com.example.simpleoa.service.UserStatusAuditService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 用户状态审计服务实现
 * 负责记录和查询用户状态变更的审计日志
 */
@Service
public class UserStatusAuditServiceImpl implements UserStatusAuditService {
    
    private final UserStatusAuditRepository userStatusAuditRepository;
    
    public UserStatusAuditServiceImpl(UserStatusAuditRepository userStatusAuditRepository) {
        this.userStatusAuditRepository = userStatusAuditRepository;
    }
    
    @Override
    @Transactional
    public UserStatusAudit createAuditRecord(Long userId, PersonnelStatus oldStatus,
                                              PersonnelStatus newStatus, String changeReason,
                                              Long operatorId) {
        if (userId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        if (newStatus == null) {
            throw new IllegalArgumentException("新状态不能为空");
        }
        if (operatorId == null) {
            throw new IllegalArgumentException("操作者ID不能为空");
        }
        
        UserStatusAudit audit = new UserStatusAudit(userId, oldStatus, newStatus, changeReason, operatorId);
        return userStatusAuditRepository.save(audit);
    }
    
    @Override
    public List<UserStatusAudit> getStatusHistory(Long userId) {
        if (userId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        return userStatusAuditRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }
}

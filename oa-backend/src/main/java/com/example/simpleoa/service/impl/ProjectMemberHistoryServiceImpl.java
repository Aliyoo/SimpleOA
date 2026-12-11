package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.ProjectMemberHistory;
import com.example.simpleoa.repository.ProjectMemberHistoryRepository;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.repository.UserRepository;
import com.example.simpleoa.service.ProjectMemberHistoryService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;
import java.util.Optional;

/**
 * 项目成员历史服务实现
 * 
 * Requirements: 3.1, 3.2, 3.3
 */
@Service
public class ProjectMemberHistoryServiceImpl implements ProjectMemberHistoryService {
    
    private static final Logger logger = LoggerFactory.getLogger(ProjectMemberHistoryServiceImpl.class);
    
    private final ProjectMemberHistoryRepository memberHistoryRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    
    @Autowired
    public ProjectMemberHistoryServiceImpl(
            ProjectMemberHistoryRepository memberHistoryRepository,
            ProjectRepository projectRepository,
            UserRepository userRepository) {
        this.memberHistoryRepository = memberHistoryRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
    }
    
    /**
     * 记录成员加入项目
     * 
     * Property 6: 项目成员加入记录完整性
     * - 创建的记录必须包含非空的 projectId, userId, joinDate, operatorId
     * - 如果用户已是项目成员，则返回现有记录（幂等性）
     * 
     * Requirements: 3.1
     */
    @Override
    @Transactional
    public ProjectMemberHistory recordMemberJoin(Long projectId, Long userId, Long operatorId) {
        logger.info("Recording member join: projectId={}, userId={}, operatorId={}", 
                projectId, userId, operatorId);
        
        // 验证项目存在
        if (!projectRepository.existsById(projectId)) {
            throw new IllegalArgumentException("项目不存在: " + projectId);
        }
        
        // 验证用户存在
        if (!userRepository.existsById(userId)) {
            throw new IllegalArgumentException("用户不存在: " + userId);
        }
        
        // 检查用户是否已是当前项目成员
        Optional<ProjectMemberHistory> existingMember = memberHistoryRepository
                .findByProjectIdAndUserIdAndIsCurrent(projectId, userId, true);
        
        if (existingMember.isPresent()) {
            // 幂等处理：如果用户已是成员，直接返回现有记录
            logger.info("User {} is already a member of project {}. Returning existing record.", 
                    userId, projectId);
            return existingMember.get();
        }
        
        // 创建成员加入记录
        ProjectMemberHistory history = new ProjectMemberHistory();
        history.setProjectId(projectId);
        history.setUserId(userId);
        history.setJoinDate(new Date());
        history.setOperatorId(operatorId);
        history.setIsCurrent(true);
        history.setCreatedAt(new Date());
        history.setUpdatedAt(new Date());
        
        ProjectMemberHistory saved = memberHistoryRepository.save(history);
        logger.info("Member join recorded successfully: id={}", saved.getId());
        
        return saved;
    }
    
    /**
     * 记录成员离开项目（软删除）
     * 
     * Property 7: 项目成员移除软删除
     * - 不删除记录，而是设置 leaveDate 和 isCurrent=false
     * - 对于旧数据（没有加入记录的成员），自动创建一条完整的历史记录
     * 
     * Requirements: 3.2
     */
    @Override
    @Transactional
    public ProjectMemberHistory recordMemberLeave(Long projectId, Long userId, Long operatorId) {
        logger.info("Recording member leave: projectId={}, userId={}, operatorId={}", 
                projectId, userId, operatorId);
        
        // 验证项目存在
        if (!projectRepository.existsById(projectId)) {
            throw new IllegalArgumentException("项目不存在: " + projectId);
        }
        
        // 验证用户存在
        if (!userRepository.existsById(userId)) {
            throw new IllegalArgumentException("用户不存在: " + userId);
        }
        
        // 查找当前成员记录
        Optional<ProjectMemberHistory> currentMember = memberHistoryRepository
                .findByProjectIdAndUserIdAndIsCurrent(projectId, userId, true);
        
        ProjectMemberHistory history;
        Date now = new Date();
        
        if (currentMember.isEmpty()) {
            // 兼容旧数据：如果没有加入记录，创建一条完整的历史记录
            logger.info("No join record found for userId={}, projectId={}. Creating complete history record.", 
                    userId, projectId);
            history = new ProjectMemberHistory();
            history.setProjectId(projectId);
            history.setUserId(userId);
            history.setJoinDate(now); // 使用当前日期作为加入日期（无法确定实际加入时间）
            history.setLeaveDate(now);
            history.setOperatorId(operatorId);
            history.setIsCurrent(false);
            history.setCreatedAt(now);
            history.setUpdatedAt(now);
        } else {
            // 正常流程：更新现有记录
            history = currentMember.get();
            history.markAsLeft(now);
            history.setUpdatedAt(now);
            
            // 如果提供了操作人ID，更新操作人（记录谁执行了移除操作）
            if (operatorId != null) {
                history.setOperatorId(operatorId);
            }
        }
        
        ProjectMemberHistory saved = memberHistoryRepository.save(history);
        logger.info("Member leave recorded successfully: id={}, leaveDate={}", 
                saved.getId(), saved.getLeaveDate());
        
        return saved;
    }
    
    /**
     * 获取项目成员历史记录（包括当前和历史成员）
     * 
     * Requirements: 3.3
     */
    @Override
    @Transactional(readOnly = true)
    public List<ProjectMemberHistory> getProjectMemberHistory(Long projectId) {
        logger.info("Getting project member history: projectId={}", projectId);
        return memberHistoryRepository.findByProjectIdOrderByJoinDateDesc(projectId);
    }
    
    /**
     * 获取项目当前成员记录
     * 
     * Requirements: 3.3
     */
    @Override
    @Transactional(readOnly = true)
    public List<ProjectMemberHistory> getCurrentMembers(Long projectId) {
        logger.info("Getting current members: projectId={}", projectId);
        return memberHistoryRepository.findByProjectIdAndIsCurrent(projectId, true);
    }
    
    /**
     * 检查用户是否为项目当前成员
     */
    @Override
    @Transactional(readOnly = true)
    public boolean isCurrentMember(Long projectId, Long userId) {
        return memberHistoryRepository
                .findByProjectIdAndUserIdAndIsCurrent(projectId, userId, true)
                .isPresent();
    }
    
    /**
     * 获取项目成员历史记录（包含用户详细信息）
     * 
     * Requirements: 3.3
     */
    @Override
    @Transactional(readOnly = true)
    public List<com.example.simpleoa.dto.ProjectMemberHistoryDTO> getProjectMemberHistoryWithDetails(Long projectId) {
        logger.info("Getting project member history with details: projectId={}", projectId);
        
        List<ProjectMemberHistory> historyList = memberHistoryRepository.findByProjectIdOrderByJoinDateDesc(projectId);
        
        return historyList.stream().map(history -> {
            com.example.simpleoa.dto.ProjectMemberHistoryDTO dto = new com.example.simpleoa.dto.ProjectMemberHistoryDTO();
            dto.setId(history.getId());
            dto.setProjectId(history.getProjectId());
            dto.setUserId(history.getUserId());
            dto.setJoinDate(history.getJoinDate());
            dto.setLeaveDate(history.getLeaveDate());
            dto.setOperatorId(history.getOperatorId());
            dto.setIsCurrent(history.getIsCurrent());
            dto.setCreatedAt(history.getCreatedAt());
            dto.setUpdatedAt(history.getUpdatedAt());
            
            // 获取成员用户信息
            userRepository.findById(history.getUserId()).ifPresent(user -> {
                dto.setUserName(user.getUsername());
                dto.setUserRealName(user.getRealName());
                dto.setUserDepartment(user.getDepartment());
            });
            
            // 获取操作人信息
            if (history.getOperatorId() != null) {
                userRepository.findById(history.getOperatorId()).ifPresent(operator -> {
                    dto.setOperatorName(operator.getUsername());
                    dto.setOperatorRealName(operator.getRealName());
                });
            }
            
            return dto;
        }).collect(java.util.stream.Collectors.toList());
    }
}

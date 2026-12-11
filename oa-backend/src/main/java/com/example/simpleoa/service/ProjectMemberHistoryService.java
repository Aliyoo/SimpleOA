package com.example.simpleoa.service;

import com.example.simpleoa.dto.ProjectMemberHistoryDTO;
import com.example.simpleoa.model.ProjectMemberHistory;

import java.util.List;

/**
 * 项目成员历史服务接口
 * 提供项目成员加入、离开记录及历史查询功能
 * 
 * Requirements: 3.1, 3.2, 3.3
 */
public interface ProjectMemberHistoryService {
    
    /**
     * 记录成员加入项目
     * 
     * @param projectId 项目ID
     * @param userId 用户ID
     * @param operatorId 操作人ID
     * @return 创建的历史记录
     * @throws IllegalArgumentException 如果项目或用户不存在
     * @throws IllegalStateException 如果用户已是当前项目成员
     * 
     * Requirements: 3.1
     */
    ProjectMemberHistory recordMemberJoin(Long projectId, Long userId, Long operatorId);
    
    /**
     * 记录成员离开项目（软删除）
     * 
     * @param projectId 项目ID
     * @param userId 用户ID
     * @param operatorId 操作人ID
     * @return 更新后的历史记录
     * @throws IllegalArgumentException 如果项目或用户不存在
     * @throws IllegalStateException 如果用户不是当前项目成员
     * 
     * Requirements: 3.2
     */
    ProjectMemberHistory recordMemberLeave(Long projectId, Long userId, Long operatorId);
    
    /**
     * 获取项目成员历史记录（包括当前和历史成员）
     * 
     * @param projectId 项目ID
     * @return 项目的所有成员历史记录
     * 
     * Requirements: 3.3
     */
    List<ProjectMemberHistory> getProjectMemberHistory(Long projectId);
    
    /**
     * 获取项目成员历史记录（包含用户详细信息）
     * 
     * @param projectId 项目ID
     * @return 项目的所有成员历史记录DTO
     * 
     * Requirements: 3.3
     */
    List<ProjectMemberHistoryDTO> getProjectMemberHistoryWithDetails(Long projectId);
    
    /**
     * 获取项目当前成员记录
     * 
     * @param projectId 项目ID
     * @return 当前项目成员的历史记录
     * 
     * Requirements: 3.3
     */
    List<ProjectMemberHistory> getCurrentMembers(Long projectId);
    
    /**
     * 检查用户是否为项目当前成员
     * 
     * @param projectId 项目ID
     * @param userId 用户ID
     * @return 是否为当前成员
     */
    boolean isCurrentMember(Long projectId, Long userId);
}

package com.example.simpleoa.repository;

import com.example.simpleoa.model.ProjectMemberHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * 项目成员历史记录仓库
 * 提供项目成员历史的查询功能
 * 
 * Requirements: 3.1, 3.2, 3.3
 */
public interface ProjectMemberHistoryRepository extends JpaRepository<ProjectMemberHistory, Long> {
    
    /**
     * 根据项目ID查询所有成员历史记录（包括当前和历史成员）
     * 
     * @param projectId 项目ID
     * @return 该项目的所有成员历史记录
     */
    List<ProjectMemberHistory> findByProjectId(Long projectId);
    
    /**
     * 根据项目ID和当前状态查询成员记录
     * 用于获取当前项目成员或历史成员
     * 
     * @param projectId 项目ID
     * @param isCurrent 是否为当前成员
     * @return 符合条件的成员记录
     */
    List<ProjectMemberHistory> findByProjectIdAndIsCurrent(Long projectId, Boolean isCurrent);
    
    /**
     * 根据项目ID和用户ID查询成员记录
     * 用于检查用户在项目中的历史记录
     * 
     * @param projectId 项目ID
     * @param userId 用户ID
     * @return 该用户在该项目中的所有记录
     */
    List<ProjectMemberHistory> findByProjectIdAndUserId(Long projectId, Long userId);
    
    /**
     * 根据项目ID和用户ID查询当前成员记录
     * 用于检查用户是否为当前项目成员
     * 
     * @param projectId 项目ID
     * @param userId 用户ID
     * @param isCurrent 是否为当前成员
     * @return 符合条件的成员记录（如果存在）
     */
    Optional<ProjectMemberHistory> findByProjectIdAndUserIdAndIsCurrent(Long projectId, Long userId, Boolean isCurrent);
    
    /**
     * 根据用户ID查询其参与的所有项目历史
     * 
     * @param userId 用户ID
     * @return 该用户参与的所有项目记录
     */
    List<ProjectMemberHistory> findByUserId(Long userId);
    
    /**
     * 根据用户ID和当前状态查询项目记录
     * 用于获取用户当前参与的项目或历史参与的项目
     * 
     * @param userId 用户ID
     * @param isCurrent 是否为当前成员
     * @return 符合条件的项目记录
     */
    List<ProjectMemberHistory> findByUserIdAndIsCurrent(Long userId, Boolean isCurrent);
    
    /**
     * 根据项目ID查询成员历史，按加入日期降序排列
     * 
     * @param projectId 项目ID
     * @return 按加入日期降序排列的成员记录
     */
    List<ProjectMemberHistory> findByProjectIdOrderByJoinDateDesc(Long projectId);
}

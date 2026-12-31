package com.example.simpleoa.repository;

import com.example.simpleoa.model.Task;
import com.example.simpleoa.model.User;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TaskRepository extends JpaRepository<Task, Long> {
    List<Task> findByProjectId(Long projectId);
    
    // 根据指派用户查找任务
    List<Task> findByAssignee(User assignee);
    
    // 统计指派给特定用户的任务数量
    long countByAssignee(User assignee);
    
    // 统计指派给特定用户且状态不为已完成的任务数量
    @Query("SELECT COUNT(t) FROM Task t WHERE t.assignee = :assignee AND t.status != 'DONE'")
    long countPendingTasksByAssignee(@Param("assignee") User assignee);

    // 仪表盘：查询指派给特定用户的未完成任务（按截止日期升序）
    @Query("SELECT t FROM Task t LEFT JOIN FETCH t.project WHERE t.assignee = :assignee AND (t.status IS NULL OR t.status != 'DONE') ORDER BY CASE WHEN t.dueDate IS NULL THEN 1 ELSE 0 END ASC, t.dueDate ASC, t.id DESC")
    List<Task> findPendingTasksByAssignee(@Param("assignee") User assignee, Pageable pageable);
}

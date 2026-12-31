package com.example.simpleoa.repository;

import com.example.simpleoa.dto.ReimbursementSummaryDTO;
import com.example.simpleoa.model.ReimbursementRequest;
import com.example.simpleoa.model.ReimbursementStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface ReimbursementRequestRepository extends JpaRepository<ReimbursementRequest, Long> {

    long countByProjectId(Long projectId);

    @Query("SELECT DISTINCT r FROM ReimbursementRequest r " +
           "LEFT JOIN FETCH r.items " +
           "WHERE r.project.id = :projectId " +
           "AND r.status = :status " +
           "AND r.createTime >= :startDateTime " +
           "AND r.createTime <= :endDateTime")
    List<ReimbursementRequest> findByProjectIdAndStatusAndCreateTimeBetweenWithItems(
            @Param("projectId") Long projectId,
            @Param("status") ReimbursementStatus status,
            @Param("startDateTime") LocalDateTime startDateTime,
            @Param("endDateTime") LocalDateTime endDateTime);

    /**
     * 查询申请人的报销申请（保留给集成测试等场景使用）。
     * 注意：不要在此类分页查询上叠加 items 集合抓取（EntityGraph/JOIN FETCH），
     * 集合抓取 + 分页会让 Hibernate 退化为内存分页（HHH000104），全表加载后截取一页。
     */
    Page<ReimbursementRequest> findByApplicantId(Long applicantId, Pageable pageable);

    /**
     * 带筛选条件的列表查询（普通用户的报销列表），DTO 投影，分页在 SQL 层完成。
     * 注意：project 用显式 LEFT JOIN，隐式路径 r.project.name 是内连接语义，
     * 会把没有关联项目的报销单过滤掉。
     */
    @Query("SELECT new com.example.simpleoa.dto.ReimbursementSummaryDTO(" +
           "r.id, r.title, r.totalAmount, r.status, r.createTime, r.applicant.realName, p.name, r.destination, r.tripStart, r.tripEnd) " +
           "FROM ReimbursementRequest r LEFT JOIN r.project p " +
           "WHERE r.applicant.id = :applicantId " +
           "AND (:status IS NULL OR r.status = :status) " +
           "AND (:startDate IS NULL OR r.createTime >= :startDate) " +
           "AND (:endDate IS NULL OR r.createTime <= :endDate) " +
           "AND (:keyword IS NULL OR LOWER(r.title) LIKE LOWER(CONCAT('%', :keyword, '%'))) " +
           "ORDER BY r.createTime DESC")
    Page<ReimbursementSummaryDTO> findSummariesByApplicantId(
            @Param("applicantId") Long applicantId,
            @Param("status") ReimbursementStatus status,
            @Param("startDate") LocalDateTime startDate,
            @Param("endDate") LocalDateTime endDate,
            @Param("keyword") String keyword,
            Pageable pageable);

    /**
     * 按单个状态查询列表（财务审查），DTO 投影。
     */
    @Query("SELECT new com.example.simpleoa.dto.ReimbursementSummaryDTO(" +
           "r.id, r.title, r.totalAmount, r.status, r.createTime, r.applicant.realName, p.name, r.destination, r.tripStart, r.tripEnd) " +
           "FROM ReimbursementRequest r LEFT JOIN r.project p " +
           "WHERE r.status = :status ORDER BY r.createTime DESC")
    Page<ReimbursementSummaryDTO> findSummariesByStatus(@Param("status") ReimbursementStatus status, Pageable pageable);

    /**
     * 按多个状态查询列表（财务人员全流程查看），DTO 投影。
     */
    @Query("SELECT new com.example.simpleoa.dto.ReimbursementSummaryDTO(" +
           "r.id, r.title, r.totalAmount, r.status, r.createTime, r.applicant.realName, p.name, r.destination, r.tripStart, r.tripEnd) " +
           "FROM ReimbursementRequest r LEFT JOIN r.project p " +
           "WHERE r.status IN :statuses ORDER BY r.createTime DESC")
    Page<ReimbursementSummaryDTO> findSummariesByStatuses(@Param("statuses") List<ReimbursementStatus> statuses, Pageable pageable);

    /**
     * 按状态聚合统计（count/sum），替代"按状态全量加载实体后在 Java 里求和"。
     */
    @Query("SELECT r.status AS status, COUNT(r) AS cnt, SUM(r.totalAmount) AS totalAmount " +
           "FROM ReimbursementRequest r GROUP BY r.status")
    List<StatusAggregateProjection> aggregateByStatus();

    interface StatusAggregateProjection {
        ReimbursementStatus getStatus();
        Long getCnt();
        BigDecimal getTotalAmount();
    }

    /**
     * 用户维度统计的轻量投影：只取统计需要的三个标量字段，不加载实体关联。
     */
    @Query("SELECT r.id AS id, r.status AS status, r.totalAmount AS totalAmount " +
           "FROM ReimbursementRequest r " +
           "WHERE r.applicant.id = :applicantId AND r.createTime BETWEEN :startTime AND :endTime")
    List<LightProjection> findLightByApplicantIdAndCreateTimeBetween(
            @Param("applicantId") Long applicantId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime);

    interface LightProjection {
        Long getId();
        ReimbursementStatus getStatus();
        BigDecimal getTotalAmount();
    }

    // 仪表盘：按时间范围统计有效报销金额与笔数（排除指定状态如 DRAFT/REJECTED）
    @Query("SELECT COUNT(r), COALESCE(SUM(r.totalAmount), 0) FROM ReimbursementRequest r " +
           "WHERE r.createTime >= :start AND r.createTime <= :end " +
           "AND r.status NOT IN :excludedStatuses")
    List<Object[]> sumAndCountByCreateTimeBetweenExcludingStatuses(
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("excludedStatuses") List<ReimbursementStatus> excludedStatuses);

    // 仪表盘：当前用户处于指定状态的报销数量
    long countByApplicantIdAndStatusIn(Long applicantId, List<ReimbursementStatus> statuses);

    // 仪表盘：当前用户近期报销申请
    List<ReimbursementRequest> findTop5ByApplicantIdOrderByCreateTimeDesc(Long applicantId);
}

package com.example.simpleoa.repository;

import com.example.simpleoa.dto.ApprovalListItemDTO;
import com.example.simpleoa.model.ApprovalFlow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.Date;
import java.util.List;

public interface ApprovalFlowRepository extends JpaRepository<ApprovalFlow, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT af FROM ApprovalFlow af WHERE af.id = :id")
    java.util.Optional<ApprovalFlow> findByIdForUpdate(@Param("id") Long id);

    List<ApprovalFlow> findByWorkTimeRecordId(Long workTimeRecordId);

    List<ApprovalFlow> findByLeaveRequestId(Long leaveRequestId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT af FROM ApprovalFlow af WHERE af.leaveRequest.id = :leaveRequestId AND af.status = 'PENDING'")
    List<ApprovalFlow> findPendingByLeaveRequestIdForUpdate(@Param("leaveRequestId") Long leaveRequestId);

    List<ApprovalFlow> findByBusinessTripRequestId(Long businessTripRequestId);

    List<ApprovalFlow> findByReimbursementRequestId(Long reimbursementRequestId);

    List<ApprovalFlow> findByBudgetIdOrderByCreateTimeDescIdDesc(Long budgetId);

    void deleteByBudgetId(Long budgetId);

    List<ApprovalFlow> findByApproverId(Long approverId);

    @Query("SELECT af FROM ApprovalFlow af " +
           "LEFT JOIN FETCH af.approver " +
           "LEFT JOIN FETCH af.workTimeRecord wtr " +
           "LEFT JOIN FETCH wtr.user " +
           "LEFT JOIN FETCH wtr.project " +
           "LEFT JOIN FETCH af.leaveRequest lr " +
           "LEFT JOIN FETCH lr.applicant " +
           "LEFT JOIN FETCH lr.project " +
           "LEFT JOIN FETCH af.businessTripRequest btr " +
           "LEFT JOIN FETCH btr.applicant " +
           "LEFT JOIN FETCH af.reimbursementRequest rr " +
           "LEFT JOIN FETCH rr.applicant " +
           "LEFT JOIN FETCH rr.project " +
           "WHERE af.approver.id = :approverId")
    List<ApprovalFlow> findByApproverIdWithDetails(@Param("approverId") Long approverId);

    List<ApprovalFlow> findByRequestType(String requestType);

    List<ApprovalFlow> findByStatus(String status);

    @Query("SELECT af FROM ApprovalFlow af " +
           "LEFT JOIN FETCH af.approver " +
           "LEFT JOIN FETCH af.workTimeRecord wtr " +
           "LEFT JOIN FETCH wtr.user " +
           "LEFT JOIN FETCH wtr.project " +
           "LEFT JOIN FETCH af.leaveRequest lr " +
           "LEFT JOIN FETCH lr.applicant " +
           "LEFT JOIN FETCH lr.project " +
           "LEFT JOIN FETCH af.businessTripRequest btr " +
           "LEFT JOIN FETCH btr.applicant " +
           "LEFT JOIN FETCH af.reimbursementRequest rr " +
           "LEFT JOIN FETCH rr.applicant " +
           "LEFT JOIN FETCH rr.project " +
           "WHERE af.approver.id = :approverId " +
           "AND af.status = :status")
    List<ApprovalFlow> findByApproverIdAndStatus(@Param("approverId") Long approverId, 
                                                 @Param("status") String status);

    List<ApprovalFlow> findHistoryById(Long flowId);

    // 新增：按创建时间范围查询
    List<ApprovalFlow> findByCreateTimeBetween(Date startDate, Date endDate);

    // 新增：按审批人ID和创建时间范围查询
    @Query("SELECT af FROM ApprovalFlow af " +
           "LEFT JOIN FETCH af.approver " +
           "LEFT JOIN FETCH af.workTimeRecord wtr " +
           "LEFT JOIN FETCH wtr.user " +
           "LEFT JOIN FETCH wtr.project " +
           "LEFT JOIN FETCH af.leaveRequest lr " +
           "LEFT JOIN FETCH lr.applicant " +
           "LEFT JOIN FETCH lr.project " +
           "LEFT JOIN FETCH af.businessTripRequest btr " +
           "LEFT JOIN FETCH btr.applicant " +
           "LEFT JOIN FETCH af.reimbursementRequest rr " +
           "LEFT JOIN FETCH rr.applicant " +
           "LEFT JOIN FETCH rr.project " +
           "WHERE af.approver.id = :approverId " +
           "AND af.createTime BETWEEN :startDate AND :endDate")
    List<ApprovalFlow> findByApproverIdAndCreateTimeBetween(@Param("approverId") Long approverId, 
                                                            @Param("startDate") Date startDate, 
                                                            @Param("endDate") Date endDate);

    // 新增：按审批人ID、请求类型和状态查询
    @Query("SELECT af FROM ApprovalFlow af " +
           "LEFT JOIN FETCH af.approver " +
           "LEFT JOIN FETCH af.workTimeRecord wtr " +
           "LEFT JOIN FETCH wtr.user " +
           "LEFT JOIN FETCH wtr.project " +
           "LEFT JOIN FETCH af.leaveRequest lr " +
           "LEFT JOIN FETCH lr.applicant " +
           "LEFT JOIN FETCH lr.project " +
           "LEFT JOIN FETCH af.businessTripRequest btr " +
           "LEFT JOIN FETCH btr.applicant " +
           "LEFT JOIN FETCH af.reimbursementRequest rr " +
           "LEFT JOIN FETCH rr.applicant " +
           "LEFT JOIN FETCH rr.project " +
           "WHERE af.approver.id = :approverId " +
           "AND af.requestType = :requestType " +
           "AND af.status = :status")
    List<ApprovalFlow> findByApproverIdAndRequestTypeAndStatus(@Param("approverId") Long approverId, 
                                                               @Param("requestType") String requestType, 
                                                               @Param("status") String status);

    // 新增：按审批人ID和请求类型查询
    @Query("SELECT af FROM ApprovalFlow af " +
           "LEFT JOIN FETCH af.approver " +
           "LEFT JOIN FETCH af.workTimeRecord wtr " +
           "LEFT JOIN FETCH wtr.user " +
           "LEFT JOIN FETCH wtr.project " +
           "LEFT JOIN FETCH af.leaveRequest lr " +
           "LEFT JOIN FETCH lr.applicant " +
           "LEFT JOIN FETCH lr.project " +
           "LEFT JOIN FETCH af.businessTripRequest btr " +
           "LEFT JOIN FETCH btr.applicant " +
           "LEFT JOIN FETCH af.reimbursementRequest rr " +
           "LEFT JOIN FETCH rr.applicant " +
           "LEFT JOIN FETCH rr.project " +
           "WHERE af.approver.id = :approverId " +
           "AND af.requestType = :requestType")
    List<ApprovalFlow> findByApproverIdAndRequestType(@Param("approverId") Long approverId, 
                                                      @Param("requestType") String requestType);

    // 新增：按审批人ID、创建时间范围和请求类型查询
    @Query("SELECT af FROM ApprovalFlow af " +
           "LEFT JOIN FETCH af.approver " +
           "LEFT JOIN FETCH af.workTimeRecord wtr " +
           "LEFT JOIN FETCH wtr.user " +
           "LEFT JOIN FETCH wtr.project " +
           "LEFT JOIN FETCH af.leaveRequest lr " +
           "LEFT JOIN FETCH lr.applicant " +
           "LEFT JOIN FETCH lr.project " +
           "LEFT JOIN FETCH af.businessTripRequest btr " +
           "LEFT JOIN FETCH btr.applicant " +
           "LEFT JOIN FETCH af.reimbursementRequest rr " +
           "LEFT JOIN FETCH rr.applicant " +
           "LEFT JOIN FETCH rr.project " +
           "WHERE af.approver.id = :approverId " +
           "AND af.createTime BETWEEN :startDate AND :endDate " +
           "AND af.requestType = :requestType")
    List<ApprovalFlow> findByApproverIdAndCreateTimeBetweenAndRequestType(
            @Param("approverId") Long approverId, 
            @Param("startDate") Date startDate, 
            @Param("endDate") Date endDate, 
            @Param("requestType") String requestType);

    // 新增：按审批人ID、创建时间范围和状态查询
    @Query("SELECT af FROM ApprovalFlow af " +
           "LEFT JOIN FETCH af.approver " +
           "LEFT JOIN FETCH af.workTimeRecord wtr " +
           "LEFT JOIN FETCH wtr.user " +
           "LEFT JOIN FETCH wtr.project " +
           "LEFT JOIN FETCH af.leaveRequest lr " +
           "LEFT JOIN FETCH lr.applicant " +
           "LEFT JOIN FETCH lr.project " +
           "LEFT JOIN FETCH af.businessTripRequest btr " +
           "LEFT JOIN FETCH btr.applicant " +
           "LEFT JOIN FETCH af.reimbursementRequest rr " +
           "LEFT JOIN FETCH rr.applicant " +
           "LEFT JOIN FETCH rr.project " +
           "WHERE af.approver.id = :approverId " +
           "AND af.createTime BETWEEN :startDate AND :endDate " +
           "AND af.status = :status")
    List<ApprovalFlow> findByApproverIdAndCreateTimeBetweenAndStatus(
            @Param("approverId") Long approverId, 
            @Param("startDate") Date startDate, 
            @Param("endDate") Date endDate, 
            @Param("status") String status);

    // 新增：按审批人ID、创建时间范围、请求类型和状态查询
    @Query("SELECT af FROM ApprovalFlow af " +
           "LEFT JOIN FETCH af.approver " +
           "LEFT JOIN FETCH af.workTimeRecord wtr " +
           "LEFT JOIN FETCH wtr.user " +
           "LEFT JOIN FETCH wtr.project " +
           "LEFT JOIN FETCH af.leaveRequest lr " +
           "LEFT JOIN FETCH lr.applicant " +
           "LEFT JOIN FETCH lr.project " +
           "LEFT JOIN FETCH af.businessTripRequest btr " +
           "LEFT JOIN FETCH btr.applicant " +
           "LEFT JOIN FETCH af.reimbursementRequest rr " +
           "LEFT JOIN FETCH rr.applicant " +
           "LEFT JOIN FETCH rr.project " +
           "WHERE af.approver.id = :approverId " +
           "AND af.createTime BETWEEN :startDate AND :endDate " +
           "AND af.requestType = :requestType " +
           "AND af.status = :status")
    List<ApprovalFlow> findByApproverIdAndCreateTimeBetweenAndRequestTypeAndStatus(
            @Param("approverId") Long approverId, 
            @Param("startDate") Date startDate, 
            @Param("endDate") Date endDate, 
            @Param("requestType") String requestType, 
            @Param("status") String status);

    // 新增：分页查询我的审批
    @Query("SELECT af FROM ApprovalFlow af " +
           "LEFT JOIN FETCH af.approver " +
           "LEFT JOIN FETCH af.workTimeRecord wtr " +
           "LEFT JOIN FETCH wtr.user " +
           "LEFT JOIN FETCH wtr.project " +
           "LEFT JOIN FETCH af.leaveRequest lr " +
           "LEFT JOIN FETCH lr.applicant " +
           "LEFT JOIN FETCH lr.project " +
           "LEFT JOIN FETCH af.businessTripRequest btr " +
           "LEFT JOIN FETCH btr.applicant " +
           "LEFT JOIN FETCH af.reimbursementRequest rr " +
           "LEFT JOIN FETCH rr.applicant " +
           "LEFT JOIN FETCH rr.project " +
           "WHERE af.approver.id = :approverId")
    Page<ApprovalFlow> findByApproverIdWithDetailsPaged(@Param("approverId") Long approverId, Pageable pageable);

    // 新增：按工时记录项目ID查询
    @Query("SELECT af FROM ApprovalFlow af " +
           "WHERE af.requestType = 'WORKTIME' " +
           "AND af.workTimeRecord.project.id = :projectId")
    List<ApprovalFlow> findByWorkTimeRecordProjectId(@Param("projectId") Long projectId);

    // 新增：批量更新审批状态
    @Modifying
    @Query("UPDATE ApprovalFlow af SET af.status = :status, af.updateTime = :updateTime " +
           "WHERE af.id IN :ids AND af.status = 'PENDING'")
    int batchUpdateStatus(@Param("ids") List<Long> ids, @Param("status") String status, @Param("updateTime") Date updateTime);
    
    // 新增：根据报销请求ID、请求类型和状态查询审批流程
    @Query("SELECT af FROM ApprovalFlow af " +
           "LEFT JOIN FETCH af.approver " +
           "LEFT JOIN FETCH af.approver.roles " +
           "WHERE af.reimbursementRequest.id = :reimbursementRequestId " +
           "AND af.requestType = :requestType " +
           "AND af.status = :status")
    List<ApprovalFlow> findByReimbursementRequestIdAndRequestTypeAndStatus(
            @Param("reimbursementRequestId") Long reimbursementRequestId,
            @Param("requestType") String requestType,
            @Param("status") String status);

    // 优化：统一的动态查询方法，支持所有筛选条件组合
    @Query("SELECT af FROM ApprovalFlow af " +
           "LEFT JOIN FETCH af.approver " +
           "LEFT JOIN FETCH af.workTimeRecord wtr " +
           "LEFT JOIN FETCH wtr.user " +
           "LEFT JOIN FETCH wtr.project " +
           "LEFT JOIN FETCH af.leaveRequest lr " +
           "LEFT JOIN FETCH lr.applicant " +
           "LEFT JOIN FETCH lr.project " +
           "LEFT JOIN FETCH af.businessTripRequest btr " +
           "LEFT JOIN FETCH btr.applicant " +
           "LEFT JOIN FETCH af.reimbursementRequest rr " +
           "LEFT JOIN FETCH rr.applicant " +
           "LEFT JOIN FETCH rr.project " +
           "LEFT JOIN FETCH af.budget b " +
           "LEFT JOIN FETCH b.createdBy " +
           "LEFT JOIN FETCH b.project " +
           "WHERE af.approver.id = :approverId " +
           "AND (:startDate IS NULL OR af.createTime >= :startDate) " +
           "AND (:endDate IS NULL OR af.createTime <= :endDate) " +
           "AND (:requestType IS NULL OR af.requestType = :requestType OR (:requestType = 'BUDGET' AND af.requestType IN ('BUDGET_APPROVAL', 'BUDGET_CHANGE'))) " +
           "AND (:status IS NULL OR af.status = :status) " +
           "AND (:projectId IS NULL OR " +
           "     (af.requestType = 'WORKTIME' AND af.workTimeRecord.project.id = :projectId)) " +
           "AND (" +
           "     af.requestType <> 'REIMBURSEMENT' OR " +
           "     af.reimbursementRequest IS NULL OR " +
           "     NOT EXISTS (" +
           "         SELECT 1 FROM ApprovalFlow newer " +
           "         WHERE newer.approver.id = af.approver.id " +
           "         AND newer.requestType = af.requestType " +
           "         AND newer.reimbursementRequest.id = af.reimbursementRequest.id " +
           "         AND (" +
           "             newer.createTime > af.createTime OR " +
           "             (newer.createTime = af.createTime AND newer.id > af.id)" +
           "         )" +
           "     )" +
           ")")
    List<ApprovalFlow> findByApproverIdWithFilters(
            @Param("approverId") Long approverId,
            @Param("startDate") Date startDate,
            @Param("endDate") Date endDate,
            @Param("requestType") String requestType,
            @Param("status") String status,
            @Param("projectId") Long projectId);

    // 优化：统一的动态分页查询方法，支持所有筛选条件组合
    @Query(
           value = "SELECT af FROM ApprovalFlow af " +
           "LEFT JOIN FETCH af.approver " +
           "LEFT JOIN FETCH af.workTimeRecord wtr " +
           "LEFT JOIN FETCH wtr.user " +
           "LEFT JOIN FETCH wtr.project " +
           "LEFT JOIN FETCH af.leaveRequest lr " +
           "LEFT JOIN FETCH lr.applicant " +
           "LEFT JOIN FETCH lr.project " +
           "LEFT JOIN FETCH af.businessTripRequest btr " +
           "LEFT JOIN FETCH btr.applicant " +
           "LEFT JOIN FETCH af.reimbursementRequest rr " +
           "LEFT JOIN FETCH rr.applicant " +
           "LEFT JOIN FETCH rr.project " +
           "LEFT JOIN FETCH af.budget b " +
           "LEFT JOIN FETCH b.createdBy " +
           "LEFT JOIN FETCH b.project " +
           "WHERE af.approver.id = :approverId " +
           "AND (:startDate IS NULL OR af.createTime >= :startDate) " +
           "AND (:endDate IS NULL OR af.createTime <= :endDate) " +
           "AND (:requestType IS NULL OR af.requestType = :requestType OR (:requestType = 'BUDGET' AND af.requestType IN ('BUDGET_APPROVAL', 'BUDGET_CHANGE'))) " +
           "AND (:status IS NULL OR af.status = :status) " +
           "AND (:projectId IS NULL OR " +
           "     (af.requestType = 'WORKTIME' AND af.workTimeRecord.project.id = :projectId)) " +
           "AND (" +
           "     af.requestType <> 'REIMBURSEMENT' OR " +
           "     af.reimbursementRequest IS NULL OR " +
           "     NOT EXISTS (" +
           "         SELECT 1 FROM ApprovalFlow newer " +
           "         WHERE newer.approver.id = af.approver.id " +
           "         AND newer.requestType = af.requestType " +
           "         AND newer.reimbursementRequest.id = af.reimbursementRequest.id " +
           "         AND (" +
           "             newer.createTime > af.createTime OR " +
           "             (newer.createTime = af.createTime AND newer.id > af.id)" +
           "         )" +
           "     )" +
           ")",
           countQuery = "SELECT COUNT(af) FROM ApprovalFlow af " +
           "WHERE af.approver.id = :approverId " +
           "AND (:startDate IS NULL OR af.createTime >= :startDate) " +
           "AND (:endDate IS NULL OR af.createTime <= :endDate) " +
           "AND (:requestType IS NULL OR af.requestType = :requestType) " +
           "AND (:status IS NULL OR af.status = :status) " +
           "AND (:projectId IS NULL OR " +
           "     (af.requestType = 'WORKTIME' AND af.workTimeRecord.project.id = :projectId)) " +
           "AND (" +
           "     af.requestType <> 'REIMBURSEMENT' OR " +
           "     af.reimbursementRequest IS NULL OR " +
           "     NOT EXISTS (" +
           "         SELECT 1 FROM ApprovalFlow newer " +
           "         WHERE newer.approver.id = af.approver.id " +
           "         AND newer.requestType = af.requestType " +
           "         AND newer.reimbursementRequest.id = af.reimbursementRequest.id " +
           "         AND (" +
           "             newer.createTime > af.createTime OR " +
           "             (newer.createTime = af.createTime AND newer.id > af.id)" +
           "         )" +
           "     )" +
           ")")
    Page<ApprovalFlow> findByApproverIdWithFiltersPaged(
            @Param("approverId") Long approverId,
            @Param("startDate") Date startDate,
            @Param("endDate") Date endDate,
            @Param("requestType") String requestType,
            @Param("status") String status,
            @Param("projectId") Long projectId,
            Pageable pageable);

    // 优化：我的审批列表 DTO 投影分页查询，替代实体抓取。
    // 只 SELECT 列表页所需标量字段并显式 LEFT JOIN，不抓取 af.approver，
    // 避免实体序列化时懒加载关联（User.roles、Project.members 等）产生 N+1。
    // 筛选语义与 findByApproverIdWithFiltersPaged 完全一致。
    @Query(
           value = "SELECT new com.example.simpleoa.dto.ApprovalListItemDTO(" +
           "af.id, af.requestType, af.status, af.comment, af.createTime, af.updateTime, af.approvalTime, " +
           "wtr.id, wtr.date, wtr.hours, wtr.workType, wtr.description, " +
           "wtrUser.id, wtrUser.realName, wtrUser.username, wtrProject.id, wtrProject.name, " +
           "lr.id, lr.status, lr.leaveType, lr.startDate, lr.endDate, lr.reason, lr.leaveDays, lr.comment, " +
           "lrProject.id, lrProject.name, " +
           "lrApplicant.id, lrApplicant.realName, lrApplicant.username, " +
           "btr.id, btr.destination, btr.startDate, btr.endDate, btr.status, btr.purpose, btr.days, " +
           "btrApplicant.id, btrApplicant.realName, btrApplicant.username, " +
           "rr.id, rr.title, rr.totalAmount, rr.status, " +
           "rrApplicant.id, rrApplicant.realName, rrApplicant.username, rrProject.id, rrProject.name, " +
           "b.id, b.name, b.totalAmount, b.approvalStatus, b.version, " +
           "bCreator.id, bCreator.realName, bCreator.username, bProject.id, bProject.name) " +
           "FROM ApprovalFlow af " +
           "LEFT JOIN af.workTimeRecord wtr " +
           "LEFT JOIN wtr.user wtrUser " +
           "LEFT JOIN wtr.project wtrProject " +
           "LEFT JOIN af.leaveRequest lr " +
           "LEFT JOIN lr.applicant lrApplicant " +
           "LEFT JOIN lr.project lrProject " +
           "LEFT JOIN af.businessTripRequest btr " +
           "LEFT JOIN btr.applicant btrApplicant " +
           "LEFT JOIN af.reimbursementRequest rr " +
           "LEFT JOIN rr.applicant rrApplicant " +
           "LEFT JOIN rr.project rrProject " +
           "LEFT JOIN af.budget b " +
           "LEFT JOIN b.createdBy bCreator " +
           "LEFT JOIN b.project bProject " +
           "WHERE af.approver.id = :approverId " +
           "AND (:startDate IS NULL OR af.createTime >= :startDate) " +
           "AND (:endDate IS NULL OR af.createTime <= :endDate) " +
           "AND (:requestType IS NULL OR af.requestType = :requestType OR (:requestType = 'BUDGET' AND af.requestType IN ('BUDGET_APPROVAL', 'BUDGET_CHANGE'))) " +
           "AND (:status IS NULL OR af.status = :status) " +
           "AND (:projectId IS NULL OR " +
           "     (af.requestType = 'WORKTIME' AND wtrProject.id = :projectId)) " +
           "AND (" +
           "     af.requestType <> 'REIMBURSEMENT' OR " +
           "     af.reimbursementRequest IS NULL OR " +
           "     NOT EXISTS (" +
           "         SELECT 1 FROM ApprovalFlow newer " +
           "         WHERE newer.approver.id = af.approver.id " +
           "         AND newer.requestType = af.requestType " +
           "         AND newer.reimbursementRequest.id = af.reimbursementRequest.id " +
           "         AND (" +
           "             newer.createTime > af.createTime OR " +
           "             (newer.createTime = af.createTime AND newer.id > af.id)" +
           "         )" +
           "     )" +
           ") " +
           "ORDER BY af.createTime DESC, af.id DESC",
           countQuery = "SELECT COUNT(af) FROM ApprovalFlow af " +
           "LEFT JOIN af.workTimeRecord wtr " +
           "LEFT JOIN wtr.project wtrProject " +
           "WHERE af.approver.id = :approverId " +
           "AND (:startDate IS NULL OR af.createTime >= :startDate) " +
           "AND (:endDate IS NULL OR af.createTime <= :endDate) " +
           "AND (:requestType IS NULL OR af.requestType = :requestType OR (:requestType = 'BUDGET' AND af.requestType IN ('BUDGET_APPROVAL', 'BUDGET_CHANGE'))) " +
           "AND (:status IS NULL OR af.status = :status) " +
           "AND (:projectId IS NULL OR " +
           "     (af.requestType = 'WORKTIME' AND wtrProject.id = :projectId)) " +
           "AND (" +
           "     af.requestType <> 'REIMBURSEMENT' OR " +
           "     af.reimbursementRequest IS NULL OR " +
           "     NOT EXISTS (" +
           "         SELECT 1 FROM ApprovalFlow newer " +
           "         WHERE newer.approver.id = af.approver.id " +
           "         AND newer.requestType = af.requestType " +
           "         AND newer.reimbursementRequest.id = af.reimbursementRequest.id " +
           "         AND (" +
           "             newer.createTime > af.createTime OR " +
           "             (newer.createTime = af.createTime AND newer.id > af.id)" +
           "         )" +
           "     )" +
           ")")
    Page<ApprovalListItemDTO> findApprovalListItemsPaged(
            @Param("approverId") Long approverId,
            @Param("startDate") Date startDate,
            @Param("endDate") Date endDate,
            @Param("requestType") String requestType,
            @Param("status") String status,
            @Param("projectId") Long projectId,
            Pageable pageable);

    // 仪表盘：待审批计数与按类型分布
    long countByApproverIdAndStatus(Long approverId, String status);

    long countByApproverIdAndStatusAndCreateTimeBetween(Long approverId, String status, Date startDate, Date endDate);

    long countByStatus(String status);

    long countByStatusAndCreateTimeBetween(String status, Date startDate, Date endDate);

    @Query("SELECT af.requestType, COUNT(af) FROM ApprovalFlow af " +
           "WHERE af.approver.id = :approverId AND af.status = :status " +
           "GROUP BY af.requestType")
    List<Object[]> countByApproverIdAndStatusGroupByRequestType(@Param("approverId") Long approverId,
                                                                @Param("status") String status);

    @Query("SELECT af.requestType, COUNT(af) FROM ApprovalFlow af " +
           "WHERE af.status = :status " +
           "GROUP BY af.requestType")
    List<Object[]> countByStatusGroupByRequestType(@Param("status") String status);
}

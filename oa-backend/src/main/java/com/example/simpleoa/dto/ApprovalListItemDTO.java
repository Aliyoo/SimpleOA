package com.example.simpleoa.dto;

import com.example.simpleoa.model.BusinessTripStatus;
import com.example.simpleoa.model.LeaveStatus;
import com.example.simpleoa.model.LeaveType;
import com.example.simpleoa.model.ReimbursementStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;

/**
 * 「我的审批」列表行 DTO：只携带列表页展示所需字段。
 * 列表接口必须通过 JPQL 构造器投影生成该 DTO 而不是返回 ApprovalFlow 实体，
 * 否则序列化阶段会触发关联对象（User.roles、Project.members 等）的懒加载 N+1。
 * JSON 结构与前端既有取值路径保持一致。
 */
@Getter
public class ApprovalListItemDTO {

    private final Long id;
    private final String requestType;
    private final String status;
    private final String comment;
    private final Date createTime;
    private final Date updateTime;
    private final Date approvalTime;
    private final WorkTimeRecordItem workTimeRecord;
    private final LeaveRequestItem leaveRequest;
    private final BusinessTripRequestItem businessTripRequest;
    private final ReimbursementRequestItem reimbursementRequest;
    private final BudgetApprovalItem budget;

    /**
     * 按嵌套结构组装的构造函数（保留 11 参兼容）。
     */
    public ApprovalListItemDTO(Long id, String requestType, String status, String comment,
                               Date createTime, Date updateTime, Date approvalTime,
                               WorkTimeRecordItem workTimeRecord, LeaveRequestItem leaveRequest,
                               BusinessTripRequestItem businessTripRequest,
                               ReimbursementRequestItem reimbursementRequest) {
        this(id, requestType, status, comment, createTime, updateTime, approvalTime,
                workTimeRecord, leaveRequest, businessTripRequest, reimbursementRequest, null);
    }

    /**
     * 按嵌套结构组装的构造函数。
     */
    public ApprovalListItemDTO(Long id, String requestType, String status, String comment,
                               Date createTime, Date updateTime, Date approvalTime,
                               WorkTimeRecordItem workTimeRecord, LeaveRequestItem leaveRequest,
                               BusinessTripRequestItem businessTripRequest,
                               ReimbursementRequestItem reimbursementRequest,
                               BudgetApprovalItem budget) {
        this.id = id;
        this.requestType = requestType;
        this.status = status;
        this.comment = comment;
        this.createTime = createTime;
        this.updateTime = updateTime;
        this.approvalTime = approvalTime;
        this.workTimeRecord = workTimeRecord;
        this.leaveRequest = leaveRequest;
        this.businessTripRequest = businessTripRequest;
        this.reimbursementRequest = reimbursementRequest;
        this.budget = budget;
    }

    /**
     * JPQL 构造器投影使用的扁平构造函数，
     * 参数顺序必须与 ApprovalFlowRepository.findApprovalListItemsPaged 的 SELECT 列表一致。
     * 对应业务单不存在时整体为 null（全局 ObjectMapper 已 NON_NULL，不输出该字段）。
     */
    public ApprovalListItemDTO(Long id, String requestType, String status, String comment,
                               Date createTime, Date updateTime, Date approvalTime,
                               Long wtrId, LocalDate wtrDate, Double wtrHours,
                               String wtrWorkType, String wtrDescription,
                               Long wtrUserId, String wtrUserRealName, String wtrUserUsername,
                               Long wtrProjectId, String wtrProjectName,
                               Long lrId, LeaveStatus lrStatus, LeaveType lrLeaveType,
                               LocalDateTime lrStartDate, LocalDateTime lrEndDate,
                               String lrReason, Double lrLeaveDays, String lrComment,
                               Long lrProjectId, String lrProjectName,
                               Long lrApplicantId, String lrApplicantRealName, String lrApplicantUsername,
                               Long btrId, String btrDestination, LocalDate btrStartDate, LocalDate btrEndDate,
                               BusinessTripStatus btrStatus, String btrReason, Integer btrDays,
                               Long btrApplicantId, String btrApplicantRealName, String btrApplicantUsername,
                               Long rrId, String rrTitle, BigDecimal rrTotalAmount, ReimbursementStatus rrStatus,
                               Long rrApplicantId, String rrApplicantRealName, String rrApplicantUsername,
                               Long rrProjectId, String rrProjectName,
                               Long bId, String bName, Double bTotalAmount, String bApprovalStatus, Integer bVersion,
                               Long bCreatorId, String bCreatorRealName, String bCreatorUsername,
                               Long bProjectId, String bProjectName) {
        this(id, requestType, status, comment, createTime, updateTime, approvalTime,
                wtrId == null ? null : new WorkTimeRecordItem(wtrId, wtrDate, wtrHours,
                        wtrWorkType, wtrDescription,
                        userItem(wtrUserId, wtrUserRealName, wtrUserUsername),
                        projectItem(wtrProjectId, wtrProjectName)),
                lrId == null ? null : new LeaveRequestItem(lrId, lrStatus, lrLeaveType,
                        lrStartDate, lrEndDate, lrReason, lrLeaveDays, lrComment,
                        lrProjectId, lrProjectName,
                        userItem(lrApplicantId, lrApplicantRealName, lrApplicantUsername)),
                btrId == null ? null : new BusinessTripRequestItem(btrId, btrDestination,
                        btrStartDate, btrEndDate, btrStatus, btrReason, btrDays,
                        userItem(btrApplicantId, btrApplicantRealName, btrApplicantUsername)),
                rrId == null ? null : new ReimbursementRequestItem(rrId, rrTitle, rrTotalAmount, rrStatus,
                        userItem(rrApplicantId, rrApplicantRealName, rrApplicantUsername),
                        projectItem(rrProjectId, rrProjectName)),
                bId == null ? null : new BudgetApprovalItem(bId, bName, bTotalAmount, bApprovalStatus, bVersion,
                        userItem(bCreatorId, bCreatorRealName, bCreatorUsername),
                        projectItem(bProjectId, bProjectName)));
    }

    private static UserItem userItem(Long id, String realName, String username) {
        return id == null ? null : new UserItem(id, realName, username);
    }

    private static ProjectItem projectItem(Long id, String name) {
        return id == null ? null : new ProjectItem(id, name);
    }

    @Getter
    @AllArgsConstructor
    public static class UserItem {
        private Long id;
        private String realName;
        private String username;
    }

    @Getter
    @AllArgsConstructor
    public static class ProjectItem {
        private Long id;
        private String name;
    }

    @Getter
    @AllArgsConstructor
    public static class WorkTimeRecordItem {
        private Long id;
        private LocalDate date;
        private Double hours;
        private String workType;
        private String description;
        private UserItem user;
        private ProjectItem project;
    }

    @Getter
    @AllArgsConstructor
    public static class LeaveRequestItem {
        private Long id;
        private LeaveStatus status;
        private LeaveType leaveType;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm")
        private LocalDateTime startDate;

        @JsonFormat(pattern = "yyyy-MM-dd HH:mm")
        private LocalDateTime endDate;

        private String reason;
        private Double leaveDays;
        private String comment;
        private Long projectId;
        private String projectName;
        private UserItem applicant;
    }

    @Getter
    @AllArgsConstructor
    public static class BusinessTripRequestItem {
        private Long id;
        private String destination;
        private LocalDate startDate;
        private LocalDate endDate;
        private BusinessTripStatus status;
        private String reason;
        private Integer days;
        private UserItem applicant;
    }

    @Getter
    @AllArgsConstructor
    public static class ReimbursementRequestItem {
        private Long id;
        private String title;
        private BigDecimal totalAmount;
        private ReimbursementStatus status;
        private UserItem applicant;
        private ProjectItem project;
    }

    @Getter
    @AllArgsConstructor
    public static class BudgetApprovalItem {
        private Long id;
        private String name;
        private Double totalAmount;
        private String approvalStatus;
        private Integer version;
        private UserItem createdBy;
        private ProjectItem project;
    }
}

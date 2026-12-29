package com.example.simpleoa.service.impl;

import com.example.simpleoa.dto.ApprovalListItemDTO;
import com.example.simpleoa.model.*;
import com.example.simpleoa.repository.ApprovalFlowRepository;
import com.example.simpleoa.repository.BudgetRepository;
import com.example.simpleoa.repository.LeaveBalanceRepository;
import com.example.simpleoa.repository.LeaveRepository;
import com.example.simpleoa.repository.ReimbursementRequestRepository;
import com.example.simpleoa.repository.UserRepository;
import com.example.simpleoa.service.ApprovalFlowService;
import com.example.simpleoa.service.NotificationService;
import com.example.simpleoa.service.UserRoleUtils;
import com.example.simpleoa.service.WorkTimeService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Objects;

@Service
public class ApprovalFlowServiceImpl implements ApprovalFlowService {
    private static final Logger logger = LoggerFactory.getLogger(ApprovalFlowServiceImpl.class);
    private final ApprovalFlowRepository approvalFlowRepository;
    private final ReimbursementRequestRepository reimbursementRequestRepository;
    private final UserRepository userRepository;

    @Autowired
    private LeaveRepository leaveRepository;

    @Autowired
    private LeaveBalanceRepository leaveBalanceRepository;

    @Autowired
    private NotificationService notificationService;

    @Autowired(required = false)
    private LeaveApproverResolver leaveApproverResolver;

    @Value("${oa.leave.approval.three-stage-enabled:false}")
    private boolean threeStageLeaveEnabled = false;
    
    private ReimbursementServiceImpl reimbursementService;

    public ApprovalFlowServiceImpl(ApprovalFlowRepository approvalFlowRepository, 
                                   ReimbursementRequestRepository reimbursementRequestRepository,
                                   UserRepository userRepository) {
        this.approvalFlowRepository = approvalFlowRepository;
        this.reimbursementRequestRepository = reimbursementRequestRepository;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public ApprovalFlow createApprovalFlow(WorkTimeRecord workTimeRecord, User approver) {
        ApprovalFlow flow = new ApprovalFlow();
        flow.setWorkTimeRecord(workTimeRecord);
        flow.setApprover(approver);
        flow.setStatus("PENDING");
        flow.setCreateTime(new Date());
        flow.setRequestType("WORKTIME");
        return approvalFlowRepository.save(flow);
    }

    @Autowired
    @Lazy
    private WorkTimeService workTimeService;

    @Autowired
    @Lazy
    private BudgetRepository budgetRepository;
    
    @Autowired
    @Lazy
    public void setReimbursementService(ReimbursementServiceImpl reimbursementService) {
        this.reimbursementService = reimbursementService;
    }

    @Override
    @Transactional
    public ApprovalFlow updateApprovalFlowStatus(Long flowId, String status, String comment) {
        ApprovalFlow flow = approvalFlowRepository.findByIdForUpdate(flowId)
                .orElseThrow(() -> new IllegalArgumentException("Approval flow not found"));
        
        // 检查审批流程是否已经处理过
        if (!"PENDING".equals(flow.getStatus())) {
            throw new IllegalStateException("审批流程已经处理过，当前状态: " + flow.getStatus());
        }

        if ("LEAVE".equals(flow.getRequestType())) {
            User currentUser = getCurrentUser();
            if (currentUser == null || flow.getApprover() == null ||
                    !Objects.equals(currentUser.getId(), flow.getApprover().getId())) {
                throw new AccessDeniedException("只有当前审批人可以处理该请假申请");
            }
            if (!"APPROVED".equals(status) && !"REJECTED".equals(status)) {
                throw new IllegalArgumentException("请假审批状态只允许 APPROVED 或 REJECTED");
            }
            if (flow.getLeaveRequest() == null || flow.getLeaveRequest().getId() == null) {
                throw new IllegalStateException("请假审批流程缺少请假单关联");
            }
            List<ApprovalFlow> pendingFlows = approvalFlowRepository
                    .findPendingByLeaveRequestIdForUpdate(flow.getLeaveRequest().getId());
            if (pendingFlows.size() != 1 || !Objects.equals(pendingFlows.get(0).getId(), flow.getId())) {
                throw new IllegalStateException("请假申请必须且只能有一个当前待处理审批节点");
            }
        }

        if ("REIMBURSEMENT".equals(flow.getRequestType())) {
            validateReimbursementApproverAndState(flow, status);
        }

        if (isBudgetApprovalType(flow.getRequestType())) {
            validateBudgetApproverAndState(flow, status);
        }
        
        flow.setStatus(status);
        flow.setComment(comment);
        flow.setUpdateTime(new Date());
        if ("APPROVED".equals(status) || "REJECTED".equals(status)) {
            flow.setApprovalTime(new Date());
        }

        if ("LEAVE".equals(flow.getRequestType())) {
            updateLeaveState(flow, status, comment);
        }

        if (isBudgetApprovalType(flow.getRequestType())) {
            updateBudgetApprovalState(flow, status, comment);
        }

        // 如果是工时审批，同步更新工时记录的状态
        if ("WORKTIME".equals(flow.getRequestType()) && flow.getWorkTimeRecord() != null) {
            WorkTimeRecord workTimeRecord = flow.getWorkTimeRecord();
            if ("APPROVED".equals(status)) {
                // 如果审批通过，将工时记录的approved字段设置为true
                workTimeRecord.setApproved(true);
                System.out.println("工时记录ID " + workTimeRecord.getId() + " 已被批准");
            } else if ("REJECTED".equals(status)) {
                // 如果审批拒绝，可以设置其他状态
                workTimeRecord.setApproved(false);
                System.out.println("工时记录ID " + workTimeRecord.getId() + " 已被拒绝");
            }

            // 保存工时记录
            if (workTimeService != null) {
                try {
                    workTimeService.saveWorkTimeRecord(workTimeRecord);
                } catch (Exception e) {
                    System.err.println("更新工时记录状态失败: " + e.getMessage());
                }
            } else {
                System.err.println("无法更新工时记录状态: workTimeService 为 null");
            }
        }
        
        // 如果是报销审批，处理报销状态和预算扣除
        if ("REIMBURSEMENT".equals(flow.getRequestType()) && flow.getReimbursementRequest() != null) {
            ReimbursementRequest reimbursementRequest = flow.getReimbursementRequest();
            if ("APPROVED".equals(status)) {
                // 判断当前处于哪个审批阶段
                ReimbursementRequest currentRequest = reimbursementRequestRepository.findById(reimbursementRequest.getId()).orElse(null);

                if (currentRequest != null) {
                    if (currentRequest.getStatus() == ReimbursementStatus.PENDING_MANAGER_APPROVAL) {
                        // 第一阶段（项目经理）审批通过，进入第二阶段（领导审批）
                        System.out.println("报销申请ID " + reimbursementRequest.getId() +
                            " 项目经理审批通过，准备创建领导审批流程");

                        // 查找领导审批人
                        User leaderApprover = findLeaderApproverForReimbursement(reimbursementRequest);
                        if (leaderApprover == null) {
                            logger.error("未找到领导审批人，报销申请ID: {}", reimbursementRequest.getId());
                            throw new RuntimeException("未找到领导审批人，无法继续审批流程");
                        }

                        // 更新状态为待领导审批
                        reimbursementRequest.setStatus(ReimbursementStatus.PENDING_LEADER_APPROVAL);
                        reimbursementRequestRepository.save(reimbursementRequest);

                        // 创建领导审批流程（第二阶段）
                        ApprovalFlow leaderFlow = new ApprovalFlow();
                        leaderFlow.setReimbursementRequest(reimbursementRequest);
                        leaderFlow.setApprover(leaderApprover);
                        leaderFlow.setStatus("PENDING");
                        leaderFlow.setCreateTime(new Date());
                        leaderFlow.setRequestType("REIMBURSEMENT");
                        approvalFlowRepository.save(leaderFlow);

                        System.out.println("报销申请ID " + reimbursementRequest.getId() +
                            " 项目经理审批通过，已创建领导审批流程（第二阶段），审批人: " +
                            leaderApprover.getUsername());

                    } else if (currentRequest.getStatus() == ReimbursementStatus.PENDING_LEADER_APPROVAL) {
                        // 第二阶段（领导）审批通过，进入财务审查
                        reimbursementRequest.setStatus(ReimbursementStatus.PENDING_FINANCE_REVIEW);
                        reimbursementRequestRepository.save(reimbursementRequest);
                        System.out.println("报销申请ID " + reimbursementRequest.getId() +
                            " 领导审批通过，进入财务审查阶段");

                    } else if (currentRequest.getStatus() == ReimbursementStatus.PENDING_FINANCE_REVIEW) {
                        // 财务审查通过，处理预算扣除并设置最终状态
                        if (reimbursementService == null) {
                            throw new IllegalStateException("报销财务处理服务未初始化，无法完成审批");
                        }
                        try {
                            reimbursementService.processApprovedReimbursement(reimbursementRequest.getId());
                            System.out.println("报销申请ID " + reimbursementRequest.getId() +
                                " 财务审查通过，预算已扣除");
                        } catch (Exception e) {
                            System.err.println("处理报销预算扣除失败: " + e.getMessage());
                            throw new RuntimeException("预算扣除失败，审批回滚", e);
                        }
                    }
                }
            } else if ("REJECTED".equals(status)) {
                // 审批拒绝，根据驳回类型设置不同状态
                // 如果comment以"RETURN:"开头，表示驳回修改，允许重新提交
                // 否则表示直接拒绝，不允许重新提交
                if (comment != null && comment.startsWith("RETURN:")) {
                    reimbursementRequest.setStatus(ReimbursementStatus.RETURNED);
                    // 移除RETURN:前缀，保留实际的驳回原因
                    String actualComment = comment.substring(7).trim();
                    reimbursementRequest.setComment(actualComment);
                    System.out.println("报销申请ID " + reimbursementRequest.getId() + " 已驳回待修改，原因: " + actualComment);
                } else {
                    reimbursementRequest.setStatus(ReimbursementStatus.REJECTED);
                    reimbursementRequest.setComment(comment);
                    System.out.println("报销申请ID " + reimbursementRequest.getId() + " 已被拒绝");
                }
                reimbursementRequestRepository.save(reimbursementRequest);
            }
        }

        return approvalFlowRepository.save(flow);
    }

    private void validateReimbursementApproverAndState(ApprovalFlow flow, String status) {
        User currentUser = getCurrentUser();
        if (currentUser == null || flow.getApprover() == null ||
                !Objects.equals(currentUser.getId(), flow.getApprover().getId())) {
            throw new AccessDeniedException("只有当前分配的审批人可以处理该报销申请");
        }
        if (!"APPROVED".equals(status) && !"REJECTED".equals(status)) {
            throw new IllegalArgumentException("报销审批状态只允许 APPROVED 或 REJECTED");
        }
        if (flow.getReimbursementRequest() == null || flow.getReimbursementRequest().getId() == null) {
            throw new IllegalStateException("报销审批流程缺少报销单关联");
        }
        ReimbursementRequest request = reimbursementRequestRepository.findById(
                        flow.getReimbursementRequest().getId())
                .orElseThrow(() -> new IllegalStateException("报销申请不存在"));
        ReimbursementStatus requestStatus = request.getStatus();
        if (requestStatus != ReimbursementStatus.PENDING_MANAGER_APPROVAL &&
                requestStatus != ReimbursementStatus.PENDING_LEADER_APPROVAL &&
                requestStatus != ReimbursementStatus.PENDING_FINANCE_REVIEW) {
            throw new IllegalStateException("报销申请当前状态不允许审批: " + requestStatus);
        }
        if ("APPROVED".equals(status) &&
                requestStatus == ReimbursementStatus.PENDING_FINANCE_REVIEW &&
                reimbursementService == null) {
            throw new IllegalStateException("报销财务处理服务未初始化，无法完成审批");
        }
    }

    private boolean isBudgetApprovalType(String requestType) {
        return "BUDGET_APPROVAL".equals(requestType) || "BUDGET_CHANGE".equals(requestType);
    }

    private void validateBudgetApproverAndState(ApprovalFlow flow, String status) {
        User currentUser = getCurrentUser();
        boolean isAssignedApprover = currentUser != null && flow.getApprover() != null
                && Objects.equals(currentUser.getId(), flow.getApprover().getId());
        boolean isAdmin = UserRoleUtils.isAdmin(currentUser);
        if (!isAssignedApprover && !isAdmin) {
            throw new AccessDeniedException("只有当前预算审批人或管理员可以处理该预算申请");
        }
        if (!"APPROVED".equals(status) && !"REJECTED".equals(status)) {
            throw new IllegalArgumentException("预算审批状态只允许 APPROVED 或 REJECTED");
        }
        if (flow.getBudget() == null || flow.getBudget().getId() == null) {
            throw new IllegalStateException("预算审批流程缺少预算关联");
        }
    }

    private void updateBudgetApprovalState(ApprovalFlow flow, String status, String comment) {
        Budget budget = budgetRepository.findByIdForUpdate(flow.getBudget().getId())
                .orElseThrow(() -> new IllegalStateException("关联预算不存在"));

        if ("REJECTED".equals(status)) {
            budget.setApprovalStatus("REJECTED");
            budget.setLastApprovalComment(comment);
            budget.setLastUpdateTime(new Date());
            budgetRepository.save(budget);
            return;
        }

        String currentApprovalStatus = budget.getApprovalStatus();
        if ("PENDING_DIRECTOR_APPROVAL".equalsIgnoreCase(currentApprovalStatus)) {
            budget.setApprovalStatus("PENDING_VP_APPROVAL");
            budget.setLastApprovalComment(comment);
            budget.setLastUpdateTime(new Date());
            budgetRepository.save(budget);

            User vpApprover = findVpApprover(flow.getApprover() != null ? flow.getApprover().getId() : null);
            if (vpApprover == null) {
                throw new IllegalStateException("未找到副总审批人（ROLE_ADMIN）");
            }

            ApprovalFlow vpFlow = new ApprovalFlow();
            vpFlow.setBudget(budget);
            vpFlow.setApprover(vpApprover);
            vpFlow.setRequestType(flow.getRequestType());
            vpFlow.setStatus("PENDING");
            vpFlow.setCreateTime(new Date());
            approvalFlowRepository.save(vpFlow);
        } else if ("PENDING_VP_APPROVAL".equalsIgnoreCase(currentApprovalStatus)) {
            budget.setApprovalStatus("APPROVED");
            budget.setLastApprovalComment(comment);
            if (budget.getStatus() == null || budget.getStatus().isBlank() || "DRAFT".equalsIgnoreCase(budget.getStatus())) {
                budget.setStatus("ACTIVE");
            }
            budget.setLastUpdateTime(new Date());
            budgetRepository.save(budget);
        } else {
            throw new IllegalStateException("当前预算审批状态不允许推进: " + currentApprovalStatus);
        }
    }

    private User findVpApprover(Long excludeUserId) {
        List<User> allUsers = userRepository.findAll();
        if (allUsers == null || allUsers.isEmpty()) {
            return null;
        }
        for (User candidate : allUsers) {
            if (candidate != null && !Integer.valueOf(0).equals(candidate.getEnabled())
                    && !Objects.equals(candidate.getId(), excludeUserId)
                    && UserRoleUtils.hasAnyRole(candidate, "ROLE_ADMIN")) {
                return candidate;
            }
        }
        for (User candidate : allUsers) {
            if (candidate != null && !Integer.valueOf(0).equals(candidate.getEnabled())
                    && UserRoleUtils.hasAnyRole(candidate, "ROLE_ADMIN")) {
                return candidate;
            }
        }
        return null;
    }

    private void updateLeaveState(ApprovalFlow flow, String status, String comment) {
        if (flow.getLeaveRequest() == null || flow.getLeaveRequest().getId() == null) {
            throw new IllegalStateException("请假审批流程缺少请假单关联");
        }
        LeaveRequest leave = leaveRepository.findByIdForUpdate(flow.getLeaveRequest().getId())
                .orElseThrow(() -> new IllegalArgumentException("请假申请不存在"));
        User currentUser = getCurrentUser();

        if ("REJECTED".equals(status)) {
            if (leave.getStatus() != LeaveStatus.PENDING_MANAGER_APPROVAL &&
                    leave.getStatus() != LeaveStatus.PENDING_LEADER_APPROVAL &&
                    leave.getStatus() != LeaveStatus.PENDING_HR_APPROVAL) {
                throw new IllegalStateException("请假申请当前状态不可拒绝: " + leave.getStatus());
            }
            leave.setStatus(LeaveStatus.REJECTED);
            leave.setComment(comment);
            leave.setApprover(currentUser);
            leave.setApproveTime(java.time.LocalDateTime.now());
            leaveRepository.save(leave);
            if (notificationService != null) {
                notificationService.sendLeaveRejectionNotification(leave);
            }
            return;
        }

        if (leave.getStatus() == LeaveStatus.PENDING_MANAGER_APPROVAL) {
            if (threeStageLeaveEnabled) {
                User leaderApprover = getLeaveApproverResolver()
                        .resolveLeaderApprover(leave.getApplicant(), currentUser.getId())
                        .orElse(null);
                if (leaderApprover != null) {
                    advanceLeaveToNextStage(leave, currentUser, comment,
                            LeaveStatus.PENDING_LEADER_APPROVAL, leaderApprover);
                    return;
                }
            }
            User hrApprover = getLeaveApproverResolver()
                    .resolveHrApprover(leave.getApplicant(), currentUser.getId())
                    .orElseThrow(() -> new IllegalStateException("未配置可用的人事审批人，经理审批未能推进"));
            advanceLeaveToNextStage(leave, currentUser, comment,
                    LeaveStatus.PENDING_HR_APPROVAL, hrApprover);
            return;
        }

        if (leave.getStatus() == LeaveStatus.PENDING_LEADER_APPROVAL) {
            User hrApprover = getLeaveApproverResolver()
                    .resolveHrApprover(leave.getApplicant(), currentUser.getId())
                    .orElseThrow(() -> new IllegalStateException("未配置可用的人事审批人，领导审批未能推进"));
            advanceLeaveToNextStage(leave, currentUser, comment,
                    LeaveStatus.PENDING_HR_APPROVAL, hrApprover);
            return;
        }

        if (leave.getStatus() != LeaveStatus.PENDING_HR_APPROVAL) {
            throw new IllegalStateException("请假申请当前状态不可批准: " + leave.getStatus());
        }
        userRepository.findByIdForUpdate(leave.getApplicant().getId())
                .orElseThrow(() -> new IllegalStateException("请假申请人不存在"));
        boolean overlapsApprovedLeave = leaveRepository.findOverlappingLeaves(
                        leave.getStartDate(), leave.getEndDate(), LeaveStatus.APPROVED).stream()
                .anyMatch(existing -> existing.getApplicant() != null &&
                        Objects.equals(existing.getApplicant().getId(), leave.getApplicant().getId()) &&
                        !Objects.equals(existing.getId(), leave.getId()));
        if (overlapsApprovedLeave) {
            throw new IllegalStateException("请假时间与该申请人已批准的请假记录重叠");
        }
        debitLeaveBalance(leave);
        leave.setStatus(LeaveStatus.APPROVED);
        leave.setComment(comment);
        leave.setApprover(currentUser);
        leave.setApproveTime(java.time.LocalDateTime.now());
        leaveRepository.save(leave);
        if (notificationService != null) {
            notificationService.sendLeaveApprovalNotification(leave);
        }
    }

    private void debitLeaveBalance(LeaveRequest leave) {
        if (leave.getApplicant() == null || leave.getApplicant().getId() == null ||
                leave.getLeaveType() == null || leave.getStartDate() == null || leave.getEndDate() == null) {
            throw new IllegalStateException("请假单缺少余额扣减所需信息");
        }
        if (leave.getLeaveType() != LeaveType.ANNUAL_LEAVE &&
                leave.getLeaveType() != LeaveType.SICK_LEAVE &&
                leave.getLeaveType() != LeaveType.PERSONAL_LEAVE) {
            return;
        }
        if (leave.getStartDate().toLocalDate().getYear() != leave.getEndDate().toLocalDate().getYear()) {
            throw new IllegalStateException("跨年请假扣额规则尚未配置，无法完成审批");
        }
        double requestedDays = leave.getLeaveDays() == null ? 0 : leave.getLeaveDays();
        if (requestedDays <= 0 || requestedDays != Math.rint(requestedDays)) {
            throw new IllegalStateException("请假天数必须为正整数；半天/小时扣额规则尚未配置");
        }
        int year = leave.getStartDate().toLocalDate().getYear();
        LeaveBalance balance = leaveBalanceRepository.findByUserIdAndYearAndLeaveTypeForUpdate(
                leave.getApplicant().getId(), year, leave.getLeaveType())
                .orElseThrow(() -> new IllegalStateException("未初始化该年度的对应请假余额"));
        int remaining = balance.getRemainingDays() == null ? 0 : balance.getRemainingDays();
        int requested = (int) requestedDays;
        if (remaining < requested) {
            throw new IllegalStateException("请假余额不足，当前剩余 " + remaining + " 天，申请 " + requested + " 天");
        }
        balance.setUsedDays((balance.getUsedDays() == null ? 0 : balance.getUsedDays()) + requested);
        balance.calculateRemainingDays();
        leaveBalanceRepository.save(balance);
    }

    private void advanceLeaveToNextStage(LeaveRequest leave, User currentApprover, String comment,
                                         LeaveStatus nextStatus, User nextApprover) {
        leave.setStatus(nextStatus);
        leave.setApprover(currentApprover);
        leave.setComment(comment);
        leaveRepository.save(leave);
        if (notificationService != null) {
            notificationService.sendLeaveApprovalNotification(leave);
        }

        ApprovalFlow nextFlow = new ApprovalFlow();
        nextFlow.setLeaveRequest(leave);
        nextFlow.setApprover(nextApprover);
        nextFlow.setRequestType("LEAVE");
        nextFlow.setStatus("PENDING");
        nextFlow.setCreateTime(new Date());
        approvalFlowRepository.save(nextFlow);
    }

    private LeaveApproverResolver getLeaveApproverResolver() {
        return leaveApproverResolver != null
                ? leaveApproverResolver
                : new LeaveApproverResolver(userRepository);
    }

    private User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) return null;
        if (authentication.getPrincipal() instanceof User) return (User) authentication.getPrincipal();
        return userRepository.findByUsername(authentication.getName());
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByWorkTimeRecord(Long workTimeRecordId) {
        return approvalFlowRepository.findByWorkTimeRecordId(workTimeRecordId);
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByApprover(Long approverId) {
        // 使用新的查询方法，带有JOIN FETCH加载关联实体
        return approvalFlowRepository.findByApproverIdWithDetails(approverId);
    }

    @Override
    public ApprovalFlow getApprovalFlowById(Long id) {
        return approvalFlowRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Approval flow not found"));
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByLeaveRequest(Long leaveRequestId) {
        return approvalFlowRepository.findByLeaveRequestId(leaveRequestId);
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByBusinessTripRequest(Long businessTripRequestId) {
        return approvalFlowRepository.findByBusinessTripRequestId(businessTripRequestId);
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByReimbursementRequest(Long reimbursementRequestId) {
        return approvalFlowRepository.findByReimbursementRequestId(reimbursementRequestId);
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByStatus(String status) {
        return approvalFlowRepository.findByStatus(status);
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByType(String requestType) {
        return approvalFlowRepository.findByRequestType(requestType);
    }

    @Override
    public List<ApprovalFlow> getApprovalHistory(Long flowId) {
        return approvalFlowRepository.findHistoryById(flowId);
    }

    @Override
    public void notifyStatusChange(Long flowId, String newStatus) {
        ApprovalFlow flow = getApprovalFlowById(flowId);
        if (flow == null) {
            return;
        }

        // 获取相关用户信息
        User requester = null;
        User approver = flow.getApprover();
        String requestType = flow.getRequestType();
        String requestTitle = "";

        // 根据不同类型的申请获取申请人和申请标题
        if ("WORKTIME".equals(requestType) && flow.getWorkTimeRecord() != null) {
            requester = flow.getWorkTimeRecord().getUser();
            requestTitle = "工时审批 - " + flow.getWorkTimeRecord().getProject().getName();
        } else if ("LEAVE".equals(requestType) && flow.getLeaveRequest() != null) {
            requester = userRepository.findById(flow.getLeaveRequest().getUserId()).orElse(null);
            requestTitle = "请假审批 - " + flow.getLeaveRequest().getLeaveType();
        } else if ("BUSINESS_TRIP".equals(requestType) && flow.getBusinessTripRequest() != null) {
            requester = userRepository.findById(flow.getBusinessTripRequest().getUserId()).orElse(null);
            requestTitle = "出差审批 - " + flow.getBusinessTripRequest().getDestination();
        } else if ("REIMBURSEMENT".equals(requestType) && flow.getReimbursementRequest() != null) {
            requester = userRepository.findById(flow.getReimbursementRequest().getApplicant().getId()).orElse(null);
            requestTitle = "报销审批 - " + flow.getReimbursementRequest().getTitle();
        }

        // 构建通知消息
        String statusText = "";
        switch (newStatus) {
            case "APPROVED":
                statusText = "已批准";
                break;
            case "REJECTED":
                statusText = "已拒绝";
                break;
            case "PENDING":
                statusText = "待审批";
                break;
            default:
                statusText = newStatus;
        }

        // 发送通知给申请人
        if (requester != null) {
            String message = String.format("您的申请 '%s' %s", requestTitle, statusText);
            // TODO: 调用实际的通知服务发送消息，如邮件、短信或系统内消息
            System.out.println("通知申请人: " + requester.getUsername() + ", 消息: " + message);
        }

        // 如果是新建的审批流程，通知审批人
        if ("PENDING".equals(newStatus) && approver != null) {
            String message = String.format("您有一个新的审批请求 '%s'", requestTitle);
            // TODO: 调用实际的通知服务发送消息
            System.out.println("通知审批人: " + approver.getUsername() + ", 消息: " + message);
        }
    }

    @Override
    @Transactional
    public ApprovalFlow createLeaveApproval(LeaveRequest leaveRequest, User approver) {
        ApprovalFlow flow = new ApprovalFlow();
        flow.setLeaveRequest(leaveRequest);
        flow.setApprover(approver);
        flow.setStatus("PENDING");
        flow.setCreateTime(new Date());
        flow.setRequestType("LEAVE");
        return approvalFlowRepository.save(flow);
    }

    @Override
    @Transactional
    public ApprovalFlow createBusinessTripApproval(BusinessTripRequest tripRequest, User approver) {
        ApprovalFlow flow = new ApprovalFlow();
        flow.setBusinessTripRequest(tripRequest);
        flow.setApprover(approver);
        flow.setStatus("PENDING");
        flow.setCreateTime(new Date());
        flow.setRequestType("BUSINESS_TRIP");
        return approvalFlowRepository.save(flow);
    }

    @Override
    @Transactional
    public ApprovalFlow createReimbursementApproval(ReimbursementRequest reimbursementRequest, User approver) {
        ApprovalFlow flow = new ApprovalFlow();
        flow.setReimbursementRequest(reimbursementRequest);
        flow.setApprover(approver);
        flow.setStatus("PENDING");
        flow.setCreateTime(new Date());
        flow.setRequestType("REIMBURSEMENT");
        return approvalFlowRepository.save(flow);
    }

    @Override
    public List<ApprovalFlow> getAllApprovals() {
        return approvalFlowRepository.findAll();
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByDateRange(Date startDate, Date endDate) {
        return approvalFlowRepository.findByCreateTimeBetween(startDate, endDate);
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByApproverAndDateRange(Long approverId, Date startDate, Date endDate) {
        return approvalFlowRepository.findByApproverIdAndCreateTimeBetween(approverId, startDate, endDate);
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByApproverAndTypeAndStatus(Long approverId, String requestType, String status) {
        return approvalFlowRepository.findByApproverIdAndRequestTypeAndStatus(approverId, requestType, status);
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByApproverAndType(Long approverId, String requestType) {
        return approvalFlowRepository.findByApproverIdAndRequestType(approverId, requestType);
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByApproverAndStatus(Long approverId, String status) {
        return approvalFlowRepository.findByApproverIdAndStatus(approverId, status);
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByApproverAndDateRangeAndType(
            Long approverId, Date startDate, Date endDate, String requestType) {
        return approvalFlowRepository.findByApproverIdAndCreateTimeBetweenAndRequestType(
                approverId, startDate, endDate, requestType);
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByApproverAndDateRangeAndStatus(
            Long approverId, Date startDate, Date endDate, String status) {
        return approvalFlowRepository.findByApproverIdAndCreateTimeBetweenAndStatus(
                approverId, startDate, endDate, status);
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByApproverAndDateRangeAndTypeAndStatus(
            Long approverId, Date startDate, Date endDate, String requestType, String status) {
        return approvalFlowRepository.findByApproverIdAndCreateTimeBetweenAndRequestTypeAndStatus(
                approverId, startDate, endDate, requestType, status);
    }

    @Override
    public Page<ApprovalFlow> getMyApprovalsPaged(Long approverId, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createTime"));
        return approvalFlowRepository.findByApproverIdWithDetailsPaged(approverId, pageable);
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByProjectId(Long projectId) {
        return approvalFlowRepository.findByWorkTimeRecordProjectId(projectId);
    }

    @Override
    @Transactional
    public int batchUpdateApprovalStatus(List<Long> flowIds, String status, String comment) {
        if (flowIds == null || flowIds.isEmpty()) {
            return 0;
        }
        if (!"APPROVED".equals(status) && !"REJECTED".equals(status)) {
            throw new IllegalArgumentException("批量审批状态只允许 APPROVED 或 REJECTED");
        }

        // 复用单条审批的加锁、审批人校验和业务单状态联动；事务保证批量操作整体回滚。
        int updatedCount = 0;
        for (Long flowId : flowIds) {
            if (flowId == null) {
                throw new IllegalArgumentException("审批流程 ID 不能为空");
            }
            ApprovalFlow updatedFlow = updateApprovalFlowStatus(flowId, status, comment);
            if ("WORKTIME".equals(updatedFlow.getRequestType()) && updatedFlow.getWorkTimeRecord() != null &&
                    workTimeService != null && updatedFlow.getWorkTimeRecord().getId() != null) {
                Long recordId = updatedFlow.getWorkTimeRecord().getId();
                if ("APPROVED".equals(status)) {
                    workTimeService.approveWorkTime(recordId);
                } else {
                    workTimeService.rejectWorkTime(recordId, comment != null ? comment : "批量拒绝");
                }
            }
            updatedCount++;
        }
        return updatedCount;
    }
    
    private boolean isFinanceApproval(ApprovalFlow flow) {
        if (flow.getApprover() == null) return false;
        return flow.getApprover().getRoles().stream()
                .anyMatch(role -> "ROLE_FINANCE".equals(role.getName()));
    }

    /**
     * 根据报销申请人的角色查找对应的领导审批人
     * 用于第二阶段（领导审批）自动分配
     */
    private User findLeaderApproverForReimbursement(ReimbursementRequest request) {
        // 重新查询申请人以确保加载 roles 关联
        User applicant = userRepository.findById(request.getApplicant().getId()).orElse(null);
        if (applicant == null) {
            logger.error("申请人不存在，ID: {}", request.getApplicant().getId());
            return null;
        }

        // 获取申请人的所有角色
        List<Role> roles = applicant.getRoles();
        if (roles == null || roles.isEmpty()) {
            logger.warn("申请人 {} 没有分配任何角色", applicant.getUsername());
            return null;
        }

        // 根据角色找对应领导
        for (Role role : roles) {
            String roleName = role.getName();

            if ("ROLE_SOFTWARE_STAFF".equals(roleName)) {
                User leader = userRepository.findFirstByRoles_Name("ROLE_SOFTWARE_LEADER");
                if (leader != null) {
                    logger.info("为软件员工 {} 找到软件领导: {}", applicant.getUsername(), leader.getUsername());
                    return leader;
                } else {
                    logger.warn("未找到软件领导（ROLE_SOFTWARE_LEADER）");
                }
            }

            if ("ROLE_HARDWARE_STAFF".equals(roleName)) {
                User leader = userRepository.findFirstByRoles_Name("ROLE_HARDWARE_LEADER");
                if (leader != null) {
                    logger.info("为硬件员工 {} 找到硬件领导: {}", applicant.getUsername(), leader.getUsername());
                    return leader;
                } else {
                    logger.warn("未找到硬件领导（ROLE_HARDWARE_LEADER）");
                }
            }
        }

        // 如果没找到对应侧领导，使用项目经理作为备选
        logger.warn("为申请人 {} 未找到对应的侧领导，尝试使用项目经理作为备选", applicant.getUsername());
        User projectManager = userRepository.findFirstByRoles_Name("ROLE_PROJECT_MANAGER");
        if (projectManager != null) {
            logger.info("使用项目经理 {} 作为领导审批人", projectManager.getUsername());
            return projectManager;
        }

        // 最后备选: ROLE_MANAGER
        User manager = userRepository.findFirstByRoles_Name("ROLE_MANAGER");
        if (manager != null) {
            logger.info("使用 ROLE_MANAGER {} 作为领导审批人", manager.getUsername());
            return manager;
        }

        logger.error("无法为申请人 {} 找到任何领导审批人", applicant.getUsername());
        return null;
    }
    
    private User findFinanceApprover() {
        List<User> financeUsers = userRepository.findUsersByRole("ROLE_FINANCE");
        if (!financeUsers.isEmpty()) {
            return financeUsers.get(0);
        }
        
        List<User> admins = userRepository.findUsersByRole("ROLE_ADMIN");
        if (!admins.isEmpty()) {
            return admins.get(0);
        }
        
        System.err.println("No finance user or admin found for reimbursement approval");
        return null;
    }

    @Override
    public List<ApprovalFlow> getApprovalFlowsByApproverWithFilters(
            Long approverId, Date startDate, Date endDate,
            String requestType, String status, Long projectId) {
        return approvalFlowRepository.findByApproverIdWithFilters(
                approverId, startDate, endDate, requestType, status, projectId);
    }

    @Override
    public Page<ApprovalFlow> getApprovalFlowsByApproverWithFiltersPaged(
            Long approverId, Date startDate, Date endDate,
            String requestType, String status, Long projectId,
            int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createTime"));
        return approvalFlowRepository.findByApproverIdWithFiltersPaged(
                approverId, startDate, endDate, requestType, status, projectId, pageable);
    }

    @Override
    public Page<ApprovalListItemDTO> getApprovalListItemsPaged(
            Long approverId, Date startDate, Date endDate,
            String requestType, String status, Long projectId,
            int page, int size) {
        // 排序已在 JPQL 中声明（createTime DESC, id DESC），Pageable 仅承担分页
        Pageable pageable = PageRequest.of(page, size);
        return approvalFlowRepository.findApprovalListItemsPaged(
                approverId, startDate, endDate, requestType, status, projectId, pageable);
    }
}

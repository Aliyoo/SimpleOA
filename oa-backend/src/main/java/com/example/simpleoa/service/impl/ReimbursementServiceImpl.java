package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.*;
import com.example.simpleoa.constants.ExpenseCategory;
import com.example.simpleoa.dto.ReimbursementItemDTO;
import com.example.simpleoa.dto.ReimbursementSummaryDTO;
import com.example.simpleoa.repository.*;
import com.example.simpleoa.service.ReimbursementService;
import com.example.simpleoa.service.BudgetService;
import com.example.simpleoa.service.ApprovalFlowService;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ReimbursementServiceImpl implements ReimbursementService {

    private static final Logger logger = LoggerFactory.getLogger(ReimbursementServiceImpl.class);
    private static final String TEMPLATE_RESOURCE = "templates/reimbursement-template.xlsx";
    private static final String GENERATED_ATTACHMENT_PREFIX = "费用明细（自动生成）-";
    private static final String GENERATED_SUBDIR = "generated/reimbursement";
    private static final Map<String, Integer> CATEGORY_ROW_MAP = buildCategoryRowMap();

    @Value("${file.upload.path:uploads}")
    private String uploadPath;
    
    private final ReimbursementRequestRepository reimbursementRequestRepository;
    private final ReimbursementItemRepository reimbursementItemRepository;
    private final UserRepository userRepository;
    private final ProjectRepository projectRepository;
    private final BudgetRepository budgetRepository;
    private final BudgetItemRepository budgetItemRepository;
    private final BudgetService budgetService;
    private final ApprovalFlowService approvalFlowService;

    public ReimbursementServiceImpl(ReimbursementRequestRepository reimbursementRequestRepository,
                                    ReimbursementItemRepository reimbursementItemRepository,
                                    UserRepository userRepository,
                                    ProjectRepository projectRepository,
                                    BudgetRepository budgetRepository,
                                    BudgetItemRepository budgetItemRepository,
                                    BudgetService budgetService,
                                    ApprovalFlowService approvalFlowService) {
        this.reimbursementRequestRepository = reimbursementRequestRepository;
        this.reimbursementItemRepository = reimbursementItemRepository;
        this.userRepository = userRepository;
        this.projectRepository = projectRepository;
        this.budgetRepository = budgetRepository;
        this.budgetItemRepository = budgetItemRepository;
        this.budgetService = budgetService;
        this.approvalFlowService = approvalFlowService;
    }

    @Override
    @Transactional
    public ReimbursementRequest createReimbursement(ReimbursementRequestDTO dto, Long applicantId) {
        User applicant = userRepository.findById(applicantId).orElseThrow(() -> new RuntimeException("User not found for ID: " + applicantId));
        boolean historicalCorrection = validateHistoricalCorrection(dto, applicant);

        ReimbursementRequest request = new ReimbursementRequest();
        request.setApplicant(applicant);
        request.setTitle(dto.getTitle());
        request.setAttachments(dto.getAttachments());
        request.setStatus(ReimbursementStatus.DRAFT);
        applyTripInfo(request, dto);

        // Handle Project association
        Project project = null;
        if (dto.getProjectId() != null) {
            project = projectRepository.findById(dto.getProjectId())
                    .orElseThrow(() -> new RuntimeException("Project not found for ID: " + dto.getProjectId()));
            request.setProject(project);
        }
        validateProjectAllowsReimbursement(isTerminalProject(project), historicalCorrection);
        applyHistoricalCorrection(request, dto, historicalCorrection);

        if (dto.getItems() != null) {
            List<ReimbursementItem> items = convertDtoItemsToEntities(dto.getItems(), request);
            request.setItems(items);
            request.calculateTotalAmount();
        }

        ReimbursementRequest saved = reimbursementRequestRepository.save(request);
        refreshGeneratedAttachment(saved);
        return reimbursementRequestRepository.save(saved);
    }

    @Override
    @Transactional
    public ReimbursementRequest updateReimbursement(Long id, ReimbursementRequestDTO dto, Long currentUserId) {
        ReimbursementRequest request = getReimbursementById(id);
        User currentUser = userRepository.findById(currentUserId)
                .orElseThrow(() -> new RuntimeException("User not found for ID: " + currentUserId));
        boolean historicalCorrection = validateHistoricalCorrection(dto, currentUser);

        // 状态检查: 只允许编辑草稿或被驳回待修改的报销单
        if (request.getStatus() != ReimbursementStatus.DRAFT && 
            request.getStatus() != ReimbursementStatus.RETURNED) {
            throw new IllegalStateException("只能编辑草稿或被驳回待修改的报销申请,当前状态: " + request.getStatus());
        }


        request.setTitle(dto.getTitle());
        request.setAttachments(dto.getAttachments());
        applyTripInfo(request, dto);

        // Handle Project association update. 已关联终态项目的报销单本身也属于受控对象。
        Project newProject = null;
        if (dto.getProjectId() != null) {
            newProject = projectRepository.findById(dto.getProjectId())
                    .orElseThrow(() -> new RuntimeException("Project not found for ID: " + dto.getProjectId()));
        }
        boolean involvesTerminalProject = isTerminalProject(request.getProject()) || isTerminalProject(newProject);
        validateProjectAllowsReimbursement(involvesTerminalProject, historicalCorrection);

        if (newProject != null) {
            request.setProject(newProject);
        } else {
            request.setProject(null); // Allow unsetting the project
        }
        applyHistoricalCorrection(request, dto, historicalCorrection);

        if (dto.getItems() != null) {
            // Manage items carefully to avoid issues with detached entities if items are complex
            request.getItems().clear(); // Simple approach: clear and add all. Consider more sophisticated merging if needed.
            List<ReimbursementItem> items = convertDtoItemsToEntities(dto.getItems(), request);
            request.getItems().addAll(items);
            request.calculateTotalAmount();
        } else {
            request.getItems().clear();
            request.calculateTotalAmount();
        }

        ReimbursementRequest saved = reimbursementRequestRepository.save(request);
        refreshGeneratedAttachment(saved);
        return reimbursementRequestRepository.save(saved);
    }

    @Override
    public void deleteReimbursement(Long id) {
        reimbursementRequestRepository.deleteById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public ReimbursementRequest getReimbursementById(Long id) {
        ReimbursementRequest request = reimbursementRequestRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Reimbursement request not found"));
        if (request.getStatus() == null || request.getStatus() == ReimbursementStatus.DRAFT) {
            request.setAttachments(stripSystemGeneratedAttachments(request.getAttachments()));
        }
        return request;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReimbursementSummaryDTO> getReimbursements(Long userId, int page, int size, ReimbursementStatus status, String startDate, String endDate, String keyword) {
        logger.debug("Getting reimbursements for user: {}, page: {}, size: {}, status: {}, startDate: {}, endDate: {}, keyword: {}", userId, page, size, status, startDate, endDate, keyword);

        LocalDateTime start = (startDate != null) ? LocalDateTime.parse(startDate + "T00:00:00") : null;
        LocalDateTime end = (endDate != null) ? LocalDateTime.parse(endDate + "T23:59:59") : null;

        Page<ReimbursementSummaryDTO> result = reimbursementRequestRepository.findSummariesByApplicantId(userId, status, start, end, keyword, PageRequest.of(page, size));
        logger.debug("Found {} reimbursement requests for user {} with filters", result.getTotalElements(), userId);
        return result;
    }

    @Override
    @Transactional
    public ReimbursementRequest submitForApproval(Long id, Long submitterId) {
        ReimbursementRequest request = getReimbursementById(id);
        User submitter = userRepository.findById(submitterId).orElseThrow(() -> new RuntimeException("User not found"));
        
        // 验证只有申请人可以提交
        if (!request.getApplicant().getId().equals(submitterId)) {
            throw new SecurityException("只有申请人可以提交报销申请");
        }
        
        // 验证状态必须是草稿或被驳回待修改
        if (request.getStatus() != ReimbursementStatus.DRAFT && 
            request.getStatus() != ReimbursementStatus.RETURNED) {
            throw new IllegalStateException("只有草稿或被驳回待修改的报销申请可以提交审批,当前状态: " + request.getStatus());
        }

        if (isTerminalProject(request.getProject()) && !Boolean.TRUE.equals(request.getHistoricalCorrection())) {
            throw new RuntimeException("项目已关闭或结项，未登记历史补录的报销不能提交审批");
        }
        
        // 验证预算可用性
        if (!checkBudgetAvailability(id)) {
            throw new RuntimeException("预算不足，无法提交审批");
        }
        
        // 如果是RETURNED状态重新提交,清空之前的驳回意见
        if (request.getStatus() == ReimbursementStatus.RETURNED) {
            request.setComment(null);
            logger.info("清空报销申请 {} 的驳回意见,准备重新提交", id);
        }

        // 更改为待项目经理审批状态（第一阶段）
        request.setStatus(ReimbursementStatus.PENDING_MANAGER_APPROVAL);
        refreshGeneratedAttachment(request);
        reimbursementRequestRepository.save(request);

        // 创建项目经理审批流程（第一阶段）
        User managerApprover = findManagerApprover(request);
        if (managerApprover != null) {
            approvalFlowService.createReimbursementApproval(request, managerApprover);
            logger.info("Created manager approval flow (stage 1) for reimbursement request {}", id);
        } else {
            logger.error("No manager approver found for reimbursement request {}", id);
            throw new RuntimeException("未找到项目经理审批人");
        }

        logger.info("Reimbursement request {} submitted for approval (stage 1: manager) by user {}", id, submitterId);
        return request;
    }

    @Override
    @Transactional
    @Deprecated
    public ReimbursementRequest approveOrReject(Long id, String decision, String comment, Long approverId) {
        throw new UnsupportedOperationException("报销审批已迁移到统一审批管理系统，请使用 ApprovalFlowService");
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getReimbursementStatistics(String startDate, String endDate, Long userId) {
        logger.debug("Getting reimbursement statistics for user: {}, from: {} to: {}", userId, startDate, endDate);

        // startDate 和 endDate 格式为 "YYYY-MM-DD"
        LocalDateTime start = LocalDateTime.parse(startDate + "T00:00:00");
        LocalDateTime end = LocalDateTime.parse(endDate + "T23:59:59");
        logger.debug("Parsed date range: {} to {}", start, end);

        // 轻量投影：只取 id/status/totalAmount，不加载实体关联
        List<ReimbursementRequestRepository.LightProjection> requests =
                reimbursementRequestRepository.findLightByApplicantIdAndCreateTimeBetween(userId, start, end);
        logger.debug("Found {} requests for statistics", requests.size());

        // 计算统计数据
        Map<String, Object> result = new HashMap<>();
        Map<String, Object> summary = new HashMap<>();
        List<Map<String, Object>> details = new ArrayList<>();

        // 总计数据
        BigDecimal totalAmount = requests.stream()
                .map(r -> r.getTotalAmount() != null ? r.getTotalAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int totalCount = requests.size();

        // 通过率计算
        long approvedCount = requests.stream()
                .filter(r -> ReimbursementStatus.APPROVED.equals(r.getStatus()))
                .count();

        String approvalRate = totalCount > 0 ?
                String.format("%.1f%%", (double) approvedCount / totalCount * 100) : "0%";

        // 平均金额
        BigDecimal avgAmount = totalCount > 0 ?
                totalAmount.divide(new BigDecimal(totalCount), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;

        // 按费用类别分组统计（沿用原语义：取每单首条明细的类别，即 id 最小的明细）
        Map<Long, String> categoryByRequest = new HashMap<>();
        if (!requests.isEmpty()) {
            List<Long> requestIds = requests.stream()
                    .map(ReimbursementRequestRepository.LightProjection::getId)
                    .collect(Collectors.toList());
            Map<Long, ReimbursementItemRepository.ItemCategoryProjection> firstItemByRequest = new HashMap<>();
            for (ReimbursementItemRepository.ItemCategoryProjection projection
                    : reimbursementItemRepository.findCategoryProjectionByRequestIds(requestIds)) {
                firstItemByRequest.merge(projection.getRequestId(), projection,
                        (a, b) -> a.getItemId() <= b.getItemId() ? a : b);
            }
            firstItemByRequest.forEach((requestId, projection) ->
                    categoryByRequest.put(requestId,
                            projection.getItemCategory() != null ? projection.getItemCategory() : "其他"));
        }

        Map<String, List<ReimbursementRequestRepository.LightProjection>> categoryGroups = requests.stream()
                .collect(Collectors.groupingBy(r -> categoryByRequest.getOrDefault(r.getId(), "其他")));

        // 最常用类别
        String mostUsedCategory = categoryGroups.entrySet().stream()
                .max(Map.Entry.comparingByValue((list1, list2) -> Integer.compare(list1.size(), list2.size())))
                .map(Map.Entry::getKey)
                .orElse("-");

        // 构建详细统计
        for (Map.Entry<String, List<ReimbursementRequestRepository.LightProjection>> entry : categoryGroups.entrySet()) {
            String category = entry.getKey();
            List<ReimbursementRequestRepository.LightProjection> categoryRequests = entry.getValue();

            BigDecimal categoryTotal = categoryRequests.stream()
                    .map(r -> r.getTotalAmount() != null ? r.getTotalAmount() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            int categoryCount = categoryRequests.size();
            BigDecimal categoryAvg = categoryCount > 0 ?
                    categoryTotal.divide(new BigDecimal(categoryCount), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO;

            Map<String, Object> categoryDetail = new HashMap<>();
            categoryDetail.put("category", category);
            categoryDetail.put("totalAmount", categoryTotal);
            categoryDetail.put("count", categoryCount);
            categoryDetail.put("avgAmount", categoryAvg);
            details.add(categoryDetail);
        }

        // 构建汇总数据
        summary.put("totalAmount", totalAmount);
        summary.put("totalCount", totalCount);
        summary.put("approvalRate", approvalRate);
        summary.put("avgAmount", avgAmount);
        summary.put("mostUsedCategory", mostUsedCategory);

        result.put("summary", summary);
        result.put("details", details);

        return result;
    }

    @Transactional
    public void processReimbursementBudgetDeduction(ReimbursementRequest request) {
        if (request.getProject() == null || request.getItems() == null || request.getItems().isEmpty()) {
            logger.info("Reimbursement request {} has no project or items, skipping budget deduction", request.getId());
            return;
        }

        for (ReimbursementItem item : request.getItems()) {
            try {
                String referenceNumber = "REIMB-" + request.getId() + "-ITEM-" + item.getId();
                
                // 幂等性检查 - 如果已经处理过该项，跳过
                if (budgetService.isBudgetExpenseExists(referenceNumber)) {
                    logger.info("Budget expense for reimbursement item {} already exists, skipping", item.getId());
                    continue;
                }
                
                if (item.getBudget() != null) {
                    // 创建预算支出记录
                    createBudgetExpenseFromReimbursement(item, request, referenceNumber);
                    // 调用统一更新方法，重新计算预算金额
                    budgetService.updateBudgetAmounts(item.getBudget().getId());
                } else if (item.getBudgetItem() != null) {
                    // 创建预算支出记录
                    createBudgetExpenseFromReimbursementItem(item, request, referenceNumber);
                    // 调用统一更新方法，重新计算预算金额
                    budgetService.updateBudgetAmounts(item.getBudgetItem().getBudget().getId());
                } else {
                    logger.warn("Reimbursement item {} has no budget or budget item association", item.getId());
                }
            } catch (Exception e) {
                logger.error("Failed to process budget deduction for reimbursement item {}: {}", item.getId(), e.getMessage());
                throw new RuntimeException("预算扣减失败: " + e.getMessage(), e);
            }
        }
    }

    private void createBudgetExpenseFromReimbursement(ReimbursementItem item, ReimbursementRequest request, String referenceNumber) {
        try {
            BudgetExpense expense = new BudgetExpense();
            expense.setBudget(item.getBudget());
            expense.setBudgetItem(item.getBudgetItem());
            expense.setAmount(item.getAmount().doubleValue());
            expense.setExpenseDate(new Date());
            expense.setExpenseType("REIMBURSEMENT");
            expense.setReferenceNumber(referenceNumber);
            expense.setReimbursementRequest(request);
            expense.setReimbursementItem(item);
            expense.setStatus("APPROVED");
            expense.setDescription("报销扣除: " + item.getDescription());
            expense.setRecordedBy(request.getApplicant());
            expense.setRecordTime(new Date());
            expense.setCreateTime(new Date());
            expense.setLastUpdateTime(new Date());

            budgetService.createBudgetExpense(expense);
            logger.info("Created budget expense for reimbursement item {}, amount: {}", item.getId(), item.getAmount());
        } catch (Exception e) {
            logger.error("Failed to create budget expense for reimbursement item {}: {}", item.getId(), e.getMessage());
            throw new RuntimeException("预算扣除失败: " + e.getMessage());
        }
    }

    private void createBudgetExpenseFromReimbursementItem(ReimbursementItem item, ReimbursementRequest request, String referenceNumber) {
        try {
            BudgetExpense expense = new BudgetExpense();
            expense.setBudget(item.getBudgetItem().getBudget());
            expense.setBudgetItem(item.getBudgetItem());
            expense.setAmount(item.getAmount().doubleValue());
            expense.setExpenseDate(new Date());
            expense.setExpenseType("REIMBURSEMENT");
            expense.setReferenceNumber(referenceNumber);
            expense.setReimbursementRequest(request);
            expense.setReimbursementItem(item);
            expense.setStatus("APPROVED");
            expense.setDescription("报销扣除: " + item.getDescription());
            expense.setRecordedBy(request.getApplicant());
            expense.setRecordTime(new Date());
            expense.setCreateTime(new Date());
            expense.setLastUpdateTime(new Date());

            budgetService.createBudgetExpense(expense);
            logger.info("Created budget expense for reimbursement item {}, amount: {}", item.getId(), item.getAmount());
        } catch (Exception e) {
            logger.error("Failed to create budget expense for reimbursement item {}: {}", item.getId(), e.getMessage());
            throw new RuntimeException("预算扣除失败: " + e.getMessage());
        }
    }

    /**
     * 查找项目经理（第一阶段审批人）
     */
    private User findManagerApprover(ReimbursementRequest request) {
        if (request.getProject() != null && request.getProject().getManager() != null) {
            User projectManager = request.getProject().getManager();
            logger.info("Using project manager from project {}: {}", request.getProject().getId(), projectManager.getUsername());
            return projectManager;
        }

        // 优先查找 ROLE_PROJECT_MANAGER
        User projectManager = userRepository.findFirstByRoles_Name("ROLE_PROJECT_MANAGER");
        if (projectManager != null) {
            logger.info("Found project manager: {}", projectManager.getUsername());
            return projectManager;
        }

        // 备选: ROLE_MANAGER
        User manager = userRepository.findFirstByRoles_Name("ROLE_MANAGER");
        if (manager != null) {
            logger.info("Using manager as project manager");
            return manager;
        }

        // 最后备选: 管理员
        User admin = userRepository.findFirstByRoles_Name("ROLE_ADMIN");
        if (admin != null) {
            logger.warn("Using admin as project manager (fallback)");
            return admin;
        }

        logger.error("No project manager found for reimbursement request {}", request.getId());
        return null;
    }

    /**
     * 创建领导审批流程（第二阶段）
     * 当项目经理审批通过后自动调用此方法
     */
    private void createLeaderApprovalFlow(ReimbursementRequest request) {
        User leaderApprover = findLeaderApprover(request);
        if (leaderApprover != null) {
            approvalFlowService.createReimbursementApproval(request, leaderApprover);
            logger.info("Created leader approval flow (stage 2) for reimbursement request {}", request.getId());
        } else {
            logger.error("No leader approver found for reimbursement request {}", request.getId());
            throw new RuntimeException("未找到领导审批人");
        }
    }

    /**
     * 根据申请人角色查找对应的领导审批人（第二阶段审批人）
     */
    private User findLeaderApprover(ReimbursementRequest request) {
        User applicant = request.getApplicant();

        // 获取申请人的所有角色
        List<Role> roles = applicant.getRoles();
        if (roles == null || roles.isEmpty()) {
            logger.warn("Applicant {} has no roles", applicant.getId());
            return null;
        }

        // 根据角色找对应领导
        for (Role role : roles) {
            String roleName = role.getName();

            if ("ROLE_SOFTWARE_STAFF".equals(roleName)) {
                User leader = userRepository.findFirstByRoles_Name("ROLE_SOFTWARE_LEADER");
                if (leader != null) {
                    logger.info("Found software leader for software staff: {}", leader.getUsername());
                    return leader;
                }
            }

            if ("ROLE_HARDWARE_STAFF".equals(roleName)) {
                User leader = userRepository.findFirstByRoles_Name("ROLE_HARDWARE_LEADER");
                if (leader != null) {
                    logger.info("Found hardware leader for hardware staff: {}", leader.getUsername());
                    return leader;
                }
            }
        }

        // 如果没找到对应领导，使用项目经理作为备选
        logger.warn("No specific leader found, using project manager as fallback");
        return findManagerApprover(request);
    }

    @Transactional
    public void processApprovedReimbursement(Long reimbursementId) {
        ReimbursementRequest request = getReimbursementById(reimbursementId);
        try {
            // 先检查状态，确保是待财务审查
            if (request.getStatus() != ReimbursementStatus.PENDING_FINANCE_REVIEW) {
                logger.warn("报销申请 {} 状态不正确，当前状态: {}", reimbursementId, request.getStatus());
            }
            
            // 处理预算扣减
            processReimbursementBudgetDeduction(request);
            
            // 更新报销状态为已审批
            request.setStatus(ReimbursementStatus.APPROVED);
            reimbursementRequestRepository.save(request);
            
            logger.info("Processed approved reimbursement {} with budget deduction", reimbursementId);
        } catch (Exception e) {
            logger.error("Failed to process approved reimbursement {}: {}", reimbursementId, e.getMessage());
            throw new RuntimeException("处理报销审批通过失败: " + e.getMessage(), e);
        }
    }

    @Override
    public boolean checkBudgetAvailability(Long reimbursementId) {
        ReimbursementRequest request = getReimbursementById(reimbursementId);
        if (request.getProject() == null || request.getItems() == null || request.getItems().isEmpty()) {
            return true;
        }

        for (ReimbursementItem item : request.getItems()) {
            if (item.getBudget() != null) {
                if (!budgetService.checkBudgetAvailability(request.getProject().getId(), item.getAmount().doubleValue())) {
                    return false;
                }
            } else if (item.getBudgetItem() != null) {
                if (!budgetService.checkBudgetItemAvailability(item.getBudgetItem().getId(), item.getAmount().doubleValue())) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public boolean validateReimbursementBudget(ReimbursementRequestDTO dto) {
        if (dto.getProjectId() == null || dto.getItems() == null || dto.getItems().isEmpty()) {
            return true;
        }

        for (ReimbursementItemDTO item : dto.getItems()) {
            if (item.getBudgetId() != null) {
                Budget budget = budgetRepository.findById(item.getBudgetId()).orElse(null);
                if (budget == null) {
                    return false;
                }

                // 校验预算归属项目一致
                if (budget.getProject() == null || !budget.getProject().getId().equals(dto.getProjectId())) {
                    return false;
                }

                // 校验费用类别与预算类型一致（如果前端传了类别）
                if (item.getItemCategory() != null && budget.getBudgetType() != null && !budget.getBudgetType().equals(item.getItemCategory())) {
                    return false;
                }

                // 预算余额校验
                if (!budgetService.checkBudgetAvailability(dto.getProjectId(), item.getAmount().doubleValue())) {
                    return false;
                }
            } else if (item.getBudgetItemId() != null) {
                BudgetItem budgetItem = budgetItemRepository.findById(item.getBudgetItemId()).orElse(null);
                if (budgetItem == null) {
                    return false;
                }

                Budget parentBudget = budgetItem.getBudget();
                if (parentBudget == null || parentBudget.getProject() == null || !parentBudget.getProject().getId().equals(dto.getProjectId())) {
                    return false;
                }

                if (item.getItemCategory() != null) {
                    String category = item.getItemCategory();
                    String itemCategory = budgetItem.getCategory();
                    String parentType = parentBudget.getBudgetType();
                    boolean matchItem = itemCategory != null && itemCategory.equals(category);
                    boolean matchParent = parentType != null && parentType.equals(category);
                    if (!matchItem && !matchParent) {
                        return false;
                    }
                }

                if (!budgetService.checkBudgetItemAvailability(item.getBudgetItemId(), item.getAmount().doubleValue())) {
                    return false;
                }
            }
        }
        return true;
    }
    
    /**
     * 应用出差行程信息（地点 + 时间段）。字段均可空，但填了时间段时结束日期不能早于开始日期。
     */
    private void applyTripInfo(ReimbursementRequest request, ReimbursementRequestDTO dto) {
        if (dto.getTripStart() != null && dto.getTripEnd() != null
                && dto.getTripEnd().isBefore(dto.getTripStart())) {
            throw new IllegalArgumentException("出差结束日期不能早于开始日期");
        }
        request.setDestination(dto.getDestination());
        request.setTripStart(dto.getTripStart());
        request.setTripEnd(dto.getTripEnd());
    }

    private List<ReimbursementItem> convertDtoItemsToEntities(List<ReimbursementItemDTO> dtoItems, ReimbursementRequest request) {
        List<ReimbursementItem> items = new ArrayList<>();
        
        for (ReimbursementItemDTO dto : dtoItems) {
            ReimbursementItem item = new ReimbursementItem();
            item.setId(dto.getId());
            item.setExpenseDate(dto.getExpenseDate());
            
            // 验证费用类别
            if (dto.getItemCategory() != null && !ExpenseCategory.isValidCategory(dto.getItemCategory())) {
                throw new IllegalArgumentException("无效的费用类别: " + dto.getItemCategory());
            }
            item.setItemCategory(dto.getItemCategory());
            
            item.setDescription(dto.getDescription());
            item.setAmount(dto.getAmount());
            item.setHasReplacementTicket(Boolean.TRUE.equals(dto.getHasReplacementTicket()));
            item.setRemark(dto.getRemark());
            item.setReimbursementRequest(request);
            
            // 转换预算关联
            if (dto.getBudgetId() != null) {
                Budget budget = budgetRepository.findById(dto.getBudgetId())
                    .orElseThrow(() -> new RuntimeException("预算不存在: " + dto.getBudgetId()));
                item.setBudget(budget);
            }
            
            // 转换预算明细关联
            if (dto.getBudgetItemId() != null) {
                BudgetItem budgetItem = budgetItemRepository.findById(dto.getBudgetItemId())
                    .orElseThrow(() -> new RuntimeException("预算明细不存在: " + dto.getBudgetItemId()));
                item.setBudgetItem(budgetItem);
            }
            
            items.add(item);
        }

        return items;
    }

    private boolean validateHistoricalCorrection(ReimbursementRequestDTO dto, User currentUser) {
        boolean correctionRequested = Boolean.TRUE.equals(dto.getHistoricalCorrection());
        String reason = dto.getCorrectionReason() == null ? "" : dto.getCorrectionReason().trim();
        boolean hasReason = !reason.isEmpty();

        if (!correctionRequested && !hasReason) {
            return false;
        }
        if (!com.example.simpleoa.service.UserRoleUtils.isAdmin(currentUser)) {
            throw new AccessDeniedException("只有管理员可以执行历史补录");
        }
        if (!correctionRequested || !hasReason) {
            throw new IllegalArgumentException("历史补录必须显式确认并填写补录原因");
        }
        if (reason.length() > 500) {
            throw new IllegalArgumentException("历史补录原因不能超过500字");
        }
        dto.setCorrectionReason(reason);
        return true;
    }

    private boolean isTerminalProject(Project project) {
        return project != null && project.getStatus() != null && project.getStatus().isClosedOrCompleted();
    }

    private void validateProjectAllowsReimbursement(boolean involvesTerminalProject, boolean historicalCorrection) {
        if (historicalCorrection && !involvesTerminalProject) {
            throw new IllegalArgumentException("只有已关闭或结项的项目允许历史补录");
        }
        if (involvesTerminalProject && !historicalCorrection) {
            throw new RuntimeException("项目已关闭或结项，不能创建或修改关联报销");
        }
    }

    private void applyHistoricalCorrection(ReimbursementRequest request, ReimbursementRequestDTO dto,
                                           boolean historicalCorrection) {
        if (historicalCorrection) {
            request.setHistoricalCorrection(true);
            request.setCorrectionReason(dto.getCorrectionReason());
        } else if (request.getHistoricalCorrection() == null) {
            request.setHistoricalCorrection(false);
        }
    }

    private void refreshGeneratedAttachment(ReimbursementRequest request) {
        List<Attachment> attachments = stripSystemGeneratedAttachments(request.getAttachments());
        if (request.getStatus() == null || request.getStatus() == ReimbursementStatus.DRAFT) {
            request.setAttachments(attachments);
            return;
        }
        Attachment generatedAttachment = buildGeneratedAttachment(request);
        attachments.add(generatedAttachment);
        request.setAttachments(attachments);
    }

    private Attachment buildGeneratedAttachment(ReimbursementRequest request) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String filename = GENERATED_ATTACHMENT_PREFIX + request.getId() + "-" + timestamp + ".xlsx";
        Path outputDir = Paths.get(uploadPath, GENERATED_SUBDIR);

        try {
            Files.createDirectories(outputDir);
        } catch (IOException e) {
            throw new RuntimeException("创建报销附件目录失败: " + e.getMessage(), e);
        }

        Path filePath = outputDir.resolve(filename);
        try (InputStream templateStream = new ClassPathResource(TEMPLATE_RESOURCE).getInputStream();
             Workbook workbook = new XSSFWorkbook(templateStream);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            Sheet sheet = workbook.getSheetAt(0);
            writeHeaderInfo(sheet, request);
            writeCategoryTotals(sheet, request);
            writeTotalAmount(sheet, request);

            workbook.write(out);
            Files.write(filePath, out.toByteArray());
        } catch (IOException e) {
            throw new RuntimeException("生成报销Excel失败: " + e.getMessage(), e);
        }

        String url = "/uploads/" + GENERATED_SUBDIR + "/" + filename;
        return new Attachment(url, filename);
    }

    private void writeHeaderInfo(Sheet sheet, ReimbursementRequest request) {
        String projectName = request.getProject() != null ? request.getProject().getName() : "";
        String applicantName = request.getApplicant() != null
                ? Optional.ofNullable(request.getApplicant().getRealName()).orElse(request.getApplicant().getUsername())
                : "";

        setCellString(sheet, 1, 2, projectName);
        setCellString(sheet, 2, 2, applicantName);
    }

    private void writeCategoryTotals(Sheet sheet, ReimbursementRequest request) {
        Map<String, BigDecimal> totalsByCategory = new HashMap<>();
        Map<String, Boolean> replacementByCategory = new HashMap<>();
        Map<String, LinkedHashSet<String>> remarkByCategory = new HashMap<>();
        if (request.getItems() != null) {
            for (ReimbursementItem item : request.getItems()) {
                if (item == null || item.getAmount() == null || item.getItemCategory() == null) {
                    continue;
                }
                totalsByCategory.merge(item.getItemCategory(), item.getAmount(), BigDecimal::add);
                if (Boolean.TRUE.equals(item.getHasReplacementTicket())) {
                    replacementByCategory.put(item.getItemCategory(), true);
                    if (item.getRemark() != null && !item.getRemark().isBlank()) {
                        remarkByCategory.computeIfAbsent(item.getItemCategory(), key -> new LinkedHashSet<>())
                                .add(item.getRemark().trim());
                    }
                } else {
                    replacementByCategory.putIfAbsent(item.getItemCategory(), false);
                }
            }
        }

        for (Map.Entry<String, Integer> entry : CATEGORY_ROW_MAP.entrySet()) {
            BigDecimal amount = totalsByCategory.getOrDefault(entry.getKey(), BigDecimal.ZERO);
            setCellNumber(sheet, entry.getValue() - 1, 2, amount);
            boolean hasReplacement = replacementByCategory.getOrDefault(entry.getKey(), false);
            setCellString(sheet, entry.getValue() - 1, 3, hasReplacement ? "含" : "不含");
            if (hasReplacement) {
                LinkedHashSet<String> remarks = remarkByCategory.get(entry.getKey());
                if (remarks != null && !remarks.isEmpty()) {
                    setCellString(sheet, entry.getValue() - 1, 4, String.join("; ", remarks));
                }
            }
        }
    }

    private void writeTotalAmount(Sheet sheet, ReimbursementRequest request) {
        BigDecimal total = request.getTotalAmount() != null ? request.getTotalAmount() : BigDecimal.ZERO;
        setCellNumber(sheet, 17, 2, total);
    }

    private void setCellString(Sheet sheet, int rowIndex, int colIndex, String value) {
        Row row = sheet.getRow(rowIndex);
        if (row == null) {
            row = sheet.createRow(rowIndex);
        }
        Cell cell = row.getCell(colIndex);
        if (cell == null) {
            cell = row.createCell(colIndex);
        }
        cell.setCellValue(value == null ? "" : value);
    }

    private void setCellNumber(Sheet sheet, int rowIndex, int colIndex, BigDecimal value) {
        Row row = sheet.getRow(rowIndex);
        if (row == null) {
            row = sheet.createRow(rowIndex);
        }
        Cell cell = row.getCell(colIndex);
        if (cell == null) {
            cell = row.createCell(colIndex);
        }
        cell.setCellValue(value == null ? 0 : value.doubleValue());
    }

    private boolean isSystemGeneratedAttachment(Attachment attachment) {
        if (attachment == null) {
            return false;
        }
        String url = attachment.getUrl();
        String originalName = attachment.getOriginalName();
        boolean matchesUrl = url != null && url.contains("/uploads/" + GENERATED_SUBDIR + "/");
        boolean matchesName = originalName != null && originalName.startsWith(GENERATED_ATTACHMENT_PREFIX);
        return matchesUrl || matchesName;
    }

    private List<Attachment> stripSystemGeneratedAttachments(List<Attachment> attachments) {
        if (attachments == null || attachments.isEmpty()) {
            return new ArrayList<>();
        }
        return attachments.stream()
                .filter(attachment -> !isSystemGeneratedAttachment(attachment))
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private static Map<String, Integer> buildCategoryRowMap() {
        Map<String, Integer> mapping = new LinkedHashMap<>();
        mapping.put(ExpenseCategory.LABOR_FEE, 4);
        mapping.put(ExpenseCategory.HOUSING_FEE, 5);
        mapping.put(ExpenseCategory.TRAVEL_EXPENSE, 6);
        mapping.put(ExpenseCategory.TRANSPORTATION_FEE, 7);
        mapping.put(ExpenseCategory.OFFICE_EXPENSE, 8);
        mapping.put(ExpenseCategory.COMMUNICATION_FEE, 9);
        mapping.put(ExpenseCategory.VEHICLE_FEE, 10);
        mapping.put(ExpenseCategory.FREIGHT_FEE, 11);
        mapping.put(ExpenseCategory.MATERIAL_CONSUMPTION, 12);
        mapping.put(ExpenseCategory.REVIEW_ACCEPTANCE_FEE, 13);
        mapping.put(ExpenseCategory.OVERTIME_MEAL_FEE, 14);
        mapping.put(ExpenseCategory.WARRANTY_MAINTENANCE_FEE, 15);
        mapping.put(ExpenseCategory.BUSINESS_ENTERTAINMENT, 16);
        mapping.put(ExpenseCategory.AI_CONSUMABLE_FEE, 17);
        return mapping;
    }

    @Override
    @Transactional
    public ReimbursementRequest financeReview(Long id, String decision, String comment, Long financeUserId) {
        ReimbursementRequest request = getReimbursementById(id);
        User financeUser = userRepository.findById(financeUserId)
                .orElseThrow(() -> new RuntimeException("Finance user not found"));

        // 验证用户是否为财务人员
        boolean isFinance = financeUser.getRoles().stream()
                .anyMatch(role -> "ROLE_FINANCE".equals(role.getName()) || "ROLE_ADMIN".equals(role.getName()));

        if (!isFinance) {
            throw new SecurityException("只有财务人员可以进行财务审查");
        }

        // 验证状态必须是待财务审查
        if (request.getStatus() != ReimbursementStatus.PENDING_FINANCE_REVIEW) {
            throw new IllegalStateException("报销申请状态不正确，当前状态: " + request.getStatus());
        }

        // 处理审查决定
        if ("APPROVE".equalsIgnoreCase(decision)) {
            // 财务审查通过，处理预算扣除
            processReimbursementBudgetDeduction(request);
            request.setStatus(ReimbursementStatus.APPROVED);
            logger.info("Reimbursement request {} finance review approved, budget deducted", id);
        } else if ("REJECT".equalsIgnoreCase(decision)) {
            // 财务审查拒绝
            request.setStatus(ReimbursementStatus.REJECTED);
            request.setComment(comment);
            logger.info("Reimbursement request {} finance review rejected: {}", id, comment);
        } else {
            throw new IllegalArgumentException("无效的审查决定: " + decision);
        }

        reimbursementRequestRepository.save(request);
        return request;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReimbursementSummaryDTO> getByStatus(ReimbursementStatus status, int page, int size) {
        // 排序已固定在查询语句中（ORDER BY r.createTime DESC），分页下推到 SQL
        return reimbursementRequestRepository.findSummariesByStatus(status, PageRequest.of(page, size));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReimbursementSummaryDTO> getByStatuses(List<ReimbursementStatus> statuses, int page, int size) {
        return reimbursementRequestRepository.findSummariesByStatuses(statuses, PageRequest.of(page, size));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ReimbursementSummaryDTO> getForFinanceReview(int page, int size) {
        // 查询财务需要关注的所有状态：待项目经理审批 + 待领导审批 + 待财务审查 + 已通过 + 已拒绝
        List<ReimbursementStatus> financeStatuses = Arrays.asList(
                ReimbursementStatus.PENDING_MANAGER_APPROVAL,
                ReimbursementStatus.PENDING_LEADER_APPROVAL,
                ReimbursementStatus.PENDING_FINANCE_REVIEW,
                ReimbursementStatus.APPROVED,
                ReimbursementStatus.REJECTED
        );

        return reimbursementRequestRepository.findSummariesByStatuses(financeStatuses, PageRequest.of(page, size));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> getFinanceStatistics() {
        Map<String, Object> result = new HashMap<>();

        // 单条聚合 SQL：按状态统计数量与金额，替代按状态全量加载实体后在 Java 里求和
        Map<ReimbursementStatus, ReimbursementRequestRepository.StatusAggregateProjection> aggregates = new HashMap<>();
        for (ReimbursementRequestRepository.StatusAggregateProjection projection
                : reimbursementRequestRepository.aggregateByStatus()) {
            aggregates.put(projection.getStatus(), projection);
        }

        Function<ReimbursementStatus, Map<String, Object>> statOf = status -> {
            ReimbursementRequestRepository.StatusAggregateProjection projection = aggregates.get(status);
            if (projection == null) {
                return Map.of("count", 0L, "amount", BigDecimal.ZERO);
            }
            BigDecimal amount = projection.getTotalAmount() != null ? projection.getTotalAmount() : BigDecimal.ZERO;
            return Map.of("count", projection.getCnt(), "amount", amount);
        };

        Map<String, Object> pendingManager = statOf.apply(ReimbursementStatus.PENDING_MANAGER_APPROVAL);
        Map<String, Object> pendingReview = statOf.apply(ReimbursementStatus.PENDING_FINANCE_REVIEW);
        Map<String, Object> pendingLeader = statOf.apply(ReimbursementStatus.PENDING_LEADER_APPROVAL);
        Map<String, Object> approved = statOf.apply(ReimbursementStatus.APPROVED);
        Map<String, Object> rejected = statOf.apply(ReimbursementStatus.REJECTED);

        int totalCount = ((Number) pendingManager.get("count")).intValue()
                + ((Number) pendingReview.get("count")).intValue()
                + ((Number) pendingLeader.get("count")).intValue()
                + ((Number) approved.get("count")).intValue()
                + ((Number) rejected.get("count")).intValue();
        BigDecimal totalAmount = ((BigDecimal) pendingManager.get("amount"))
                .add((BigDecimal) pendingReview.get("amount"))
                .add((BigDecimal) pendingLeader.get("amount"))
                .add((BigDecimal) approved.get("amount"))
                .add((BigDecimal) rejected.get("amount"));

        // 计算平均金额
        BigDecimal averageAmount = totalCount > 0
                ? totalAmount.divide(BigDecimal.valueOf(totalCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // 组装结果
        result.put("pendingManagerCount", pendingManager.get("count"));
        result.put("pendingManagerAmount", pendingManager.get("amount"));
        result.put("pendingReviewCount", pendingReview.get("count"));
        result.put("pendingReviewAmount", pendingReview.get("amount"));
        result.put("pendingLeaderCount", pendingLeader.get("count"));
        result.put("pendingLeaderAmount", pendingLeader.get("amount"));
        result.put("approvedCount", approved.get("count"));
        result.put("approvedAmount", approved.get("amount"));
        result.put("rejectedCount", rejected.get("count"));
        result.put("rejectedAmount", rejected.get("amount"));
        result.put("totalCount", totalCount);
        result.put("totalAmount", totalAmount);
        result.put("averageAmount", averageAmount);

        return result;
    }
}

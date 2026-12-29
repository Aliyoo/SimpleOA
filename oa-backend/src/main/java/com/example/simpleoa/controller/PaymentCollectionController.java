package com.example.simpleoa.controller;

import com.example.simpleoa.dto.ContractCollectionReportDTO;
import com.example.simpleoa.dto.PaymentCollectionReminderDTO;
import com.example.simpleoa.dto.PaymentCollectionRequestDTO;
import com.example.simpleoa.dto.PaymentCollectionResponseDTO;
import com.example.simpleoa.dto.PaymentCollectionVoidRequestDTO;
import com.example.simpleoa.model.PaymentCollection;
import com.example.simpleoa.model.PaymentCollectionPlan;
import com.example.simpleoa.model.PaymentCollectionPlanItem;
import com.example.simpleoa.model.User;
import com.example.simpleoa.service.PaymentCollectionService;
import com.example.simpleoa.service.ProjectPermissionEvaluator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Date;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/collections")
public class PaymentCollectionController {
    private final PaymentCollectionService collectionService;
    private final ProjectPermissionEvaluator permissionEvaluator;

    @Autowired
    public PaymentCollectionController(PaymentCollectionService collectionService,
                                       ProjectPermissionEvaluator permissionEvaluator) {
        this.collectionService = collectionService;
        this.permissionEvaluator = permissionEvaluator;
    }

    // ==================== 合同关联回款管理（P2-C/P2-D） ====================

    @PostMapping
    public PaymentCollectionResponseDTO createCollection(@RequestBody PaymentCollectionRequestDTO request) {
        User currentUser = getCurrentUser();
        requireFinancialWrite(currentUser);
        return collectionService.createContractCollection(request, currentUser);
    }

    @PutMapping("/{id}")
    public PaymentCollectionResponseDTO updateCollection(@PathVariable Long id,
                                                         @RequestBody PaymentCollectionRequestDTO request) {
        User currentUser = getCurrentUser();
        requireFinancialWrite(currentUser);
        return collectionService.updateContractCollection(id, request, currentUser);
    }

    @PostMapping("/{id}/void")
    public PaymentCollectionResponseDTO voidCollection(@PathVariable Long id,
                                                       @RequestBody PaymentCollectionVoidRequestDTO request) {
        User currentUser = getCurrentUser();
        requireFinancialWrite(currentUser);
        return collectionService.voidCollection(id, request, currentUser);
    }

    @DeleteMapping("/{id}")
    public void deleteCollection(@PathVariable Long id) {
        collectionService.deleteCollection(id);
    }

    @GetMapping("/{id}")
    public PaymentCollectionResponseDTO getCollectionById(@PathVariable Long id) {
        return collectionService.getCollectionDetail(id, getCurrentUser());
    }

    @GetMapping
    public List<PaymentCollectionResponseDTO> getCollections(
            @RequestParam(required = false) Long projectId,
            @RequestParam(required = false) Long contractId,
            @RequestParam(required = false, defaultValue = "ALL") String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return collectionService.queryCollections(projectId, contractId, status, startDate, endDate, getCurrentUser());
    }

    @GetMapping("/project/{projectId}")
    public List<PaymentCollectionResponseDTO> getCollectionsByProject(@PathVariable Long projectId) {
        return collectionService.queryCollections(projectId, null, "ALL", null, null, getCurrentUser());
    }

    @GetMapping("/contract/{contractId}")
    public List<PaymentCollectionResponseDTO> getCollectionsByContract(@PathVariable Long contractId) {
        return collectionService.queryCollections(null, contractId, "ALL", null, null, getCurrentUser());
    }

    @GetMapping("/stats/monthly")
    public Map<String, Object> getMonthlyDashboard(
            @RequestParam(required = false) String startMonth,
            @RequestParam(required = false) String endMonth) {
        return collectionService.getMonthlyDashboard(startMonth, endMonth, getCurrentUser());
    }

    @GetMapping("/reminders")
    public List<PaymentCollectionReminderDTO> getContractPaymentReminders() {
        return collectionService.getContractPaymentReminders(getCurrentUser());
    }

    @GetMapping("/reports/summary")
    public ContractCollectionReportDTO getContractCollectionReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) List<Long> projectIds) {
        return collectionService.getContractCollectionReport(startDate, endDate, projectIds, getCurrentUser());
    }

    @GetMapping("/reports/export")
    public ResponseEntity<byte[]> exportContractCollectionReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) List<Long> projectIds) {
        byte[] bytes = collectionService.exportContractCollectionReportExcel(startDate, endDate, projectIds, getCurrentUser());
        String encodedFileName = URLEncoder.encode("合同回款统计报表.xlsx", StandardCharsets.UTF_8)
                .replaceAll("\\+", "%20");
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"payment-collection-report.xlsx\"; filename*=utf-8''" + encodedFileName)
                .body(bytes);
    }

    // ==================== 保留旧查询/计划端点兼容 ====================

    @GetMapping("/status/{status}")
    public List<PaymentCollection> getCollectionsByStatus(@PathVariable String status) {
        return collectionService.getCollectionsByStatus(status);
    }

    @GetMapping("/date-range")
    public List<PaymentCollection> getCollectionsByDateRange(
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date startDate,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date endDate) {
        return collectionService.getCollectionsByDateRange(startDate, endDate);
    }

    @GetMapping("/project/{projectId}/total")
    public Double getTotalCollectionAmountByProject(@PathVariable Long projectId) {
        return collectionService.getTotalCollectionAmountByProject(projectId);
    }

    @GetMapping("/project/{projectId}/total/date-range")
    public Double getTotalCollectionAmountByProjectAndDateRange(
            @PathVariable Long projectId,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date startDate,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date endDate) {
        return collectionService.getTotalCollectionAmountByProjectAndDateRange(projectId, startDate, endDate);
    }

    // 回款计划管理
    @PostMapping("/plan")
    public PaymentCollectionPlan createPlan(@RequestBody PaymentCollectionPlan plan) {
        return collectionService.createPlan(plan);
    }

    @PutMapping("/plan/{id}")
    public PaymentCollectionPlan updatePlan(@PathVariable Long id, @RequestBody PaymentCollectionPlan plan) {
        plan.setId(id);
        return collectionService.updatePlan(plan);
    }

    @DeleteMapping("/plan/{id}")
    public void deletePlan(@PathVariable Long id) {
        collectionService.deletePlan(id);
    }

    @GetMapping("/plan/{id}")
    public PaymentCollectionPlan getPlanById(@PathVariable Long id) {
        return collectionService.getPlanById(id);
    }

    @GetMapping("/plan")
    public List<PaymentCollectionPlan> getAllPlans() {
        return collectionService.getAllPlans();
    }

    @GetMapping("/plan/project/{projectId}")
    public List<PaymentCollectionPlan> getPlansByProject(@PathVariable Long projectId) {
        return collectionService.getPlansByProject(projectId);
    }

    @GetMapping("/plan/status/{status}")
    public List<PaymentCollectionPlan> getPlansByStatus(@PathVariable String status) {
        return collectionService.getPlansByStatus(status);
    }

    @GetMapping("/plan/date-range")
    public List<PaymentCollectionPlan> getPlansByDateRange(
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date startDate,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date endDate) {
        return collectionService.getPlansByDateRange(startDate, endDate);
    }

    @GetMapping("/plan/project/{projectId}/total-planned")
    public Double getTotalPlannedAmountByProject(@PathVariable Long projectId) {
        return collectionService.getTotalPlannedAmountByProject(projectId);
    }

    @GetMapping("/plan/project/{projectId}/total-collected")
    public Double getTotalCollectedAmountByProject(@PathVariable Long projectId) {
        return collectionService.getTotalCollectedAmountByProject(projectId);
    }

    // 回款计划明细管理
    @PostMapping("/plan/{planId}/item")
    public PaymentCollectionPlanItem createPlanItem(
            @PathVariable Long planId,
            @RequestBody PaymentCollectionPlanItem item) {
        PaymentCollectionPlan plan = new PaymentCollectionPlan();
        plan.setId(planId);
        item.setPlan(plan);
        return collectionService.createPlanItem(item);
    }

    @PutMapping("/plan/item/{id}")
    public PaymentCollectionPlanItem updatePlanItem(
            @PathVariable Long id,
            @RequestBody PaymentCollectionPlanItem item) {
        item.setId(id);
        return collectionService.updatePlanItem(item);
    }

    @DeleteMapping("/plan/item/{id}")
    public void deletePlanItem(@PathVariable Long id) {
        collectionService.deletePlanItem(id);
    }

    @GetMapping("/plan/item/{id}")
    public PaymentCollectionPlanItem getPlanItemById(@PathVariable Long id) {
        return collectionService.getPlanItemById(id);
    }

    @GetMapping("/plan/{planId}/items")
    public List<PaymentCollectionPlanItem> getPlanItemsByPlan(@PathVariable Long planId) {
        return collectionService.getPlanItemsByPlan(planId);
    }

    @GetMapping("/plan/item/status/{status}")
    public List<PaymentCollectionPlanItem> getPlanItemsByStatus(@PathVariable String status) {
        return collectionService.getPlanItemsByStatus(status);
    }

    @GetMapping("/plan/item/due-date")
    public List<PaymentCollectionPlanItem> getPlanItemsByDueDate(
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date startDate,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date endDate) {
        return collectionService.getPlanItemsByDueDate(startDate, endDate);
    }

    @GetMapping("/collection/{collectionId}/items")
    public List<PaymentCollectionPlanItem> getPlanItemsByCollection(@PathVariable Long collectionId) {
        return collectionService.getPlanItemsByCollection(collectionId);
    }

    @GetMapping("/project/{projectId}/items/status/{status}")
    public List<PaymentCollectionPlanItem> getPlanItemsByProjectAndStatus(
            @PathVariable Long projectId,
            @PathVariable String status) {
        return collectionService.getPlanItemsByProjectAndStatus(projectId, status);
    }

    @GetMapping("/project/{projectId}/items/overdue")
    public List<PaymentCollectionPlanItem> getOverdueItemsByProject(@PathVariable Long projectId) {
        return collectionService.getOverdueItemsByProject(projectId);
    }

    @PostMapping("/plan/item/{planItemId}/link/{collectionId}")
    public PaymentCollectionPlanItem linkCollectionToPlanItem(
            @PathVariable Long planItemId,
            @PathVariable Long collectionId) {
        return collectionService.linkCollectionToPlanItem(planItemId, collectionId);
    }

    // 回款统计分析
    @GetMapping("/stats/project/{projectId}")
    public Map<String, Object> getCollectionStatsByProject(@PathVariable Long projectId) {
        return collectionService.getCollectionStatsByProject(projectId);
    }

    @GetMapping("/stats/date-range")
    public Map<String, Object> getCollectionStatsByDateRange(
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date startDate,
            @RequestParam @DateTimeFormat(pattern = "yyyy-MM-dd") Date endDate) {
        return collectionService.getCollectionStatsByDateRange(startDate, endDate);
    }

    @GetMapping("/stats/performance")
    public Map<String, Object> getCollectionPerformanceStats() {
        return collectionService.getCollectionPerformanceStats();
    }

    @GetMapping("/stats/trend")
    public Map<String, Object> getCollectionTrend(@RequestParam(defaultValue = "12") int months) {
        return collectionService.getCollectionTrend(months);
    }

    private void requireFinancialWrite(User currentUser) {
        if (!permissionEvaluator.canManageProjectFinancials(currentUser)) {
            throw new AccessDeniedException("仅财务或管理员可维护回款记录");
        }
    }

    private User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof User user)) {
            throw new AccessDeniedException("无法识别当前操作者");
        }
        return user;
    }
}

package com.example.simpleoa.controller;

import com.example.simpleoa.model.LeaveBalance;
import com.example.simpleoa.model.LeaveRequest;
import com.example.simpleoa.model.LeaveStatus;
import com.example.simpleoa.model.LeaveType;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.dto.LeaveRequestCreateDTO;
import com.example.simpleoa.service.LeaveService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import java.time.Year;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/leave")
@CrossOrigin(origins = "*")
public class LeaveCompleteController {

    private static final Logger log = LoggerFactory.getLogger(LeaveCompleteController.class);

    @Autowired
    private LeaveService leaveService;

    // 申请请假
    @PostMapping("/apply")
    public ResponseEntity<?> applyLeave(@Valid @RequestBody LeaveRequestCreateDTO request) {
        try {
            LeaveRequest leaveRequest = new LeaveRequest();
            leaveRequest.setLeaveType(request.getLeaveType());
            leaveRequest.setStartDate(request.getStartDate());
            leaveRequest.setEndDate(request.getEndDate());
            leaveRequest.setReason(request.getReason());
            attachProjectReference(leaveRequest, request.getProjectId());
            LeaveRequest created = leaveService.applyLeave(leaveRequest);
            return ResponseEntity.ok(created);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            log.error("Failed to apply leave request", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "请假申请暂时无法处理"));
        }
    }

    @PostMapping("/drafts")
    public ResponseEntity<?> createLeaveDraft(@Valid @RequestBody LeaveRequestCreateDTO request) {
        try {
            LeaveRequest draft = new LeaveRequest();
            draft.setLeaveType(request.getLeaveType());
            draft.setStartDate(request.getStartDate());
            draft.setEndDate(request.getEndDate());
            draft.setReason(request.getReason());
            attachProjectReference(draft, request.getProjectId());
            return ResponseEntity.ok(leaveService.createLeaveDraft(draft));
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            log.error("Failed to save leave draft", e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "请假草稿暂时无法保存"));
        }
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateDraft(@PathVariable Long id, @Valid @RequestBody LeaveRequestCreateDTO request) {
        try {
            LeaveRequest draft = new LeaveRequest();
            draft.setId(id);
            draft.setLeaveType(request.getLeaveType());
            draft.setStartDate(request.getStartDate());
            draft.setEndDate(request.getEndDate());
            draft.setReason(request.getReason());
            attachProjectReference(draft, request.getProjectId());
            return ResponseEntity.ok(leaveService.updateLeave(draft));
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @PostMapping("/drafts/{id}/submit")
    public ResponseEntity<?> submitLeaveDraft(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(leaveService.submitLeaveDraft(id));
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", e.getMessage()));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            log.error("Failed to submit leave draft {}", id, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(Map.of("error", "请假草稿暂时无法提交"));
        }
    }

    // 获取我的请假申请
    @GetMapping("/my-applications")
    public ResponseEntity<List<LeaveRequest>> getMyApplications() {
        List<LeaveRequest> applications = leaveService.getMyApplications();
        return ResponseEntity.ok(applications);
    }

    // 分页获取我的请假申请
    @GetMapping("/my-applications/page")
    public ResponseEntity<Page<LeaveRequest>> getMyApplicationsPage(Pageable pageable) {
        Page<LeaveRequest> applications = leaveService.getMyApplicationsPage(pageable);
        return ResponseEntity.ok(applications);
    }

    // 获取待审批列表
    @GetMapping("/approval-list")
    @PreAuthorize("hasAnyRole('MANAGER', 'PROJECT_MANAGER', 'SOFTWARE_LEADER', 'HARDWARE_LEADER', 'HR_MANAGER', 'HR', 'FINANCE', 'ADMIN')")
    public ResponseEntity<List<LeaveRequest>> getApprovalList() {
        List<LeaveRequest> approvals = leaveService.getApprovalList();
        return ResponseEntity.ok(approvals);
    }

    // 审批通过
    @PostMapping("/approve/{id}")
    @PreAuthorize("hasAnyRole('MANAGER', 'PROJECT_MANAGER', 'SOFTWARE_LEADER', 'HARDWARE_LEADER', 'HR_MANAGER', 'HR', 'FINANCE', 'ADMIN')")
    public ResponseEntity<?> approveLeave(@PathVariable Long id,
                                                    @RequestParam(required = false) String comment) {
        try {
            LeaveRequest approved = leaveService.approveLeave(id, comment);
            return ResponseEntity.ok(approved);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(null);
        }
    }

    // 驳回申请
    @PostMapping("/reject/{id}")
    @PreAuthorize("hasAnyRole('MANAGER', 'PROJECT_MANAGER', 'SOFTWARE_LEADER', 'HARDWARE_LEADER', 'HR_MANAGER', 'HR', 'FINANCE', 'ADMIN')")
    public ResponseEntity<?> rejectLeave(@PathVariable Long id,
                                                   @RequestParam String comment) {
        try {
            LeaveRequest rejected = leaveService.rejectLeave(id, comment);
            return ResponseEntity.ok(rejected);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(null);
        }
    }

    // 撤销申请
    @PostMapping("/cancel/{id}")
    public ResponseEntity<?> cancelLeave(@PathVariable Long id) {
        try {
            LeaveRequest cancelled = leaveService.cancelLeave(id);
            return ResponseEntity.ok(cancelled);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", e.getMessage()));
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(null);
        }
    }

    // 获取请假统计
    @GetMapping("/statistics")
    public ResponseEntity<Map<String, Object>> getLeaveStatistics(
            @RequestParam String startDate,
            @RequestParam String endDate) {
        Map<String, Object> statistics = leaveService.getLeaveStatistics(startDate, endDate);
        return ResponseEntity.ok(statistics);
    }

    // 获取部门统计
    @GetMapping("/statistics/department")
    @PreAuthorize("hasAnyRole('MANAGER', 'PROJECT_MANAGER', 'SOFTWARE_LEADER', 'HARDWARE_LEADER', 'HR_MANAGER', 'HR', 'FINANCE', 'ADMIN')")
    public ResponseEntity<Map<String, Object>> getDepartmentStatistics() {
        Map<String, Object> statistics = leaveService.getDepartmentStatistics();
        return ResponseEntity.ok(statistics);
    }

    // 获取个人统计
    @GetMapping("/statistics/personal")
    public ResponseEntity<Map<String, Object>> getPersonalStatistics(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Integer year) {
        if (year == null) {
            year = Year.now().getValue();
        }
        Map<String, Object> statistics = leaveService.getPersonalStatistics(userId, year);
        return ResponseEntity.ok(statistics);
    }

    // 获取请假余额（简化版本）
    @GetMapping("/balance/simple")
    public ResponseEntity<List<LeaveBalance>> getLeaveBalance(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) Integer year) {
        if (year == null) {
            year = Year.now().getValue();
        }
        // 如果没有指定userId，则获取当前登录用户的余额
        List<LeaveBalance> balances = leaveService.getUserLeaveBalance(userId, year);
        return ResponseEntity.ok(balances);
    }

    // 初始化用户请假余额
    @PostMapping("/balance/init")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> initializeLeaveBalance(
            @RequestParam Long userId,
            @RequestParam(required = false) Integer year) {
        if (year == null) {
            year = Year.now().getValue();
        }
        leaveService.initializeUserLeaveBalance(userId, year);
        Map<String, String> response = new HashMap<>();
        response.put("message", "请假余额初始化成功");
        return ResponseEntity.ok(response);
    }

    // 根据状态查询
    @GetMapping("/by-status")
    public ResponseEntity<List<LeaveRequest>> getLeavesByStatus(@RequestParam LeaveStatus status) {
        List<LeaveRequest> leaves = leaveService.getLeavesByStatus(status);
        return ResponseEntity.ok(leaves);
    }

    // 根据类型查询
    @GetMapping("/by-type")
    public ResponseEntity<List<LeaveRequest>> getLeavesByType(@RequestParam LeaveType type) {
        List<LeaveRequest> leaves = leaveService.getLeavesByType(type);
        return ResponseEntity.ok(leaves);
    }

    // 导出请假记录
    @GetMapping("/export")
    public ResponseEntity<byte[]> exportLeaveRecords(
            @RequestParam(required = false) Long userId,
            @RequestParam String startDate,
            @RequestParam String endDate) {
        try {
            byte[] excelData = leaveService.exportLeaveRecords(userId, startDate, endDate);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            headers.setContentDispositionFormData("attachment", "leave_records.xlsx");

            return new ResponseEntity<>(excelData, headers, HttpStatus.OK);
        } catch (org.springframework.security.access.AccessDeniedException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(null);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(null);
        }
    }

    // 获取请假类型列表
    @GetMapping("/types")
    public ResponseEntity<Map<String, Object>> getLeaveTypes() {
        Map<String, Object> types = new HashMap<>();
        for (LeaveType type : LeaveType.values()) {
            Map<String, Object> typeInfo = new HashMap<>();
            typeInfo.put("name", type.name());
            typeInfo.put("displayName", type.getDisplayName());
            typeInfo.put("defaultDays", type.getDefaultDays());
            types.put(type.name(), typeInfo);
        }
        return ResponseEntity.ok(types);
    }

    // 获取请假状态列表
    @GetMapping("/statuses")
    public ResponseEntity<LeaveStatus[]> getLeaveStatuses() {
        return ResponseEntity.ok(LeaveStatus.values());
    }

    private static void attachProjectReference(LeaveRequest target, Long projectId) {
        if (projectId == null) {
            target.setProject(null);
            return;
        }
        Project project = new Project();
        project.setId(projectId);
        target.setProject(project);
    }
}

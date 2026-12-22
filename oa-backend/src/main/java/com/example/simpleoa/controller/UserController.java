package com.example.simpleoa.controller;

import com.example.simpleoa.dto.PersonnelFilterDTO;
import com.example.simpleoa.dto.PersonnelStatusUpdateDTO;
import com.example.simpleoa.dto.UserDTO;
import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.model.UserStatusAudit;
import com.example.simpleoa.service.PersonnelSelectionService;
import com.example.simpleoa.service.UserService;
import com.example.simpleoa.service.UserStatusAuditService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
@CrossOrigin(origins = "*")
public class UserController {
    private final UserService userService;
    private final PersonnelSelectionService personnelSelectionService;
    private final UserStatusAuditService userStatusAuditService;

    @Autowired
    public UserController(UserService userService, 
                         PersonnelSelectionService personnelSelectionService,
                         UserStatusAuditService userStatusAuditService) {
        this.userService = userService;
        this.personnelSelectionService = personnelSelectionService;
        this.userStatusAuditService = userStatusAuditService;
    }

    @GetMapping
    public List<User> getAllUsers() {
        return userService.getAllUsers();
    }

    /**
     * 根据ID获取单个用户详情
     * 用于项目编辑页面获取项目经理和项目成员信息
     * 使用正则约束只匹配数字ID，避免与 /assignable 等路径冲突
     */
    @GetMapping("/{id:\\d+}")
    public User getUserById(@PathVariable Long id) {
        return userService.getUserById(id);
    }

    @PostMapping
    public User createUser(@RequestBody UserDTO userDTO) {
        // Convert DTO to Entity
        User user = new User();
        user.setUsername(userDTO.getUsername());
        user.setPassword(userDTO.getPassword());
        user.setRealName(userDTO.getRealName());
        user.setEmail(userDTO.getEmail());
        user.setPhoneNumber(userDTO.getPhoneNumber());
        user.setEnabled(userDTO.getEnabled());
        user.setDepartment(userDTO.getDepartment());
        user.setEmployeeNumber(userDTO.getEmployeeNumber());
        user.setHireDate(userDTO.getHireDate());
        
        return userService.registerUser(user);
    }

    @PostMapping("/register")
    public User registerUser(@RequestBody UserDTO userDTO) {
        // Convert DTO to Entity
        User user = new User();
        user.setUsername(userDTO.getUsername());
        user.setPassword(userDTO.getPassword());
        user.setRealName(userDTO.getRealName());
        user.setEmail(userDTO.getEmail());
        user.setPhoneNumber(userDTO.getPhoneNumber());
        user.setEnabled(userDTO.getEnabled());
        user.setDepartment(userDTO.getDepartment());
        user.setEmployeeNumber(userDTO.getEmployeeNumber());
        user.setHireDate(userDTO.getHireDate());
        
        return userService.registerUser(user);
    }

    @PutMapping("/{id:\\d+}")
    public User updateUser(@PathVariable Long id, @RequestBody UserDTO userDTO) {
        return userService.updateUser(id, userDTO);
    }

    @DeleteMapping("/{id:\\d+}")
    public void deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
    }

    @PatchMapping("/{id:\\d+}/status")
    public User updateUserStatus(@PathVariable Long id, @RequestBody Map<String, Integer> statusUpdate) {
        Integer enabled = statusUpdate.get("enabled");
        return userService.updateUserStatus(id, enabled);
    }

    @GetMapping("/{id:\\d+}/roles")
    public List<Role> getUserRoles(@PathVariable Long id) {
        return userService.getUserRoles(id);
    }

    @PutMapping("/{id:\\d+}/roles")
    public void assignRolesToUser(@PathVariable Long id, @RequestBody List<Long> roleIds) {
        userService.assignRolesToUser(id, roleIds);
    }

    @GetMapping("/selectable")
    public List<User> getSelectableUsers() {
        return userService.getSelectableUsers();
    }

    @GetMapping("/is-approver")
    public boolean isApprover() {
        // In a real application, this should check the current user's roles.
        return true;
    }

    /**
     * 获取可分配人员列表
     * Requirements: 4.1
     */
    @GetMapping("/assignable")
    public List<User> getAssignableUsers(@RequestParam(required = false) List<PersonnelStatus> statuses) {
        if (statuses != null && !statuses.isEmpty()) {
            return personnelSelectionService.getAssignableUsers(statuses);
        }
        return personnelSelectionService.getAssignableUsers();
    }

    /**
     * 按条件筛选人员
     * Requirements: 5.1, 5.2, 5.3, 5.4, 5.5
     */
    @GetMapping("/filter")
    public List<User> filterUsers(@RequestParam(required = false) List<PersonnelStatus> statuses,
                                 @RequestParam(required = false) String department,
                                 @RequestParam(required = false) String roleName,
                                 @RequestParam(required = false) String hireDateFrom,
                                 @RequestParam(required = false) String hireDateTo,
                                 @RequestParam(required = false) String keyword,
                                 @RequestParam(required = false, defaultValue = "false") Boolean includeResigned) {
        PersonnelFilterDTO filter = new PersonnelFilterDTO();
        filter.setStatuses(statuses);
        filter.setDepartment(department);
        filter.setRoleName(roleName);
        filter.setKeyword(keyword);
        filter.setIncludeResigned(includeResigned);
        
        // 处理日期参数
        if (hireDateFrom != null && !hireDateFrom.isEmpty()) {
            try {
                filter.setHireDateFrom(java.sql.Date.valueOf(hireDateFrom));
            } catch (IllegalArgumentException e) {
                // 忽略无效日期格式
            }
        }
        if (hireDateTo != null && !hireDateTo.isEmpty()) {
            try {
                filter.setHireDateTo(java.sql.Date.valueOf(hireDateTo));
            } catch (IllegalArgumentException e) {
                // 忽略无效日期格式
            }
        }
        
        return personnelSelectionService.filterUsers(filter);
    }

    /**
     * 搜索人员
     * Requirements: 4.3
     */
    @GetMapping("/search")
    public List<User> searchUsers(@RequestParam String keyword,
                                 @RequestParam(required = false) List<PersonnelStatus> statuses) {
        return personnelSelectionService.searchUsers(keyword, statuses);
    }

    /**
     * 更新人员状态
     * Requirements: 1.5, 6.2
     */
    @PatchMapping("/{id:\\d+}/personnel-status")
    public User updatePersonnelStatus(@PathVariable Long id, 
                                     @RequestBody PersonnelStatusUpdateDTO updateDTO) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof User operator)) {
            throw new AccessDeniedException("无法识别当前操作者");
        }

        return userService.updatePersonnelStatus(id, updateDTO.getStatus(),
                                               updateDTO.getReason(),
                                               updateDTO.getResignationReason(),
                                               updateDTO.getResignationDate(),
                                               operator.getId());
    }

    /**
     * 获取用户状态变更历史
     * Requirements: 6.2
     */
    @GetMapping("/{id:\\d+}/status-history")
    public List<UserStatusAudit> getUserStatusHistory(@PathVariable Long id) {
        return userStatusAuditService.getStatusHistory(id);
    }
}
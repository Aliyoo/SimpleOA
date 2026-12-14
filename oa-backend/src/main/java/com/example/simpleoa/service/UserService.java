package com.example.simpleoa.service;

import com.example.simpleoa.dto.UserDTO;
import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.PermissionRepository;
import com.example.simpleoa.repository.RoleRepository;
import com.example.simpleoa.repository.UserRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Date;
import java.util.List;

@Service
public class UserService implements UserDetailsService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final UserStatusAuditService userStatusAuditService;

    @Autowired
    public UserService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       RoleRepository roleRepository,
                       PermissionRepository permissionRepository,
                       UserStatusAuditService userStatusAuditService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.userStatusAuditService = userStatusAuditService;
    }

    @Caching(evict = {
        @CacheEvict(cacheNames = "user:list", allEntries = true),
        @CacheEvict(cacheNames = "user:assignable", allEntries = true),
        @CacheEvict(cacheNames = "user:search", allEntries = true),
        @CacheEvict(cacheNames = "user:filter", allEntries = true)
    })
    public User registerUser(User user) {
        // 检查用户名是否已存在
        if (userRepository.findByUsername(user.getUsername()) != null) {
            throw new RuntimeException("用户名已存在");
        }
        // 加密密码
        user.setPassword(this.passwordEncoder.encode(user.getPassword())); // Use this.passwordEncoder
        return userRepository.save(user);
    }

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new UsernameNotFoundException("用户不存在: " + username);
        }
        return user;
    }

    public User login(String username, String password) {
        // 1. 先根据用户名查找用户
        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new RuntimeException("用户名或密码错误");
        }
        
        // 2. 验证密码是否匹配
        String storedEncodedPassword = user.getPassword(); // 数据库中存储的加密密码
        if (!this.passwordEncoder.matches(password, storedEncodedPassword)) { // Use this.passwordEncoder
            throw new RuntimeException("用户名或密码错误");
        }
        
        return user;
    }

    @Caching(evict = {
        @CacheEvict(cacheNames = "user:list", allEntries = true),
        @CacheEvict(cacheNames = "user:assignable", allEntries = true),
        @CacheEvict(cacheNames = "user:search", allEntries = true),
        @CacheEvict(cacheNames = "user:filter", allEntries = true)
    })
    public User updateUser(User user) {
        User existingUser = userRepository.findById(user.getId()).orElse(null);
        if (existingUser == null) {
            throw new RuntimeException("用户不存在");
        }
        return userRepository.save(user);
    }

    @Caching(evict = {
        @CacheEvict(cacheNames = "user:list", allEntries = true),
        @CacheEvict(cacheNames = "user:assignable", allEntries = true),
        @CacheEvict(cacheNames = "user:search", allEntries = true),
        @CacheEvict(cacheNames = "user:filter", allEntries = true)
    })
    public User updateUser(Long id, UserDTO userDTO) {
        User existingUser = userRepository.findById(id).orElseThrow(() -> new RuntimeException("用户不存在"));
        
        // 更新用户信息，保留原有密码
        existingUser.setUsername(userDTO.getUsername());
        existingUser.setRealName(userDTO.getRealName());
        existingUser.setEmail(userDTO.getEmail());
        existingUser.setPhoneNumber(userDTO.getPhoneNumber());
        existingUser.setEnabled(userDTO.getEnabled());
        existingUser.setDepartment(userDTO.getDepartment());
        existingUser.setEmployeeNumber(userDTO.getEmployeeNumber());
        existingUser.setHireDate(userDTO.getHireDate());
        
        // 只有当提供了新密码时才更新密码
        if (userDTO.getPassword() != null && !userDTO.getPassword().trim().isEmpty()) {
            existingUser.setPassword(this.passwordEncoder.encode(userDTO.getPassword()));
        }
        
        return userRepository.save(existingUser);
    }

    @Caching(evict = {
        @CacheEvict(cacheNames = "user:list", allEntries = true),
        @CacheEvict(cacheNames = "user:assignable", allEntries = true),
        @CacheEvict(cacheNames = "user:search", allEntries = true),
        @CacheEvict(cacheNames = "user:filter", allEntries = true)
    })
    public void deleteUser(Long id) {
        if (!userRepository.existsById(id)) {
            throw new RuntimeException("用户不存在");
        }
        userRepository.deleteById(id);
    }

    //public boolean hasPermission(Long userId, String permissionName) {
    //    User user = userRepository.findById(userId).orElseThrow(() -> new RuntimeException("用户不存在"));
    //    if (user.getRole() == null) {
    //        return false;
    //    }
    //    return permissionRepository.existsByNameAndRole(permissionName, user.getRole());
    //}

    @Cacheable(cacheNames = "user:list", key = "'all'")
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Caching(evict = {
        @CacheEvict(cacheNames = "user:list", allEntries = true),
        @CacheEvict(cacheNames = "user:assignable", allEntries = true),
        @CacheEvict(cacheNames = "user:search", allEntries = true),
        @CacheEvict(cacheNames = "user:filter", allEntries = true)
    })
    public User updateUserStatus(Long id, Integer status) {
        User user = userRepository.findById(id).orElseThrow(() -> new RuntimeException("用户不存在"));
        user.setEnabled(status);
        return userRepository.save(user);
    }

    public List<Role> getUserRoles(Long userId) {
        User user = userRepository.findById(userId).orElseThrow(() -> new RuntimeException("用户不存在"));
        return user.getRoles();
    }

    @Caching(evict = {
        @CacheEvict(cacheNames = "user:list", allEntries = true),
        @CacheEvict(cacheNames = "user:assignable", allEntries = true),
        @CacheEvict(cacheNames = "user:search", allEntries = true),
        @CacheEvict(cacheNames = "user:filter", allEntries = true)
    })
    public void assignRolesToUser(Long userId, List<Long> roleIds) {
        User user = userRepository.findById(userId).orElseThrow(() -> new RuntimeException("用户不存在"));
        List<Role> roles = roleRepository.findAllById(roleIds);
        user.setRoles(roles);
        userRepository.save(user);
    }

    public List<User> getSelectableUsers() {
        // 这里可以添加逻辑来获取可选用户，除开管理员都可以选中
        List<String> usernames = Arrays.asList("admin");
        return userRepository.findByUsernameNotIn(usernames);
    }

    public User getUserById(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new RuntimeException("用户不存在"));
    }
    
    public User getUserByUsername(String username) {
        User user = userRepository.findByUsername(username);
        if (user == null) {
            throw new RuntimeException("用户不存在: " + username);
        }
        return user;
    }

    /**
     * 更新用户的人员状态
     * 
     * Requirements: 1.2, 1.5, 6.1, 6.3
     * 
     * @param userId 用户ID
     * @param newStatus 新状态
     * @param changeReason 变更原因（离职时必填）
     * @param operatorId 操作者ID
     * @return 更新后的用户
     */
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = "user:list", allEntries = true),
        @CacheEvict(cacheNames = "user:assignable", allEntries = true),
        @CacheEvict(cacheNames = "user:search", allEntries = true),
        @CacheEvict(cacheNames = "user:filter", allEntries = true)
    })
    public User updatePersonnelStatus(Long userId, PersonnelStatus newStatus, 
                                       String changeReason, Long operatorId) {
        String resignationReason = newStatus == PersonnelStatus.RESIGNED ? changeReason : null;
        return updatePersonnelStatus(userId, newStatus, changeReason, resignationReason, null, operatorId);
    }
    
    /**
     * 更新用户的人员状态（完整版本，支持离职信息）
     * 
     * Requirements: 1.2, 1.5, 6.1, 6.3
     * 
     * @param userId 用户ID
     * @param newStatus 新状态
     * @param changeReason 变更原因（必填）
     * @param resignationReason 离职原因（离职时必填）
     * @param resignationDate 离职日期（离职时可选，默认为当前日期）
     * @param operatorId 操作者ID
     * @return 更新后的用户
     */
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = "user:list", allEntries = true),
        @CacheEvict(cacheNames = "user:assignable", allEntries = true),
        @CacheEvict(cacheNames = "user:search", allEntries = true),
        @CacheEvict(cacheNames = "user:filter", allEntries = true)
    })
    public User updatePersonnelStatus(Long userId, PersonnelStatus newStatus, 
                                       String changeReason, String resignationReason,
                                       Date resignationDate, Long operatorId) {
        if (userId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }
        if (newStatus == null) {
            throw new IllegalArgumentException("新状态不能为空");
        }
        if (operatorId == null) {
            throw new IllegalArgumentException("操作者ID不能为空");
        }
        
        // 变更原因必填 (Requirements: 6.3)
        if (changeReason == null || changeReason.trim().isEmpty()) {
            throw new IllegalArgumentException("状态变更必须提供变更原因");
        }
        
        // 离职必须提供原因 (Requirements: 6.3)
        if (newStatus == PersonnelStatus.RESIGNED && 
            (resignationReason == null || resignationReason.trim().isEmpty())) {
            throw new IllegalArgumentException("离职操作必须提供离职原因");
        }
        
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new RuntimeException("用户不存在"));
        
        PersonnelStatus oldStatus = user.getPersonnelStatus();
        
        // 如果状态没有变化，直接返回
        if (oldStatus == newStatus) {
            return user;
        }
        
        // 更新用户状态
        user.setPersonnelStatus(newStatus);
        
        // 离职时设置离职信息 (Requirements: 1.2)
        if (newStatus == PersonnelStatus.RESIGNED) {
            // 使用提供的离职日期，如果没有提供则使用当前日期
            user.setResignationDate(resignationDate != null ? resignationDate : new Date());
            user.setResignationReason(resignationReason);
            // 同步更新 enabled 字段以保持向后兼容
            user.setEnabled(0);
        } else {
            // 非离职状态清除离职相关信息
            user.setResignationDate(null);
            user.setResignationReason(null);
            // 同步更新 enabled 字段
            user.setEnabled(1);
        }
        
        // 保存用户
        User savedUser = userRepository.save(user);
        
        // 创建审计记录 (Requirements: 6.1)
        userStatusAuditService.createAuditRecord(userId, oldStatus, newStatus, changeReason, operatorId);
        
        return savedUser;
    }
}

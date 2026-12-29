package com.example.simpleoa.service;

import com.example.simpleoa.dto.ProjectFormalizeRequestDTO;
import com.example.simpleoa.dto.ProjectOptionDTO;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ProjectStatus;
import com.example.simpleoa.model.Task;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.BudgetRepository;
import com.example.simpleoa.repository.LeaveRequestRepository;
import com.example.simpleoa.repository.PaymentCollectionRepository;
import com.example.simpleoa.repository.ProjectContractRepository;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.repository.ReimbursementRequestRepository;
import com.example.simpleoa.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

@Service
public class ProjectService {
    private static final Logger logger = LoggerFactory.getLogger(ProjectService.class);

    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final WorkTimeService workTimeService;
    private final ProjectMemberHistoryService memberHistoryService;
    private final ProjectContractRepository contractRepository;
    private final PaymentCollectionRepository paymentCollectionRepository;
    private final BudgetRepository budgetRepository;
    private final ReimbursementRequestRepository reimbursementRequestRepository;
    private final LeaveRequestRepository leaveRequestRepository;

    public ProjectService(ProjectRepository projectRepository,
                          UserRepository userRepository,
                          WorkTimeService workTimeService,
                          ProjectMemberHistoryService memberHistoryService,
                          ProjectContractRepository contractRepository) {
        this(projectRepository, userRepository, workTimeService, memberHistoryService, contractRepository,
                null, null, null, null);
    }

    @Autowired
    public ProjectService(ProjectRepository projectRepository,
                          UserRepository userRepository,
                          @org.springframework.context.annotation.Lazy WorkTimeService workTimeService,
                          @org.springframework.context.annotation.Lazy ProjectMemberHistoryService memberHistoryService,
                          ProjectContractRepository contractRepository,
                          PaymentCollectionRepository paymentCollectionRepository,
                          BudgetRepository budgetRepository,
                          ReimbursementRequestRepository reimbursementRequestRepository,
                          LeaveRequestRepository leaveRequestRepository) {
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.workTimeService = workTimeService;
        this.memberHistoryService = memberHistoryService;
        this.contractRepository = contractRepository;
        this.paymentCollectionRepository = paymentCollectionRepository;
        this.budgetRepository = budgetRepository;
        this.reimbursementRequestRepository = reimbursementRequestRepository;
        this.leaveRequestRepository = leaveRequestRepository;
    }

    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = "project:list", allEntries = true),
        @CacheEvict(cacheNames = "project:user", allEntries = true),
        @CacheEvict(cacheNames = "project:manager", allEntries = true)
    })
    public Project createProject(Project project) {
        if (project.getId() != null) {
            throw new IllegalArgumentException("创建项目时不能指定项目ID");
        }
        if (project.getTasks() != null) {
            for (Task task : project.getTasks()) {
                if (task == null) {
                    continue;
                }
                if (task.getId() != null) {
                    throw new IllegalArgumentException("创建项目时不能关联已存在的任务");
                }
                task.setProject(project);
            }
        }
        // 转正生命周期字段由专门的转正流程维护；普通创建不能伪造转正状态或时间
        project.setIsFormal(false);
        project.setChangeTime(null);

        logger.info("Creating new project: {}", project.getName());

        try {
            // 设置默认状态
            if (project.getStatus() == null) {
                project.setStatus(ProjectStatus.PLANNING);
                logger.info("Setting default status to PLANNING");
            }

            // 处理项目经理关系
            if (project.getManager() != null && project.getManager().getId() != null) {
                logger.info("Processing manager ID: {}", project.getManager().getId());
                User manager = userRepository.findById(project.getManager().getId())
                    .orElseThrow(() -> new RuntimeException("Manager not found with ID: " + project.getManager().getId()));
                project.setManager(manager);
            }

            // 处理项目成员关系
            Set<User> validMembers = new HashSet<>();
            if (project.getMembers() != null && !project.getMembers().isEmpty()) {
                for (User member : project.getMembers()) {
                    if (member != null && member.getId() != null) {
                        logger.info("Processing member ID: {}", member.getId());
                        userRepository.findById(member.getId()).ifPresent(validMembers::add);
                    }
                }
                project.setMembers(validMembers);
                logger.info("Processed {} valid members", validMembers.size());
            }

            // 保存项目
            Project savedProject = projectRepository.save(project);
            logger.info("Project successfully saved with ID: {}", savedProject.getId());
            
            // 记录初始成员加入历史
            for (User member : validMembers) {
                try {
                    memberHistoryService.recordMemberJoin(savedProject.getId(), member.getId(), null);
                    logger.info("Recorded initial member join: projectId={}, userId={}", 
                            savedProject.getId(), member.getId());
                } catch (Exception e) {
                    logger.warn("Failed to record member join history: {}", e.getMessage());
                }
            }
            
            return savedProject;
        } catch (Exception e) {
            logger.error("Failed to create project", e);
            throw e;
        }
    }

    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = "project:list", allEntries = true),
        @CacheEvict(cacheNames = "project:user", allEntries = true),
        @CacheEvict(cacheNames = "project:manager", allEntries = true)
    })
    public Project updateProject(Project project) {
        if (project.getId() == null) {
            throw new RuntimeException("项目ID不能为空");
        }
        
        Project existingProject = projectRepository.findByIdForUpdate(project.getId())
            .orElseThrow(() -> new RuntimeException("项目不存在"));

        // 验证状态转换是否合法（只有状态真正改变时才验证）
        if (project.getStatus() != null &&
            !project.getStatus().equals(existingProject.getStatus()) &&
            !isValidStatusTransition(existingProject.getStatus(), project.getStatus())) {
            throw new RuntimeException("非法的状态转换: " +
                existingProject.getStatus() + " -> " + project.getStatus());
        }

        // 保留关键字段；任务只能通过任务接口变更，避免整实体更新时级联改写在其他项目下的任务
        project.setCreatedAt(existingProject.getCreatedAt());
        project.setCreatedBy(existingProject.getCreatedBy());
        // 转正生命周期字段不通过普通项目编辑覆盖；总预算允许显式补录/更正，缺省时保留原值
        project.setIsFormal(existingProject.getIsFormal());
        project.setChangeTime(existingProject.getChangeTime());
        if (project.getTotalBudget() == null) {
            project.setTotalBudget(existingProject.getTotalBudget());
        } else if (project.getTotalBudget() < 0) {
            throw new IllegalArgumentException("项目总预算不能为负数");
        }
        project.setTasks(existingProject.getTasks() != null
                ? new ArrayList<>(existingProject.getTasks())
                : new ArrayList<>());

        // 获取旧成员ID集合
        Set<Long> oldMemberIds = existingProject.getMembers() != null 
            ? existingProject.getMembers().stream().map(User::getId).collect(java.util.stream.Collectors.toSet())
            : new HashSet<>();
        
        // 处理新成员列表并获取新成员ID集合
        Set<Long> newMemberIds = new HashSet<>();
        if (project.getMembers() != null && !project.getMembers().isEmpty()) {
            Set<User> validMembers = new HashSet<>();
            for (User member : project.getMembers()) {
                if (member != null && member.getId() != null) {
                    userRepository.findById(member.getId()).ifPresent(u -> {
                        validMembers.add(u);
                        newMemberIds.add(u.getId());
                    });
                }
            }
            project.setMembers(validMembers);
        } else {
            project.setMembers(new HashSet<>());
        }

        // 中途关闭或正常结项后，项目成员保持历史快照，不再调整
        boolean terminalMemberSnapshotApplies = (existingProject.getStatus() != null
                && existingProject.getStatus().isClosedOrCompleted())
                || (project.getStatus() != null && project.getStatus().isClosedOrCompleted());
        if (terminalMemberSnapshotApplies && !oldMemberIds.equals(newMemberIds)) {
            throw new RuntimeException("项目已关闭或结项，不能调整项目人员");
        }

        logger.info("Updating project {} with status transition: {} -> {}",
            project.getId(), existingProject.getStatus(), project.getStatus());
        
        // 保存项目
        Project savedProject = projectRepository.save(project);
        
        // 计算成员变更
        Set<Long> addedMemberIds = new HashSet<>(newMemberIds);
        addedMemberIds.removeAll(oldMemberIds); // 新增的成员
        
        Set<Long> removedMemberIds = new HashSet<>(oldMemberIds);
        removedMemberIds.removeAll(newMemberIds); // 移除的成员
        
        // 记录新增成员历史
        for (Long memberId : addedMemberIds) {
            try {
                memberHistoryService.recordMemberJoin(project.getId(), memberId, null);
                logger.info("Recorded member join via updateProject: projectId={}, userId={}", 
                        project.getId(), memberId);
            } catch (Exception e) {
                logger.warn("Failed to record member join history: {}", e.getMessage());
            }
        }
        
        // 记录移除成员历史
        for (Long memberId : removedMemberIds) {
            try {
                memberHistoryService.recordMemberLeave(project.getId(), memberId, null);
                logger.info("Recorded member leave via updateProject: projectId={}, userId={}", 
                        project.getId(), memberId);
            } catch (Exception e) {
                logger.warn("Failed to record member leave history: {}", e.getMessage());
            }
        }

        return savedProject;
    }

    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = "project:list", allEntries = true),
        @CacheEvict(cacheNames = "project:user", allEntries = true),
        @CacheEvict(cacheNames = "project:manager", allEntries = true)
    })
    public Project formalizeProject(Long projectId, ProjectFormalizeRequestDTO request) {
        Project project = projectRepository.findByIdForUpdate(projectId)
            .orElseThrow(() -> new RuntimeException("项目不存在"));

        if (Boolean.TRUE.equals(project.getIsFormal())) {
            throw new IllegalStateException("项目已是正式项目，不能重复转正");
        }
        if (project.getStatus() != null &&
            (project.getStatus().isClosedOrCompleted() || project.getStatus() == ProjectStatus.CANCELLED)) {
            throw new IllegalStateException("已关闭、结项或取消的项目不能转正");
        }

        ProjectFormalizeRequestDTO changes = request != null ? request : new ProjectFormalizeRequestDTO();
        Date effectiveStartDate = changes.getStartDate() != null ? changes.getStartDate() : project.getStartDate();
        Date effectiveEndDate = changes.getEndDate() != null ? changes.getEndDate() : project.getEndDate();
        if (effectiveStartDate == null || effectiveEndDate == null) {
            throw new IllegalArgumentException("项目开始日期和结束日期不能为空");
        }
        if (effectiveStartDate.after(effectiveEndDate)) {
            throw new IllegalArgumentException("项目开始日期不能晚于结束日期");
        }

        if (changes.getName() != null) {
            String name = changes.getName().trim();
            if (name.isEmpty()) {
                throw new IllegalArgumentException("项目名称不能为空");
            }
            project.setName(name);
        }
        if (changes.getDescription() != null) {
            project.setDescription(changes.getDescription());
        }
        if (changes.getStartDate() != null) {
            project.setStartDate(changes.getStartDate());
        }
        if (changes.getEndDate() != null) {
            project.setEndDate(changes.getEndDate());
        }
        if (changes.getPriority() != null) {
            project.setPriority(changes.getPriority());
        }
        if (changes.getType() != null) {
            project.setType(changes.getType());
        }
        if (changes.getTotalBudget() != null) {
            if (changes.getTotalBudget() < 0) {
                throw new IllegalArgumentException("项目总预算不能为负数");
            }
            project.setTotalBudget(changes.getTotalBudget());
        }
        if (changes.getManagerId() != null) {
            User manager = userRepository.findById(changes.getManagerId())
                .orElseThrow(() -> new IllegalArgumentException("项目经理不存在"));
            project.setManager(manager);
        }

        project.setIsFormal(true);
        project.setChangeTime(new Date());
        Project savedProject = projectRepository.save(project);
        logger.info("Project {} formalized at {}", projectId, savedProject.getChangeTime());
        return savedProject;
    }

    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = "project:list", allEntries = true),
        @CacheEvict(cacheNames = "project:user", allEntries = true),
        @CacheEvict(cacheNames = "project:manager", allEntries = true)
    })
    public void deleteProject(Long id) {
        Project project = projectRepository.findByIdForUpdate(id)
            .orElseThrow(() -> new RuntimeException("项目不存在"));

        logger.info("Attempting to delete project {} ({})", id, project.getName());

        // 检查是否有关联的预算数据
        try {
            // 检查工时记录
            Double totalHours = workTimeService.getTotalHoursByProject(project);
            if (totalHours != null && totalHours > 0) {
                logger.warn("项目 {} 已有 {} 工时记录，执行软删除", id, totalHours);
                // 软删除：标记项目为已取消状态
                project.setStatus(ProjectStatus.CANCELLED);
                projectRepository.save(project);
                return;
            }

            // 合同属于财务事实数据；已有合同的项目不能物理删除
            long contractCount = contractRepository.countByProjectId(id);
            if (contractCount > 0) {
                logger.warn("项目 {} 已有 {} 个合同，执行软删除", id, contractCount);
                project.setStatus(ProjectStatus.CANCELLED);
                projectRepository.save(project);
                return;
            }

            if (paymentCollectionRepository != null && paymentCollectionRepository.countByProjectId(id) > 0) {
                logger.warn("项目 {} 已有回款记录，执行软删除", id);
                project.setStatus(ProjectStatus.CANCELLED);
                projectRepository.save(project);
                return;
            }

            Long budgetCount = budgetRepository != null ? budgetRepository.countByProjectId(id) : null;
            if (budgetCount != null && budgetCount > 0) {
                logger.warn("项目 {} 已有 {} 个预算，执行软删除", id, budgetCount);
                project.setStatus(ProjectStatus.CANCELLED);
                projectRepository.save(project);
                return;
            }

            if (reimbursementRequestRepository != null && reimbursementRequestRepository.countByProjectId(id) > 0) {
                logger.warn("项目 {} 已有报销记录，执行软删除", id);
                project.setStatus(ProjectStatus.CANCELLED);
                projectRepository.save(project);
                return;
            }

            if (leaveRequestRepository != null && leaveRequestRepository.countByProjectId(id) > 0) {
                logger.warn("项目 {} 已有请假记录，执行软删除", id);
                project.setStatus(ProjectStatus.CANCELLED);
                projectRepository.save(project);
                return;
            }

            // 检查任务关联
            if (project.getTasks() != null && !project.getTasks().isEmpty()) {
                logger.warn("项目 {} 有 {} 个任务，执行软删除", id, project.getTasks().size());
                project.setStatus(ProjectStatus.CANCELLED);
                projectRepository.save(project);
                return;
            }

            // 检查活跃成员
            if (project.getMembers() != null && !project.getMembers().isEmpty()) {
                logger.warn("项目 {} 有 {} 个成员，执行软删除", id, project.getMembers().size());
                project.setStatus(ProjectStatus.CANCELLED);
                projectRepository.save(project);
                return;
            }

            // 只有在没有关联数据时才物理删除
            logger.info("项目 {} 没有关联数据，执行物理删除", id);
            projectRepository.delete(project);

        } catch (Exception e) {
            logger.error("删除项目 {} 时发生错误，执行软删除", id, e);
            // 发生错误时执行软删除
            project.setStatus(ProjectStatus.CANCELLED);
            projectRepository.save(project);
        }
    }

    @Cacheable(cacheNames = "project:list", key = "'all'")
    public List<Project> getAllProjects() {
        return projectRepository.findAll();
    }

    /**
     * 项目下拉选项：只返回 id/name 的轻量列表，供筛选控件使用。
     */
    public List<ProjectOptionDTO> getProjectOptions() {
        return projectRepository.findProjectOptions();
    }

    public Project getProjectById(Long id) {
        return projectRepository.findById(id).orElse(null);
    }

    /**
     * 添加项目成员
     * 同时记录成员加入历史
     * 
     * Requirements: 3.1
     * 
     * @param projectId 项目ID
     * @param userId 用户ID
     * @return 更新后的项目
     */
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = "project:list", allEntries = true),
        @CacheEvict(cacheNames = "project:user", allEntries = true),
        @CacheEvict(cacheNames = "project:manager", allEntries = true)
    })
    public Project addMember(Long projectId, Long userId) {
        return addMember(projectId, userId, null);
    }
    
    /**
     * 添加项目成员（带操作人）
     * 同时记录成员加入历史
     * 
     * Requirements: 3.1
     * 
     * @param projectId 项目ID
     * @param userId 用户ID
     * @param operatorId 操作人ID
     * @return 更新后的项目
     */
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = "project:list", allEntries = true),
        @CacheEvict(cacheNames = "project:user", allEntries = true),
        @CacheEvict(cacheNames = "project:manager", allEntries = true)
    })
    public Project addMember(Long projectId, Long userId, Long operatorId) {
        logger.info("Adding member to project: projectId={}, userId={}, operatorId={}", 
                projectId, userId, operatorId);
        
        Project project = projectRepository.findByIdForUpdate(projectId)
                .orElseThrow(() -> new RuntimeException("Project not found"));
        if (project.getStatus() != null && project.getStatus().isClosedOrCompleted()) {
            throw new RuntimeException("项目已关闭或结项，不能添加成员");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        // 添加成员到项目
        project.getMembers().add(user);
        Project savedProject = projectRepository.save(project);
        
        // 记录成员加入历史
        try {
            memberHistoryService.recordMemberJoin(projectId, userId, operatorId);
            logger.info("Member join history recorded: projectId={}, userId={}", projectId, userId);
        } catch (IllegalStateException e) {
            // 如果用户已是成员，忽略历史记录错误（可能是重复添加）
            logger.warn("Member history already exists: {}", e.getMessage());
        }
        
        return savedProject;
    }

    /**
     * 移除项目成员
     * 同时记录成员离开历史（软删除）
     * 
     * Requirements: 3.2
     * 
     * @param projectId 项目ID
     * @param userId 用户ID
     * @return 更新后的项目
     */
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = "project:list", allEntries = true),
        @CacheEvict(cacheNames = "project:user", allEntries = true),
        @CacheEvict(cacheNames = "project:manager", allEntries = true)
    })
    public Project removeMember(Long projectId, Long userId) {
        return removeMember(projectId, userId, null);
    }
    
    /**
     * 移除项目成员（带操作人）
     * 同时记录成员离开历史（软删除）
     * 
     * Requirements: 3.2
     * 
     * @param projectId 项目ID
     * @param userId 用户ID
     * @param operatorId 操作人ID
     * @return 更新后的项目
     */
    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = "project:list", allEntries = true),
        @CacheEvict(cacheNames = "project:user", allEntries = true),
        @CacheEvict(cacheNames = "project:manager", allEntries = true)
    })
    public Project removeMember(Long projectId, Long userId, Long operatorId) {
        logger.info("Removing member from project: projectId={}, userId={}, operatorId={}", 
                projectId, userId, operatorId);
        
        Project project = projectRepository.findByIdForUpdate(projectId)
                .orElseThrow(() -> new RuntimeException("Project not found"));
        if (project.getStatus() != null && project.getStatus().isClosedOrCompleted()) {
            throw new RuntimeException("项目已关闭或结项，不能移除成员");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        
        // 从项目中移除成员（按ID匹配，避免equals导致移除失败）
        boolean removed = project.getMembers().removeIf(member ->
            member != null && member.getId() != null && member.getId().equals(userId));
        if (!removed) {
            logger.warn("Member not found in project members: projectId={}, userId={}", projectId, userId);
        }
        Project savedProject = projectRepository.save(project);
        
        // 记录成员离开历史（软删除）
        try {
            memberHistoryService.recordMemberLeave(projectId, userId, operatorId);
            logger.info("Member leave history recorded: projectId={}, userId={}", projectId, userId);
        } catch (IllegalStateException e) {
            // 如果用户不是成员，忽略历史记录错误
            logger.warn("Member history not found: {}", e.getMessage());
        }
        
        return savedProject;
    }

    @Caching(evict = {
        @CacheEvict(cacheNames = "project:list", allEntries = true),
        @CacheEvict(cacheNames = "project:user", allEntries = true),
        @CacheEvict(cacheNames = "project:manager", allEntries = true)
    })
    public Project addTask(Long projectId, Task task) {
        Project project = projectRepository.findById(projectId).orElseThrow(() -> new RuntimeException("Project not found"));
        task.setId(null);
        task.setProject(project);
        project.getTasks().add(task);
        return projectRepository.save(project);
    }

    @Caching(evict = {
        @CacheEvict(cacheNames = "project:list", allEntries = true),
        @CacheEvict(cacheNames = "project:user", allEntries = true),
        @CacheEvict(cacheNames = "project:manager", allEntries = true)
    })
    public Project updateTask(Long projectId, Task task) {
        Project project = projectRepository.findById(projectId).orElseThrow(() -> new RuntimeException("Project not found"));
        boolean taskBelongsToProject = project.getTasks().stream()
                .anyMatch(existingTask -> Objects.equals(existingTask.getId(), task.getId()));
        if (!taskBelongsToProject) {
            throw new RuntimeException("任务不属于该项目");
        }
        task.setProject(project);
        project.getTasks().removeIf(existingTask -> Objects.equals(existingTask.getId(), task.getId()));
        project.getTasks().add(task);
        return projectRepository.save(project);
    }

    @Transactional
    @Caching(evict = {
        @CacheEvict(cacheNames = "project:list", allEntries = true),
        @CacheEvict(cacheNames = "project:user", allEntries = true),
        @CacheEvict(cacheNames = "project:manager", allEntries = true)
    })
    public Project updateStatus(Long projectId, String status) {
        Project project = projectRepository.findByIdForUpdate(projectId)
            .orElseThrow(() -> new RuntimeException("项目不存在"));

        ProjectStatus newStatus = ProjectStatus.valueOf(status);

        // 验证状态转换是否合法（只有状态真正改变时才验证）
        if (!newStatus.equals(project.getStatus()) &&
            !isValidStatusTransition(project.getStatus(), newStatus)) {
            throw new RuntimeException("非法的状态转换: " +
                project.getStatus() + " -> " + newStatus);
        }

        ProjectStatus oldStatus = project.getStatus();
        project.setStatus(newStatus);

        Project savedProject = projectRepository.save(project);

        logger.info("Project {} status updated: {} -> {}",
            projectId, oldStatus, newStatus);

        return savedProject;
    }

    public List<Task> getTasksByProject(Long projectId) {
        Project project = projectRepository.findById(projectId).orElseThrow(() -> new RuntimeException("Project not found"));
        return new ArrayList<>(project.getTasks());
    }

    public Set<User> getProjectMembers(Long projectId) {
        Project project = projectRepository.findById(projectId).orElseThrow(() -> new RuntimeException("Project not found"));
        return project.getMembers();
    }

    public Double getTotalHoursByProject(Long projectId) {
        Project project = projectRepository.findById(projectId).orElseThrow(() -> new RuntimeException("Project not found"));
        return workTimeService.getTotalHoursByProject(project);
    }

    private LocalDate toLocalDate(Date date) {
        if (date == null) {
            return null;
        }
        if (date instanceof java.sql.Date sqlDate) {
            return sqlDate.toLocalDate();
        }
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
    }

    public Map<String, Object> getDetailedStatsByProject(Long projectId, Date startDate, Date endDate) {
        Project project = projectRepository.findById(projectId).orElseThrow(() -> new RuntimeException("Project not found"));
        return workTimeService.getDetailedStatsByProject(project, toLocalDate(startDate), toLocalDate(endDate));
    }

    public Map<String, Double> getHoursByProjectType(Long projectId, Date startDate, Date endDate) {
        Project project = projectRepository.findById(projectId).orElseThrow(() -> new RuntimeException("Project not found"));
        return workTimeService.getHoursByProjectType(project, toLocalDate(startDate), toLocalDate(endDate));
    }

    public Map<ProjectStatus, Double> getHoursByProjectStatus(Long projectId, Date startDate, Date endDate) {
        Project project = projectRepository.findById(projectId).orElseThrow(() -> new RuntimeException("Project not found"));
        return workTimeService.getHoursByProjectStatus(project, toLocalDate(startDate), toLocalDate(endDate));
    }

    public Map<String, Double> getHoursByProjectPriority(Long projectId, Date startDate, Date endDate) {
        Project project = projectRepository.findById(projectId).orElseThrow(() -> new RuntimeException("Project not found"));
        return workTimeService.getHoursByProjectPriority(project, toLocalDate(startDate), toLocalDate(endDate));
    }

    /**
     * 获取用户参与的项目列表
     * @param userId 用户ID
     * @return 用户参与的项目列表
     */
    @Cacheable(cacheNames = "project:user", key = "#userId")
    public List<Project> getProjectsByUserId(Long userId) {
        logger.info("Getting projects for user ID: {}", userId);
        return projectRepository.findByUserId(userId);
    }

    /**
     * 获取项目经理管理的项目列表
     * @param managerId 项目经理ID
     * @return 项目经理管理的项目列表
     */
    @Cacheable(cacheNames = "project:manager", key = "#managerId")
    public List<Project> getProjectsByManagerId(Long managerId) {
        logger.info("Getting projects managed by manager ID: {}", managerId);
        return projectRepository.findByManagerId(managerId);
    }
//
//     /**
//      * 获取项目成员列表
//      * @param projectId 项目ID
//      * @return 项目成员列表
//      */
//     public List<User> getProjectMembers(Long projectId) {
//         logger.info("Getting members for project ID: {}", projectId);
//         Project project = projectRepository.findById(projectId)
//                 .orElseThrow(() -> new RuntimeException("项目不存在: " + projectId));
//
//         return project.getMembers() != null ?
//                 project.getMembers().stream().toList() :
//                 new ArrayList<>();
//     }

    /**
     * 批量获取多个项目的成员列表（优化N+1查询）
     * @param projectIds 项目ID列表
     * @return Map<projectId, Set<User>>
     */
    @Transactional(readOnly = true)
    public Map<Long, Set<User>> getBatchProjectMembers(List<Long> projectIds) {
        logger.info("批量获取项目成员: projectIds={}", projectIds);
        
        if (projectIds == null || projectIds.isEmpty()) {
            return new HashMap<>();
        }
        
        // 一次性查询所有项目（包含成员关系）
        List<Project> projects = projectRepository.findAllById(projectIds);
        
        // 构建结果Map
        Map<Long, Set<User>> result = new HashMap<>();
        for (Project project : projects) {
            Set<User> members = project.getMembers();
            result.put(project.getId(), members != null ? members : new HashSet<>());
        }
        
        // 对于不存在的项目ID，返回空Set
        for (Long projectId : projectIds) {
            if (!result.containsKey(projectId)) {
                result.put(projectId, new HashSet<>());
            }
        }
        
        logger.info("批量获取项目成员完成: 共{}个项目", result.size());
        return result;
    }

    /**
     * 验证项目状态转换是否合法
     * @param currentStatus 当前状态
     * @param newStatus 新状态
     * @return 是否为合法转换
     */
    private boolean isValidStatusTransition(ProjectStatus currentStatus, ProjectStatus newStatus) {
        if (currentStatus == null) {
            // 新项目可以从任何状态开始
            return true;
        }

        // 已完成、已取消或已结项的项目不能再改变状态
        if (currentStatus == ProjectStatus.COMPLETED || currentStatus == ProjectStatus.CANCELLED
                || currentStatus == ProjectStatus.CLOSED) {
            return false;
        }

        // 任意未结项状态都可以转为已结项
        if (newStatus == ProjectStatus.CLOSED) {
            return true;
        }

        // 定义合法的状态转换规则
        switch (currentStatus) {
            case PLANNING:
                return newStatus == ProjectStatus.IN_PROGRESS ||
                       newStatus == ProjectStatus.REQUIREMENT ||
                       newStatus == ProjectStatus.DESIGN ||
                       newStatus == ProjectStatus.CANCELLED;

            case IN_PROGRESS:
                return newStatus == ProjectStatus.REQUIREMENT ||
                       newStatus == ProjectStatus.DESIGN ||
                       newStatus == ProjectStatus.DEVELOPMENT ||
                       newStatus == ProjectStatus.ACCEPTANCE ||
                       newStatus == ProjectStatus.COMPLETED ||
                       newStatus == ProjectStatus.CANCELLED;

            case REQUIREMENT:
                return newStatus == ProjectStatus.DESIGN ||
                       newStatus == ProjectStatus.DEVELOPMENT ||
                       newStatus == ProjectStatus.ACCEPTANCE ||
                       newStatus == ProjectStatus.COMPLETED ||
                       newStatus == ProjectStatus.CANCELLED;

            case DESIGN:
                return newStatus == ProjectStatus.DEVELOPMENT ||
                       newStatus == ProjectStatus.ACCEPTANCE ||
                       newStatus == ProjectStatus.COMPLETED ||
                       newStatus == ProjectStatus.CANCELLED;

            case DEVELOPMENT:
                return newStatus == ProjectStatus.ACCEPTANCE ||
                       newStatus == ProjectStatus.COMPLETED ||
                       newStatus == ProjectStatus.CANCELLED;

            case ACCEPTANCE:
                return newStatus == ProjectStatus.COMPLETED ||
                       newStatus == ProjectStatus.CANCELLED;

            default:
                return false;
        }
    }
}

package com.example.simpleoa.service.impl;

import com.example.simpleoa.dto.PersonnelFilterDTO;
import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.UserRepository;
import com.example.simpleoa.service.PersonnelSelectionService;
import com.example.simpleoa.util.CacheKeyUtil;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 人员选择服务实现类
 * 
 * Requirements: 4.1, 4.3, 4.5, 5.1, 5.2, 5.3, 5.4, 5.5
 */
@Service
public class PersonnelSelectionServiceImpl implements PersonnelSelectionService {

    /**
     * 默认可分配状态：在职和试用期
     */
    private static final List<PersonnelStatus> DEFAULT_ASSIGNABLE_STATUSES = 
            Arrays.asList(PersonnelStatus.ACTIVE, PersonnelStatus.PROBATION);

    @Autowired
    private UserRepository userRepository;

    /**
     * 获取可分配人员列表（默认只返回ACTIVE和PROBATION状态）
     * Property 8: 可分配用户只返回活跃状态
     * Requirements: 4.1
     */
    @Override
    @Cacheable(cacheNames = "user:assignable", key = "'default'")
    public List<User> getAssignableUsers() {
        // 使用兼容 NULL 状态的查询方法，将 NULL 视为 ACTIVE
        return userRepository.findByPersonnelStatusInOrNull(DEFAULT_ASSIGNABLE_STATUSES);
    }

    /**
     * 获取可分配人员列表（支持自定义状态过滤）
     * Property 11: 包含离职用户选项生效
     * Requirements: 4.5
     */
    @Override
    @Cacheable(
        cacheNames = "user:assignable",
        key = "T(com.example.simpleoa.util.CacheKeyUtil).statusListKey(#includeStatuses)",
        condition = "#includeStatuses != null && !#includeStatuses.isEmpty()"
    )
    public List<User> getAssignableUsers(List<PersonnelStatus> includeStatuses) {
        if (includeStatuses == null || includeStatuses.isEmpty()) {
            return getAssignableUsers();
        }
        // 使用兼容 NULL 状态的查询方法，将 NULL 视为 ACTIVE
        return userRepository.findByPersonnelStatusInOrNull(includeStatuses);
    }

    /**
     * 按条件筛选人员
     * Property 12: 组合筛选AND逻辑
     * Requirements: 5.1, 5.2, 5.3, 5.4, 5.5
     */
    @Override
    @Cacheable(cacheNames = "user:filter", key = "T(com.example.simpleoa.util.CacheKeyUtil).personnelFilterKey(#filter)")
    public List<User> filterUsers(PersonnelFilterDTO filter) {
        Specification<User> spec = buildFilterSpecification(filter);
        return userRepository.findAll(spec);
    }

    /**
     * 搜索人员（支持姓名、工号、部门）
     * Property 10: 人员搜索多字段匹配
     * Requirements: 4.3
     */
    @Override
    @Cacheable(cacheNames = "user:search", key = "#root.target.searchCacheKey(#keyword, #includeStatuses)")
    public List<User> searchUsers(String keyword, List<PersonnelStatus> includeStatuses) {
        List<PersonnelStatus> statuses = (includeStatuses != null && !includeStatuses.isEmpty()) 
                ? includeStatuses 
                : DEFAULT_ASSIGNABLE_STATUSES;
        
        if (keyword == null || keyword.trim().isEmpty()) {
            return userRepository.findByPersonnelStatusIn(statuses);
        }
        
        return userRepository.searchByKeyword(statuses, keyword.trim());
    }

    public String searchCacheKey(String keyword, List<PersonnelStatus> includeStatuses) {
        List<PersonnelStatus> statuses = (includeStatuses != null && !includeStatuses.isEmpty()) 
            ? includeStatuses 
            : DEFAULT_ASSIGNABLE_STATUSES;
        return CacheKeyUtil.searchKey(keyword, statuses);
    }

    /**
     * 构建筛选条件Specification
     * 所有条件使用AND逻辑组合
     */
    private Specification<User> buildFilterSpecification(PersonnelFilterDTO filter) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();

            // 状态筛选 - Requirements: 5.1
            List<PersonnelStatus> statuses = determineStatuses(filter);
            if (!statuses.isEmpty()) {
                predicates.add(root.get("personnelStatus").in(statuses));
            }

            // 部门筛选 - Requirements: 5.2
            if (filter.getDepartment() != null && !filter.getDepartment().trim().isEmpty()) {
                predicates.add(criteriaBuilder.equal(root.get("department"), filter.getDepartment().trim()));
            }

            // 角色筛选 - Requirements: 5.3
            if (filter.getRoleName() != null && !filter.getRoleName().trim().isEmpty()) {
                Join<Object, Object> rolesJoin = root.join("roles", JoinType.INNER);
                predicates.add(criteriaBuilder.equal(rolesJoin.get("name"), filter.getRoleName().trim()));
                query.distinct(true);
            }

            // 入职日期范围筛选 - Requirements: 5.4
            if (filter.getHireDateFrom() != null) {
                predicates.add(criteriaBuilder.greaterThanOrEqualTo(root.get("hireDate"), filter.getHireDateFrom()));
            }
            if (filter.getHireDateTo() != null) {
                predicates.add(criteriaBuilder.lessThanOrEqualTo(root.get("hireDate"), filter.getHireDateTo()));
            }

            // 关键字搜索 - Requirements: 5.5
            if (filter.getKeyword() != null && !filter.getKeyword().trim().isEmpty()) {
                String keyword = "%" + filter.getKeyword().trim().toLowerCase() + "%";
                Predicate namePredicate = criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("realName")), keyword);
                Predicate employeeNumberPredicate = criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("employeeNumber")), keyword);
                Predicate departmentPredicate = criteriaBuilder.like(
                        criteriaBuilder.lower(root.get("department")), keyword);
                predicates.add(criteriaBuilder.or(namePredicate, employeeNumberPredicate, departmentPredicate));
            }

            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }

    /**
     * 确定要筛选的状态列表
     * Property 5: 筛选器正确过滤离职用户
     */
    private List<PersonnelStatus> determineStatuses(PersonnelFilterDTO filter) {
        // 如果明确指定了状态列表，使用指定的状态
        if (filter.getStatuses() != null && !filter.getStatuses().isEmpty()) {
            return filter.getStatuses();
        }
        
        // 如果includeResigned为true，返回所有状态
        if (Boolean.TRUE.equals(filter.getIncludeResigned())) {
            return Arrays.asList(PersonnelStatus.values());
        }
        
        // 默认返回非离职状态（快捷预设：全部在职人员）
        // Requirements: 5.6
        return Arrays.asList(PersonnelStatus.ACTIVE, PersonnelStatus.PROBATION, PersonnelStatus.SUSPENDED);
    }
}

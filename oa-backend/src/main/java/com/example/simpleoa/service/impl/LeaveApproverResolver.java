package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.UserRepository;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 统一的请假审批人解析器：项目经理优先，按角色侧领导与组织角色兜底。
 */
@Component
public class LeaveApproverResolver {

    private static final List<String> HR_ROLES = Arrays.asList(
            "ROLE_HR_MANAGER", "HR_MANAGER", "ROLE_HR", "HR"
    );

    private static final List<String> HR_FALLBACK_ROLES = Arrays.asList(
            "ROLE_FINANCE", "FINANCE"
    );

    private static final List<String> GLOBAL_FALLBACK_ROLES = Arrays.asList(
            "ROLE_PROJECT_MANAGER", "ROLE_MANAGER", "MANAGER", "ROLE_ADMIN", "ADMIN"
    );

    private final UserRepository userRepository;

    public LeaveApproverResolver(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public Optional<User> resolveFirstStageApprover(User applicant, Project project) {
        if (applicant == null || applicant.getId() == null) {
            return Optional.empty();
        }
        Set<Long> excluded = Set.of(applicant.getId());

        if (project != null && isEligible(project.getManager(), excluded)) {
            return Optional.of(project.getManager());
        }

        Optional<User> sideLeader = findRoleMatchedSideLeader(applicant, excluded);
        if (sideLeader.isPresent()) {
            return sideLeader;
        }

        for (String leaderRole : Arrays.asList("ROLE_SOFTWARE_LEADER", "ROLE_HARDWARE_LEADER")) {
            Optional<User> leader = firstEligible(userRepository.findByRoles_Name(leaderRole), excluded);
            if (leader.isPresent()) {
                return leader;
            }
        }

        if (applicant.getDepartment() != null && !applicant.getDepartment().isBlank()) {
            for (String deptRole : Arrays.asList("ROLE_MANAGER", "MANAGER")) {
                Optional<User> deptManager = firstEligible(
                        userRepository.findByDepartmentAndRoles_Name(applicant.getDepartment(), deptRole), excluded);
                if (deptManager.isPresent()) {
                    return deptManager;
                }
            }
        }

        for (String fallbackRole : GLOBAL_FALLBACK_ROLES) {
            Optional<User> fallback = firstEligible(userRepository.findByRoles_Name(fallbackRole), excluded);
            if (fallback.isPresent()) {
                return fallback;
            }
        }

        return Optional.empty();
    }

    public Optional<User> resolveLeaderApprover(User applicant, Long firstApproverId) {
        if (applicant == null || applicant.getId() == null) {
            return Optional.empty();
        }
        Set<Long> excluded = new HashSet<>();
        excluded.add(applicant.getId());
        if (firstApproverId != null) {
            excluded.add(firstApproverId);
        }

        Optional<User> matched = findRoleMatchedSideLeader(applicant, excluded);
        if (matched.isPresent()) {
            return matched;
        }

        for (String leaderRole : Arrays.asList("ROLE_SOFTWARE_LEADER", "ROLE_HARDWARE_LEADER")) {
            Optional<User> leader = firstEligible(userRepository.findByRoles_Name(leaderRole), excluded);
            if (leader.isPresent()) {
                return leader;
            }
        }
        return Optional.empty();
    }

    public Optional<User> resolveHrApprover(User applicant, Long previousApproverId) {
        if (applicant == null || applicant.getId() == null) {
            return Optional.empty();
        }
        Set<Long> excluded = new HashSet<>();
        excluded.add(applicant.getId());
        if (previousApproverId != null) {
            excluded.add(previousApproverId);
        }

        for (String roleName : HR_ROLES) {
            Optional<User> hr = firstEligible(userRepository.findByRoles_Name(roleName), excluded);
            if (hr.isPresent()) {
                return hr;
            }
        }
        for (String fallbackRole : HR_FALLBACK_ROLES) {
            Optional<User> fallback = firstEligible(userRepository.findByRoles_Name(fallbackRole), excluded);
            if (fallback.isPresent()) {
                return fallback;
            }
        }
        return Optional.empty();
    }

    public boolean isEligible(User candidate, Set<Long> excludedUserIds) {
        if (candidate == null || candidate.getId() == null) {
            return false;
        }
        if (excludedUserIds != null && excludedUserIds.contains(candidate.getId())) {
            return false;
        }
        if (candidate.getEnabled() != null && candidate.getEnabled() != 1) {
            return false;
        }
        return candidate.getPersonnelStatus() == null || candidate.getPersonnelStatus() != PersonnelStatus.RESIGNED;
    }

    private Optional<User> findRoleMatchedSideLeader(User applicant, Set<Long> excluded) {
        List<String> preferredLeaderRoles = new ArrayList<>();
        if (hasAnyRole(applicant, "ROLE_SOFTWARE_STAFF", "ROLE_PROJECT_MANAGER")) {
            preferredLeaderRoles.add("ROLE_SOFTWARE_LEADER");
        }
        if (hasAnyRole(applicant, "ROLE_HARDWARE_STAFF")) {
            preferredLeaderRoles.add("ROLE_HARDWARE_LEADER");
        }
        for (String leaderRole : preferredLeaderRoles) {
            Optional<User> leader = firstEligible(userRepository.findByRoles_Name(leaderRole), excluded);
            if (leader.isPresent()) {
                return leader;
            }
        }
        return Optional.empty();
    }

    private boolean hasAnyRole(User user, String... targetRoles) {
        if (user.getRoles() == null) {
            return false;
        }
        Set<String> targets = new HashSet<>(Arrays.asList(targetRoles));
        return user.getRoles().stream()
                .filter(Objects::nonNull)
                .map(Role::getName)
                .filter(Objects::nonNull)
                .anyMatch(targets::contains);
    }

    private Optional<User> firstEligible(List<User> candidates, Set<Long> excluded) {
        if (candidates == null) {
            return Optional.empty();
        }
        return candidates.stream()
                .filter(candidate -> isEligible(candidate, excluded))
                .findFirst();
    }
}

package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaveApproverResolverTest {

    @Mock
    private UserRepository userRepository;

    private LeaveApproverResolver resolver;

    @BeforeEach
    void setUp() {
        resolver = new LeaveApproverResolver(userRepository);
    }

    @Test
    void firstStagePrefersEligibleProjectManager() {
        User applicant = user(1L, "staff", "R&D", "ROLE_SOFTWARE_STAFF");
        User pm = user(2L, "pm", "PMO", "ROLE_PROJECT_MANAGER");
        Project project = new Project();
        project.setId(10L);
        project.setName("OA升级");
        project.setManager(pm);

        Optional<User> result = resolver.resolveFirstStageApprover(applicant, project);

        assertThat(result).contains(pm);
    }

    @Test
    void firstStageSkipsSelfDisabledOrResignedProjectManagerAndFallsBackToSideLeader() {
        User pmApplicant = user(2L, "pm", "PMO", "ROLE_PROJECT_MANAGER");
        User softwareLeader = user(3L, "sw-leader", "Tech", "ROLE_SOFTWARE_LEADER");

        Project selfManagedProject = new Project();
        selfManagedProject.setId(10L);
        selfManagedProject.setManager(pmApplicant);

        when(userRepository.findByRoles_Name("ROLE_SOFTWARE_LEADER")).thenReturn(List.of(softwareLeader));

        assertThat(resolver.resolveFirstStageApprover(pmApplicant, selfManagedProject)).contains(softwareLeader);

        User disabledPm = user(4L, "disabled-pm", "PMO", "ROLE_PROJECT_MANAGER");
        disabledPm.setEnabled(0);
        User resignedPm = user(5L, "resigned-pm", "PMO", "ROLE_PROJECT_MANAGER");
        resignedPm.setPersonnelStatus(PersonnelStatus.RESIGNED);
        User hardwareStaff = user(6L, "hw-staff", "HW", "ROLE_HARDWARE_STAFF");
        User hardwareLeader = user(7L, "hw-leader", "HW", "ROLE_HARDWARE_LEADER");

        Project disabledProject = new Project();
        disabledProject.setManager(disabledPm);
        Project resignedProject = new Project();
        resignedProject.setManager(resignedPm);

        when(userRepository.findByRoles_Name("ROLE_HARDWARE_LEADER")).thenReturn(List.of(hardwareLeader));

        assertThat(resolver.resolveFirstStageApprover(hardwareStaff, disabledProject)).contains(hardwareLeader);
        assertThat(resolver.resolveFirstStageApprover(hardwareStaff, resignedProject)).contains(hardwareLeader);
    }

    @Test
    void firstStageFallsBackThroughDepartmentAndGlobalRolesWhenNoProjectOrLeader() {
        User applicant = user(1L, "staff", "R&D", "ROLE_USER");
        User deptManager = user(2L, "dept-mgr", "R&D", "ROLE_MANAGER");
        User admin = user(9L, "admin", "HQ", "ROLE_ADMIN");

        lenient().when(userRepository.findByRoles_Name("ROLE_SOFTWARE_LEADER")).thenReturn(List.of());
        lenient().when(userRepository.findByRoles_Name("ROLE_HARDWARE_LEADER")).thenReturn(List.of());
        when(userRepository.findByDepartmentAndRoles_Name("R&D", "ROLE_MANAGER")).thenReturn(List.of(deptManager));

        assertThat(resolver.resolveFirstStageApprover(applicant, null)).contains(deptManager);

        // When applicant is the only dept manager and no leaders/PM exist, falls back to admin
        User mgrApplicant = user(2L, "dept-mgr", "R&D", "ROLE_MANAGER");
        when(userRepository.findByDepartmentAndRoles_Name("R&D", "ROLE_MANAGER")).thenReturn(List.of(mgrApplicant));
        when(userRepository.findByDepartmentAndRoles_Name("R&D", "MANAGER")).thenReturn(List.of());
        when(userRepository.findByRoles_Name("ROLE_PROJECT_MANAGER")).thenReturn(List.of());
        when(userRepository.findByRoles_Name("ROLE_MANAGER")).thenReturn(List.of(mgrApplicant));
        when(userRepository.findByRoles_Name("MANAGER")).thenReturn(List.of());
        when(userRepository.findByRoles_Name("ROLE_ADMIN")).thenReturn(List.of(admin));

        assertThat(resolver.resolveFirstStageApprover(mgrApplicant, null)).contains(admin);
    }

    @Test
    void leaderApproverExcludesApplicantAndFirstStageApprover() {
        User applicant = user(1L, "staff", "R&D", "ROLE_SOFTWARE_STAFF");
        User softwareLeader = user(3L, "sw-leader", "Tech", "ROLE_SOFTWARE_LEADER");

        when(userRepository.findByRoles_Name("ROLE_SOFTWARE_LEADER")).thenReturn(List.of(softwareLeader));

        // Different from first-stage PM (2L) -> returns softwareLeader
        assertThat(resolver.resolveLeaderApprover(applicant, 2L)).contains(softwareLeader);
        // Same as first-stage approver (3L) -> skipped so no duplicate stage
        lenient().when(userRepository.findByRoles_Name("ROLE_HARDWARE_LEADER")).thenReturn(List.of());
        assertThat(resolver.resolveLeaderApprover(applicant, 3L)).isEmpty();
    }

    @Test
    void hrApproverExcludesApplicantAndPreviousApprover() {
        User applicant = user(1L, "staff", "R&D", "ROLE_USER");
        User firstHr = user(2L, "hr-1", "HR", "ROLE_HR");
        User secondHr = user(3L, "hr-2", "HR", "ROLE_HR");

        when(userRepository.findByRoles_Name("ROLE_HR_MANAGER")).thenReturn(List.of());
        when(userRepository.findByRoles_Name("HR_MANAGER")).thenReturn(List.of());
        when(userRepository.findByRoles_Name("ROLE_HR")).thenReturn(List.of(firstHr, secondHr));

        // Excludes previousApproverId=2L when 3L is available
        assertThat(resolver.resolveHrApprover(applicant, 2L)).contains(secondHr);

        // Strictly rejects same approver as previous stage (separation of duties)
        when(userRepository.findByRoles_Name("ROLE_HR")).thenReturn(List.of(firstHr));
        when(userRepository.findByRoles_Name("HR")).thenReturn(List.of());
        assertThat(resolver.resolveHrApprover(applicant, 2L)).isEmpty();

        // Never returns applicant themselves
        assertThat(resolver.resolveHrApprover(firstHr, 9L)).isEmpty();
    }

    @Test
    void hrApproverFallsBackToFinanceWhenNoHrRoleExistsAndStillEnforcesSeparationOfDuties() {
        User applicant = user(1L, "staff", "R&D", "ROLE_USER");
        User finance = user(5L, "finance", "Finance", "ROLE_FINANCE");
        User hr = user(6L, "hr", "HR", "ROLE_HR");

        when(userRepository.findByRoles_Name("ROLE_HR_MANAGER")).thenReturn(List.of());
        when(userRepository.findByRoles_Name("HR_MANAGER")).thenReturn(List.of());
        when(userRepository.findByRoles_Name("ROLE_HR")).thenReturn(List.of());
        when(userRepository.findByRoles_Name("HR")).thenReturn(List.of());
        when(userRepository.findByRoles_Name("ROLE_FINANCE")).thenReturn(List.of(finance));

        // Falls back to ROLE_FINANCE when no HR role exists
        assertThat(resolver.resolveHrApprover(applicant, 2L)).contains(finance);

        // Strictly rejects same approver as previous stage or applicant
        lenient().when(userRepository.findByRoles_Name("FINANCE")).thenReturn(List.of());
        assertThat(resolver.resolveHrApprover(applicant, 5L)).isEmpty();
        assertThat(resolver.resolveHrApprover(finance, 2L)).isEmpty();

        // Prefers HR when an eligible HR user exists alongside ROLE_FINANCE
        when(userRepository.findByRoles_Name("ROLE_HR")).thenReturn(List.of(hr));
        assertThat(resolver.resolveHrApprover(applicant, 2L)).contains(hr);
    }

    private static User user(Long id, String username, String department, String roleName) {
        Role role = new Role();
        role.setName(roleName);
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setDepartment(department);
        u.setEnabled(1);
        u.setPersonnelStatus(PersonnelStatus.ACTIVE);
        u.setRoles(List.of(role));
        return u;
    }
}

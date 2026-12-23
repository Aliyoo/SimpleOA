package com.example.simpleoa.service;

import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ProjectStatus;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.model.WorkTimeRecord;
import com.example.simpleoa.repository.WorkTimeRecordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WorkTimeServiceTerminalCorrectionTest {

    private final WorkTimeRecordRepository workTimeRecordRepository = mock(WorkTimeRecordRepository.class);
    private final ProjectService projectService = mock(ProjectService.class);
    private final WorkTimeService workTimeService = new WorkTimeService(workTimeRecordRepository);

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(workTimeService, "projectService", projectService);
    }

    @Test
    void singleSubmissionRejectsPresetIdSoCreateCannotOverwriteExistingRecord() {
        Project project = projectWithStatus(ProjectStatus.IN_PROGRESS);
        WorkTimeRecord record = workTimeRecord(project);
        record.setId(99L);

        assertThrows(IllegalArgumentException.class, () -> workTimeService.submitWorkTime(record, ordinaryUser()));

        verify(workTimeRecordRepository, never()).save(any(WorkTimeRecord.class));
    }

    @Test
    void singleSubmissionRejectsMissingDate() {
        WorkTimeRecord record = workTimeRecord(projectWithStatus(ProjectStatus.IN_PROGRESS));
        record.setDate(null);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> workTimeService.submitWorkTime(record, ordinaryUser()));

        assertEquals("工时日期不能为空", error.getMessage());
        verify(workTimeRecordRepository, never()).save(any(WorkTimeRecord.class));
    }

    @Test
    void batchSubmissionRejectsMissingHoursBeforeUpsert() {
        WorkTimeRecord record = workTimeRecord(projectWithStatus(ProjectStatus.IN_PROGRESS));
        record.setHours(null);

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> workTimeService.submitBatchWorkTime(List.of(record), ordinaryUser()));

        assertEquals("工时小时数不能为空", error.getMessage());
        verify(workTimeRecordRepository, never()).saveAll(anyList());
    }

    @Test
    void completedProjectRejectsOrdinaryWorkTimeSubmission() {
        Project project = projectWithStatus(ProjectStatus.COMPLETED);
        WorkTimeRecord record = workTimeRecord(project);
        when(projectService.getProjectById(7L)).thenReturn(project);

        assertThrows(RuntimeException.class, () -> workTimeService.submitWorkTime(record, ordinaryUser()));

        verify(workTimeRecordRepository, never()).save(any(WorkTimeRecord.class));
    }

    @Test
    void closedProjectRejectsOrdinaryBatchSubmission() {
        Project project = projectWithStatus(ProjectStatus.CLOSED);
        WorkTimeRecord record = workTimeRecord(project);
        when(projectService.getProjectById(7L)).thenReturn(project);

        assertThrows(RuntimeException.class,
                () -> workTimeService.submitBatchWorkTime(List.of(record), ordinaryUser()));

        verify(workTimeRecordRepository, never()).saveAll(anyList());
    }

    @Test
    void nonAdminCannotForgeHistoricalCorrection() {
        Project project = projectWithStatus(ProjectStatus.IN_PROGRESS);
        WorkTimeRecord record = workTimeRecord(project);
        record.setHistoricalCorrection(true);
        record.setCorrectionReason("补录上周遗漏工时");
        when(projectService.getProjectById(7L)).thenReturn(project);

        assertThrows(AccessDeniedException.class, () -> workTimeService.submitWorkTime(record, ordinaryUser()));

        verify(workTimeRecordRepository, never()).save(any(WorkTimeRecord.class));
    }

    @Test
    void adminCorrectionRequiresReason() {
        Project project = projectWithStatus(ProjectStatus.COMPLETED);
        WorkTimeRecord record = workTimeRecord(project);
        record.setHistoricalCorrection(true);
        when(projectService.getProjectById(7L)).thenReturn(project);

        assertThrows(IllegalArgumentException.class, () -> workTimeService.submitWorkTime(record, adminUser()));

        verify(workTimeRecordRepository, never()).save(any(WorkTimeRecord.class));
    }

    @Test
    void adminCannotMarkActiveProjectSubmissionAsHistoricalCorrection() {
        Project project = projectWithStatus(ProjectStatus.IN_PROGRESS);
        WorkTimeRecord record = workTimeRecord(project);
        record.setHistoricalCorrection(true);
        record.setCorrectionReason("误用补录标识");
        when(projectService.getProjectById(7L)).thenReturn(project);

        assertThrows(IllegalArgumentException.class, () -> workTimeService.submitWorkTime(record, adminUser()));

        verify(workTimeRecordRepository, never()).save(any(WorkTimeRecord.class));
    }

    @Test
    void adminCanBackfillTerminalProjectWithExplicitReason() {
        Project project = projectWithStatus(ProjectStatus.COMPLETED);
        WorkTimeRecord record = workTimeRecord(project);
        record.setHistoricalCorrection(true);
        record.setCorrectionReason("  项目结项前遗漏工时补录  ");
        when(projectService.getProjectById(7L)).thenReturn(project);
        when(workTimeRecordRepository.save(any(WorkTimeRecord.class))).thenAnswer(invocation -> invocation.getArgument(0));

        WorkTimeRecord saved = workTimeService.submitWorkTime(record, adminUser());

        assertEquals(true, saved.getHistoricalCorrection());
        assertEquals("项目结项前遗漏工时补录", saved.getCorrectionReason());
    }

    @Test
    void batchBackfillPersistsCorrectionMetadataOnNewRecord() {
        Project project = projectWithStatus(ProjectStatus.CLOSED);
        WorkTimeRecord record = workTimeRecord(project);
        record.setHistoricalCorrection(true);
        record.setCorrectionReason("关闭前遗漏工时补录");
        when(projectService.getProjectById(7L)).thenReturn(project);
        when(workTimeRecordRepository.findExistingKeys(anyList())).thenReturn(Collections.emptyList());
        when(workTimeRecordRepository.saveAll(anyList())).thenAnswer(invocation -> new ArrayList<>(invocation.getArgument(0)));

        List<WorkTimeRecord> saved = workTimeService.submitBatchWorkTime(List.of(record), adminUser());

        assertEquals(1, saved.size());
        assertTrue(saved.get(0).getHistoricalCorrection());
        assertEquals("关闭前遗漏工时补录", saved.get(0).getCorrectionReason());
    }

    private Project projectWithStatus(ProjectStatus status) {
        Project project = new Project();
        project.setId(7L);
        project.setName("测试项目");
        project.setStatus(status);
        return project;
    }

    private WorkTimeRecord workTimeRecord(Project project) {
        WorkTimeRecord record = new WorkTimeRecord();
        record.setProject(project);
        record.setUser(ordinaryUser());
        record.setDate(LocalDate.of(2026, 12, 20));
        record.setHours(4.0);
        return record;
    }

    private User ordinaryUser() {
        User user = new User();
        user.setId(11L);
        user.setUsername("employee");
        user.setRoles(List.of());
        return user;
    }

    private User adminUser() {
        User user = new User();
        user.setId(1L);
        user.setUsername("admin");
        Role role = new Role();
        role.setName("ROLE_ADMIN");
        user.setRoles(List.of(role));
        return user;
    }
}

package com.example.simpleoa.service.impl;

import com.example.simpleoa.model.ProjectMemberHistory;
import com.example.simpleoa.repository.ProjectMemberHistoryRepository;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.repository.UserRepository;
import net.jqwik.api.*;
import net.jqwik.api.constraints.LongRange;
import org.mockito.Mockito;

import java.util.Date;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * ProjectMemberHistoryService 属性测试
 * Feature: personnel-management-enhancement
 *
 * Property 6: 项目成员加入记录完整性
 * Property 7: 项目成员移除软删除
 * Validates: Requirements 3.1, 3.2
 */
class ProjectMemberHistoryServicePropertyTest {

    @Property(tries = 100)
    void recordMemberJoinCreatesCompleteRecord(
            @ForAll @LongRange(min = 1, max = 10000) Long projectId,
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        ProjectMemberHistoryRepository historyRepo = Mockito.mock(ProjectMemberHistoryRepository.class);
        ProjectRepository projectRepo = Mockito.mock(ProjectRepository.class);
        UserRepository userRepo = Mockito.mock(UserRepository.class);

        when(projectRepo.existsById(projectId)).thenReturn(true);
        when(userRepo.existsById(userId)).thenReturn(true);
        when(historyRepo.findByProjectIdAndUserIdAndIsCurrent(projectId, userId, true))
                .thenReturn(Optional.empty());
        when(historyRepo.save(any(ProjectMemberHistory.class))).thenAnswer(call -> {
            ProjectMemberHistory h = call.getArgument(0);
            h.setId(100L);
            return h;
        });

        ProjectMemberHistoryServiceImpl service =
                new ProjectMemberHistoryServiceImpl(historyRepo, projectRepo, userRepo);

        ProjectMemberHistory saved = service.recordMemberJoin(projectId, userId, operatorId);

        assertEquals(projectId, saved.getProjectId());
        assertEquals(userId, saved.getUserId());
        assertEquals(operatorId, saved.getOperatorId());
        assertNotNull(saved.getJoinDate());
        assertTrue(Boolean.TRUE.equals(saved.getIsCurrent()));
        verify(historyRepo).save(any(ProjectMemberHistory.class));
    }

    @Property(tries = 100)
    void recordMemberJoinIsIdempotentWhenAlreadyCurrentMember(
            @ForAll @LongRange(min = 1, max = 10000) Long projectId,
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        ProjectMemberHistoryRepository historyRepo = Mockito.mock(ProjectMemberHistoryRepository.class);
        ProjectRepository projectRepo = Mockito.mock(ProjectRepository.class);
        UserRepository userRepo = Mockito.mock(UserRepository.class);

        ProjectMemberHistory existing = new ProjectMemberHistory(projectId, userId, new Date(), operatorId);
        existing.setId(55L);

        when(projectRepo.existsById(projectId)).thenReturn(true);
        when(userRepo.existsById(userId)).thenReturn(true);
        when(historyRepo.findByProjectIdAndUserIdAndIsCurrent(projectId, userId, true))
                .thenReturn(Optional.of(existing));

        ProjectMemberHistoryServiceImpl service =
                new ProjectMemberHistoryServiceImpl(historyRepo, projectRepo, userRepo);

        ProjectMemberHistory result = service.recordMemberJoin(projectId, userId, operatorId);

        assertSame(existing, result);
        verify(historyRepo, never()).save(any());
    }

    @Property(tries = 100)
    void recordMemberLeaveSoftDeletesExistingMember(
            @ForAll @LongRange(min = 1, max = 10000) Long projectId,
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        ProjectMemberHistoryRepository historyRepo = Mockito.mock(ProjectMemberHistoryRepository.class);
        ProjectRepository projectRepo = Mockito.mock(ProjectRepository.class);
        UserRepository userRepo = Mockito.mock(UserRepository.class);

        Date originalJoinDate = new Date(System.currentTimeMillis() - 86_400_000L);
        ProjectMemberHistory current = new ProjectMemberHistory(projectId, userId, originalJoinDate, 1L);
        current.setId(77L);

        when(projectRepo.existsById(projectId)).thenReturn(true);
        when(userRepo.existsById(userId)).thenReturn(true);
        when(historyRepo.findByProjectIdAndUserIdAndIsCurrent(projectId, userId, true))
                .thenReturn(Optional.of(current));
        when(historyRepo.save(any(ProjectMemberHistory.class))).thenAnswer(call -> call.getArgument(0));

        ProjectMemberHistoryServiceImpl service =
                new ProjectMemberHistoryServiceImpl(historyRepo, projectRepo, userRepo);

        ProjectMemberHistory result = service.recordMemberLeave(projectId, userId, operatorId);

        assertFalse(Boolean.TRUE.equals(result.getIsCurrent()));
        assertNotNull(result.getLeaveDate());
        assertEquals(operatorId, result.getOperatorId());
        verify(historyRepo).save(current);
        verify(historyRepo, never()).delete(any());
        verify(historyRepo, never()).deleteById(any());
    }

    @Property(tries = 100)
    void recordMemberLeaveCreatesHistoryWhenLegacyRecordMissing(
            @ForAll @LongRange(min = 1, max = 10000) Long projectId,
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId
    ) {
        ProjectMemberHistoryRepository historyRepo = Mockito.mock(ProjectMemberHistoryRepository.class);
        ProjectRepository projectRepo = Mockito.mock(ProjectRepository.class);
        UserRepository userRepo = Mockito.mock(UserRepository.class);

        when(projectRepo.existsById(projectId)).thenReturn(true);
        when(userRepo.existsById(userId)).thenReturn(true);
        when(historyRepo.findByProjectIdAndUserIdAndIsCurrent(projectId, userId, true))
                .thenReturn(Optional.empty());
        when(historyRepo.save(any(ProjectMemberHistory.class))).thenAnswer(call -> call.getArgument(0));

        ProjectMemberHistoryServiceImpl service =
                new ProjectMemberHistoryServiceImpl(historyRepo, projectRepo, userRepo);

        ProjectMemberHistory result = service.recordMemberLeave(projectId, userId, operatorId);

        assertEquals(projectId, result.getProjectId());
        assertEquals(userId, result.getUserId());
        assertEquals(operatorId, result.getOperatorId());
        assertNotNull(result.getJoinDate());
        assertNotNull(result.getLeaveDate());
        assertFalse(Boolean.TRUE.equals(result.getIsCurrent()));
        verify(historyRepo).save(any(ProjectMemberHistory.class));
    }

    @Property(tries = 50)
    void recordMemberJoinAndLeaveRejectMissingProjectOrUser(
            @ForAll @LongRange(min = 1, max = 10000) Long projectId,
            @ForAll @LongRange(min = 1, max = 10000) Long userId,
            @ForAll @LongRange(min = 1, max = 10000) Long operatorId,
            @ForAll boolean projectMissing
    ) {
        ProjectMemberHistoryRepository historyRepo = Mockito.mock(ProjectMemberHistoryRepository.class);
        ProjectRepository projectRepo = Mockito.mock(ProjectRepository.class);
        UserRepository userRepo = Mockito.mock(UserRepository.class);

        if (projectMissing) {
            when(projectRepo.existsById(projectId)).thenReturn(false);
        } else {
            when(projectRepo.existsById(projectId)).thenReturn(true);
            when(userRepo.existsById(userId)).thenReturn(false);
        }

        ProjectMemberHistoryServiceImpl service =
                new ProjectMemberHistoryServiceImpl(historyRepo, projectRepo, userRepo);

        assertThrows(IllegalArgumentException.class,
                () -> service.recordMemberJoin(projectId, userId, operatorId));
        assertThrows(IllegalArgumentException.class,
                () -> service.recordMemberLeave(projectId, userId, operatorId));
        verifyNoInteractions(historyRepo);
    }
}

package com.example.simpleoa.service.impl;

import com.example.simpleoa.dto.leave.AnnualLeaveCalculation;
import com.example.simpleoa.model.LeaveBalance;
import com.example.simpleoa.model.LeaveType;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.LeaveBalanceCarryoverRepository;
import com.example.simpleoa.repository.LeaveBalanceRepository;
import com.example.simpleoa.repository.LeaveSystemConfigRepository;
import com.example.simpleoa.repository.UserRepository;
import com.example.simpleoa.service.AnnualLeaveRuleService;
import com.example.simpleoa.service.LeaveSystemConfigService;
import com.example.simpleoa.service.SeniorityCalculationService;
import com.example.simpleoa.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LeaveBalanceInitializationServiceTest {
    @Mock private UserService userService;
    @Mock private UserRepository userRepository;
    @Mock private LeaveBalanceRepository leaveBalanceRepository;
    @Mock private LeaveBalanceCarryoverRepository carryoverRepository;
    @Mock private LeaveSystemConfigRepository leaveSystemConfigRepository;
    @Mock private AnnualLeaveRuleService annualLeaveRuleService;
    @Mock private SeniorityCalculationService seniorityCalculationService;
    @Mock private LeaveSystemConfigService configService;

    @InjectMocks private LeaveBalanceInitializationServiceImpl service;

    @Test
    void yearlyInitializationUsesActualOtherEnumName() {
        User user = user(1L);
        when(userService.getUserById(1L)).thenReturn(user);
        when(annualLeaveRuleService.calculateAnnualLeave(1L, 2026)).thenReturn(
                AnnualLeaveCalculation.builder().totalDays(BigDecimal.valueOf(12)).build());
        when(leaveBalanceRepository.findByUserIdAndYearAndLeaveType(any(), any(), any()))
                .thenReturn(Optional.empty());
        when(leaveBalanceRepository.save(any(LeaveBalance.class))).thenAnswer(call -> call.getArgument(0));

        assertTrue(service.initializeUserYearlyBalance(1L, 2026));
        verify(leaveBalanceRepository).findByUserIdAndYearAndLeaveType(1L, 2026, LeaveType.OTHER);
        verify(leaveBalanceRepository, times(8)).save(any(LeaveBalance.class));
    }

    @Test
    void annualRecalculationPreservesUsedDays() {
        LeaveBalance balance = new LeaveBalance();
        balance.setTotalDays(10);
        balance.setUsedDays(3);
        balance.setRemainingDays(7);
        when(annualLeaveRuleService.calculateAnnualLeave(2L, 2026)).thenReturn(
                AnnualLeaveCalculation.builder().totalDays(BigDecimal.valueOf(12)).build());
        when(leaveBalanceRepository.findByUserIdAndYearAndLeaveTypeForUpdate(2L, 2026, LeaveType.ANNUAL_LEAVE))
                .thenReturn(Optional.of(balance));
        when(leaveBalanceRepository.save(any(LeaveBalance.class))).thenAnswer(call -> call.getArgument(0));

        assertTrue(service.recalculateUserAnnualLeaveBalance(2L, 2026));
        assertEquals(12, balance.getTotalDays());
        assertEquals(3, balance.getUsedDays());
        assertEquals(9, balance.getRemainingDays());
        verify(leaveBalanceRepository).save(balance);
    }

    @Test
    void annualRecalculationRejectsFractionalEntitlementWithoutSaving() {
        when(annualLeaveRuleService.calculateAnnualLeave(3L, 2026)).thenReturn(
                AnnualLeaveCalculation.builder().totalDays(new BigDecimal("2.5")).build());

        assertFalse(service.recalculateUserAnnualLeaveBalance(3L, 2026));
        verify(leaveBalanceRepository, never()).save(any(LeaveBalance.class));
    }

    private static User user(Long id) {
        User user = new User();
        user.setId(id);
        user.setUsername("user-" + id);
        user.setEnabled(1);
        return user;
    }
}

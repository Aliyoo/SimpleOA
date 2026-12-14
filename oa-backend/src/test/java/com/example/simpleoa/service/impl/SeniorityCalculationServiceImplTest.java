package com.example.simpleoa.service.impl;

import com.example.simpleoa.dto.leave.SeniorityInfo;
import com.example.simpleoa.model.User;
import com.example.simpleoa.service.UserService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Date;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SeniorityCalculationServiceImplTest {

    @Mock
    private UserService userService;

    @InjectMocks
    private SeniorityCalculationServiceImpl seniorityCalculationService;

    @Test
    void calculateSeniorityAndGetHireDate_shouldHandleJavaSqlDate() {
        User user = new User();
        user.setId(4L);
        user.setUsername("emp1");
        user.setHireDate(Date.valueOf(LocalDate.of(2022, 1, 15)));

        when(userService.getUserById(4L)).thenReturn(user);

        LocalDate hireDate = seniorityCalculationService.getHireDate(4L);
        assertEquals(LocalDate.of(2022, 1, 15), hireDate);

        SeniorityInfo info = seniorityCalculationService.calculateSeniority(4L, LocalDate.of(2026, 1, 1));
        assertNotNull(info);
        assertEquals(LocalDate.of(2026, 1, 1), info.getCalculateDate());
        assertEquals(LocalDate.of(2022, 1, 15), info.getHireDate());
        assertEquals(3, info.getYears());
        assertTrue(info.getSeniorityYears() > 3.0);
    }
}

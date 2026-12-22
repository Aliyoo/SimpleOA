package com.example.simpleoa.controller;

import com.example.simpleoa.dto.PersonnelStatusUpdateDTO;
import com.example.simpleoa.model.PersonnelStatus;
import com.example.simpleoa.model.User;
import com.example.simpleoa.service.PersonnelSelectionService;
import com.example.simpleoa.service.UserService;
import com.example.simpleoa.service.UserStatusAuditService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class UserControllerPersonnelStatusTest {

    @Mock
    private UserService userService;

    @Mock
    private PersonnelSelectionService personnelSelectionService;

    @Mock
    private UserStatusAuditService userStatusAuditService;

    @InjectMocks
    private UserController userController;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void updatePersonnelStatusUsesAuthenticatedOperatorId() {
        User operator = new User();
        operator.setId(42L);
        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(operator, null, List.of());
        SecurityContextHolder.getContext().setAuthentication(authentication);

        PersonnelStatusUpdateDTO updateDTO = new PersonnelStatusUpdateDTO();
        updateDTO.setStatus(PersonnelStatus.RESIGNED);
        updateDTO.setReason("离职流程");
        updateDTO.setResignationReason("主动离职");

        userController.updatePersonnelStatus(7L, updateDTO);

        verify(userService).updatePersonnelStatus(
                eq(7L),
                eq(PersonnelStatus.RESIGNED),
                eq("离职流程"),
                eq("主动离职"),
                isNull(),
                eq(42L)
        );
    }

    @Test
    void updatePersonnelStatusRejectsUnknownOperator() {
        PersonnelStatusUpdateDTO updateDTO = new PersonnelStatusUpdateDTO();
        updateDTO.setStatus(PersonnelStatus.RESIGNED);

        assertThrows(AccessDeniedException.class, () -> userController.updatePersonnelStatus(7L, updateDTO));
    }
}

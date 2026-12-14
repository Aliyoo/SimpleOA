package com.example.simpleoa.controller;

import com.example.simpleoa.common.ApiResponse;
import com.example.simpleoa.model.ReimbursementRequest;
import com.example.simpleoa.model.ReimbursementRequestDTO;
import com.example.simpleoa.model.ReimbursementStatus;
import com.example.simpleoa.model.User;
import com.example.simpleoa.service.ReimbursementService;
import com.example.simpleoa.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReimbursementControllerTest {

    @InjectMocks
    private ReimbursementController reimbursementController;

    @Mock
    private ReimbursementService reimbursementService;

    @Mock
    private UserService userService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void testSubmitReimbursement() {
        User user = new User();
        user.setId(1L);
        ReimbursementRequest submitted = new ReimbursementRequest();
        submitted.setId(1L);
        submitted.setStatus(ReimbursementStatus.PENDING_MANAGER_APPROVAL);

        when(reimbursementService.submitForApproval(1L, 1L)).thenReturn(submitted);

        ResponseEntity<ApiResponse<ReimbursementRequest>> response =
                reimbursementController.submitForApproval(1L, user);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(200, response.getBody().getCode());
        assertEquals(ReimbursementStatus.PENDING_MANAGER_APPROVAL, response.getBody().getData().getStatus());
        verify(reimbursementService).submitForApproval(eq(1L), eq(1L));
    }

    @Test
    void createReimbursementUsesAuthenticatedUserId() {
        User authenticatedUser = new User();
        authenticatedUser.setId(42L);
        ReimbursementRequestDTO dto = new ReimbursementRequestDTO();
        dto.setTitle("差旅报销");
        ReimbursementRequest created = new ReimbursementRequest();
        created.setId(99L);
        created.setTitle("差旅报销");

        when(reimbursementService.validateReimbursementBudget(dto)).thenReturn(true);
        when(reimbursementService.createReimbursement(dto, 42L)).thenReturn(created);

        ResponseEntity<ApiResponse<ReimbursementRequest>> response =
                reimbursementController.createReimbursement(dto, authenticatedUser);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(200, response.getBody().getCode());
        assertEquals(99L, response.getBody().getData().getId());
        verify(reimbursementService).createReimbursement(eq(dto), eq(42L));
    }

    @Test
    void createReimbursementReturnsBadRequestWhenBudgetInvalid() {
        User authenticatedUser = new User();
        authenticatedUser.setId(42L);
        ReimbursementRequestDTO dto = new ReimbursementRequestDTO();
        dto.setTitle("超预算报销");

        when(reimbursementService.validateReimbursementBudget(dto)).thenReturn(false);

        ResponseEntity<ApiResponse<ReimbursementRequest>> response =
                reimbursementController.createReimbursement(dto, authenticatedUser);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("预算不足，无法创建报销申请", response.getBody().getMessage());
        verify(reimbursementService, never()).createReimbursement(any(), any());
    }
}

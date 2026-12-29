package com.example.simpleoa.controller;

import com.example.simpleoa.dto.ContractCollectionReportDTO;
import com.example.simpleoa.dto.PaymentCollectionRequestDTO;
import com.example.simpleoa.dto.PaymentCollectionResponseDTO;
import com.example.simpleoa.dto.PaymentCollectionVoidRequestDTO;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.service.PaymentCollectionService;
import com.example.simpleoa.service.ProjectPermissionEvaluator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentCollectionControllerAuthorizationTest {

    private final PaymentCollectionService collectionService = mock(PaymentCollectionService.class);
    private final PaymentCollectionController controller =
            new PaymentCollectionController(collectionService, new ProjectPermissionEvaluator());

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void financeAndAdminCanCreateUpdateAndVoidCollections() {
        User finance = user(2L, "ROLE_FINANCE");
        User admin = user(1L, "ROLE_ADMIN");
        PaymentCollectionResponseDTO response = new PaymentCollectionResponseDTO();
        response.setId(10L);
        when(collectionService.createContractCollection(any(), any())).thenReturn(response);
        when(collectionService.updateContractCollection(eq(10L), any(), any())).thenReturn(response);
        when(collectionService.voidCollection(eq(10L), any(), any())).thenReturn(response);

        authenticate(finance);
        assertEquals(10L, controller.createCollection(new PaymentCollectionRequestDTO()).getId());
        assertEquals(10L, controller.updateCollection(10L, new PaymentCollectionRequestDTO()).getId());

        authenticate(admin);
        assertEquals(10L, controller.voidCollection(10L, new PaymentCollectionVoidRequestDTO()).getId());
    }

    @Test
    void managerAndEmployeeCannotWriteOrVoidCollections() {
        User manager = user(42L, "ROLE_MANAGER");
        User employee = user(99L, "ROLE_USER");

        authenticate(manager);
        assertThrows(AccessDeniedException.class, () -> controller.createCollection(new PaymentCollectionRequestDTO()));
        assertThrows(AccessDeniedException.class, () -> controller.updateCollection(1L, new PaymentCollectionRequestDTO()));
        assertThrows(AccessDeniedException.class, () -> controller.voidCollection(1L, new PaymentCollectionVoidRequestDTO()));

        authenticate(employee);
        assertThrows(AccessDeniedException.class, () -> controller.createCollection(new PaymentCollectionRequestDTO()));

        verify(collectionService, never()).createContractCollection(any(), any());
        verify(collectionService, never()).updateContractCollection(any(), any(), any());
        verify(collectionService, never()).voidCollection(any(), any(), any());
    }

    @Test
    void deleteCollectionPropagatesIllegalStateException() {
        doThrow(new IllegalStateException("回款记录不允许物理删除，请使用作废功能"))
                .when(collectionService).deleteCollection(1L);

        assertThrows(IllegalStateException.class, () -> controller.deleteCollection(1L));
    }

    @Test
    void reportSummaryAndExportReturnExpectedPayloads() {
        User finance = user(2L, "ROLE_FINANCE");
        ContractCollectionReportDTO report = new ContractCollectionReportDTO();
        report.setContractCount(2);
        byte[] dummyXlsx = new byte[]{1, 2, 3};
        when(collectionService.getContractCollectionReport(any(), any(), any(), eq(finance))).thenReturn(report);
        when(collectionService.exportContractCollectionReportExcel(any(), any(), any(), eq(finance))).thenReturn(dummyXlsx);

        authenticate(finance);
        assertEquals(2, controller.getContractCollectionReport(null, null, null).getContractCount());

        ResponseEntity<byte[]> exported = controller.exportContractCollectionReport(null, null, null);
        assertEquals(200, exported.getStatusCode().value());
        assertEquals(
                MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
                exported.getHeaders().getContentType()
        );
        assertEquals(3, exported.getBody().length);
    }

    private User user(Long id, String roleName) {
        Role role = new Role();
        role.setName(roleName);
        User user = new User();
        user.setId(id);
        user.setRoles(List.of(role));
        return user;
    }

    private void authenticate(User user) {
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}

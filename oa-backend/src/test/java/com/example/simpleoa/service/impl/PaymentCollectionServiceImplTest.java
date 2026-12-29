package com.example.simpleoa.service.impl;

import com.example.simpleoa.dto.PaymentCollectionRequestDTO;
import com.example.simpleoa.dto.PaymentCollectionResponseDTO;
import com.example.simpleoa.dto.PaymentCollectionVoidRequestDTO;
import com.example.simpleoa.model.PaymentCollection;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ProjectContract;
import com.example.simpleoa.model.Role;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.ContractPaymentTermRepository;
import com.example.simpleoa.repository.PaymentCollectionPlanItemRepository;
import com.example.simpleoa.repository.PaymentCollectionPlanRepository;
import com.example.simpleoa.repository.PaymentCollectionRepository;
import com.example.simpleoa.repository.ProjectContractRepository;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.service.ProjectPermissionEvaluator;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentCollectionServiceImplTest {

    private final PaymentCollectionRepository collectionRepository = mock(PaymentCollectionRepository.class);
    private final PaymentCollectionPlanRepository planRepository = mock(PaymentCollectionPlanRepository.class);
    private final PaymentCollectionPlanItemRepository planItemRepository = mock(PaymentCollectionPlanItemRepository.class);
    private final ProjectRepository projectRepository = mock(ProjectRepository.class);
    private final ProjectContractRepository contractRepository = mock(ProjectContractRepository.class);
    private final ContractPaymentTermRepository paymentTermRepository = mock(ContractPaymentTermRepository.class);
    private final PaymentCollectionServiceImpl service = new PaymentCollectionServiceImpl(
            collectionRepository,
            planRepository,
            planItemRepository,
            projectRepository,
            contractRepository,
            paymentTermRepository,
            new ProjectPermissionEvaluator()
    );

    @BeforeEach
    void setupSave() {
        when(collectionRepository.save(any(PaymentCollection.class))).thenAnswer(invocation -> {
            PaymentCollection saved = invocation.getArgument(0);
            if (saved.getId() == null) {
                saved.setId(100L);
            }
            return saved;
        });
    }

    @Test
    void createCollectionRequiresContractAndBelongingToProject() {
        User finance = user(1L, "ROLE_FINANCE", "财务");
        PaymentCollectionRequestDTO missingContract = validRequest(7L, null, 100.0);

        assertThrows(IllegalArgumentException.class, () -> service.createContractCollection(missingContract, finance));

        Project projectA = project(7L, null);
        Project projectB = project(8L, null);
        ProjectContract contractOnB = contract(20L, projectB, 1000.0);
        when(projectRepository.findById(7L)).thenReturn(Optional.of(projectA));
        when(contractRepository.findById(20L)).thenReturn(Optional.of(contractOnB));

        PaymentCollectionRequestDTO wrongProject = validRequest(7L, 20L, 100.0);
        assertThrows(IllegalArgumentException.class, () -> service.createContractCollection(wrongProject, finance));
        verify(collectionRepository, never()).save(any(PaymentCollection.class));
    }

    @Test
    void createCollectionAllowsOverCollectionAndMarksFlag() {
        User finance = user(1L, "ROLE_FINANCE", "财务");
        Project project = project(7L, null);
        ProjectContract contract = contract(20L, project, 1000.0);
        when(projectRepository.findById(7L)).thenReturn(Optional.of(project));
        when(contractRepository.findById(20L)).thenReturn(Optional.of(contract));
        when(collectionRepository.sumActiveAmountsByContractIds(anyCollection()))
                .thenReturn(Collections.singletonList(new Object[]{20L, 1200.0}));

        PaymentCollectionResponseDTO dto = service.createContractCollection(validRequest(7L, 20L, 1200.0), finance);

        assertEquals("RECORDED", dto.getStatus());
        assertTrue(dto.getOverCollected());
        assertEquals(20L, dto.getContractId());
        assertEquals(1L, dto.getRecordedById());
    }

    @Test
    void deleteCollectionIsForbidden() {
        assertThrows(IllegalStateException.class, () -> service.deleteCollection(1L));
        verify(collectionRepository, never()).delete(any(PaymentCollection.class));
        verify(collectionRepository, never()).deleteById(any(Long.class));
    }

    @Test
    void voidCollectionRequiresReasonRecordsAuditAndBlocksRepeatOrEdit() {
        User finance = user(1L, "ROLE_FINANCE", "财务");
        Project project = project(7L, null);
        ProjectContract contract = contract(20L, project, 1000.0);
        PaymentCollection record = new PaymentCollection();
        record.setId(5L);
        record.setProject(project);
        record.setProjectContract(contract);
        record.setAmount(500.0);
        record.setCollectionDate(java.sql.Date.valueOf(LocalDate.of(2026, 6, 1)));
        record.setStatus("RECORDED");
        when(collectionRepository.findById(5L)).thenReturn(Optional.of(record));

        PaymentCollectionVoidRequestDTO blankReason = new PaymentCollectionVoidRequestDTO();
        blankReason.setReason("   ");
        assertThrows(IllegalArgumentException.class, () -> service.voidCollection(5L, blankReason, finance));

        PaymentCollectionVoidRequestDTO validVoid = new PaymentCollectionVoidRequestDTO();
        validVoid.setReason("重复入账");
        PaymentCollectionResponseDTO voided = service.voidCollection(5L, validVoid, finance);

        assertEquals("VOID", voided.getStatus());
        assertTrue(voided.getVoided());
        assertEquals("重复入账", voided.getVoidReason());
        assertEquals(1L, voided.getVoidedById());
        assertNotNull(voided.getVoidTime());

        assertThrows(IllegalStateException.class, () -> service.voidCollection(5L, validVoid, finance));
        assertThrows(IllegalStateException.class,
                () -> service.updateContractCollection(5L, validRequest(7L, 20L, 400.0), finance));
    }

    @Test
    void monthlyDashboardExcludesVoidedRecords() {
        User finance = user(1L, "ROLE_FINANCE", "财务");
        Project project = project(7L, null);
        PaymentCollection active = new PaymentCollection();
        active.setId(1L);
        active.setProject(project);
        active.setAmount(300.0);
        active.setCollectionDate(java.sql.Date.valueOf(LocalDate.of(2026, 6, 10)));
        active.setStatus("RECORDED");

        PaymentCollection voided = new PaymentCollection();
        voided.setId(2L);
        voided.setProject(project);
        voided.setAmount(900.0);
        voided.setCollectionDate(java.sql.Date.valueOf(LocalDate.of(2026, 6, 12)));
        voided.setStatus("VOID");

        when(collectionRepository.findAllByOrderByCollectionDateDescIdDesc()).thenReturn(List.of(active, voided));

        Map<String, Object> dashboard = service.getMonthlyDashboard("2026-06", "2026-06", finance);

        assertEquals(300.0, dashboard.get("totalAmount"));
        assertEquals(1, dashboard.get("collectionCount"));
    }

    @Test
    void managerCannotProbeUnauthorizedCollectionDetail() {
        User manager = user(42L, "ROLE_MANAGER", "经理");
        User otherManager = user(77L, "ROLE_MANAGER", "其他经理");
        Project otherProject = project(9L, otherManager);
        PaymentCollection record = new PaymentCollection();
        record.setId(88L);
        record.setProject(otherProject);
        record.setAmount(100.0);
        record.setStatus("RECORDED");
        when(collectionRepository.findById(88L)).thenReturn(Optional.of(record));

        assertThrows(EntityNotFoundException.class, () -> service.getCollectionDetail(88L, manager));
    }

    private PaymentCollectionRequestDTO validRequest(Long projectId, Long contractId, Double amount) {
        PaymentCollectionRequestDTO dto = new PaymentCollectionRequestDTO();
        dto.setProjectId(projectId);
        dto.setContractId(contractId);
        dto.setAmount(amount);
        dto.setCollectionDate(LocalDate.of(2026, 6, 15));
        dto.setCollectionMethod("bank");
        return dto;
    }

    private User user(Long id, String roleName, String realName) {
        Role role = new Role();
        role.setName(roleName);
        User user = new User();
        user.setId(id);
        user.setRealName(realName);
        user.setRoles(List.of(role));
        return user;
    }

    private Project project(Long id, User manager) {
        Project project = new Project();
        project.setId(id);
        project.setName("项目" + id);
        project.setManager(manager);
        return project;
    }

    private ProjectContract contract(Long id, Project project, Double amount) {
        ProjectContract contract = new ProjectContract();
        contract.setId(id);
        contract.setProject(project);
        contract.setName("合同" + id);
        contract.setClientName("甲方");
        contract.setAmount(amount);
        contract.setStatus("SIGNED");
        return contract;
    }
}

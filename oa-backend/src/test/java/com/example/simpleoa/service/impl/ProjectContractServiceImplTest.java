package com.example.simpleoa.service.impl;

import com.example.simpleoa.dto.ContractPaymentTermDTO;
import com.example.simpleoa.dto.ProjectContractRequestDTO;
import com.example.simpleoa.dto.ProjectContractResponseDTO;
import com.example.simpleoa.model.ContractPaymentTerm;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ProjectContract;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.ProjectContractRepository;
import com.example.simpleoa.repository.ProjectRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ProjectContractServiceImplTest {

    private final ProjectContractRepository contractRepository = mock(ProjectContractRepository.class);
    private final ProjectRepository projectRepository = mock(ProjectRepository.class);
    private final ProjectContractServiceImpl contractService = new ProjectContractServiceImpl(contractRepository, projectRepository);

    @Test
    void createContractValidatesAndCreatesPaymentTerms() {
        Project project = project(7L);
        User creator = new User();
        creator.setId(42L);
        creator.setRealName("Finance User");
        ProjectContractRequestDTO request = validRequest();
        ContractPaymentTermDTO term = new ContractPaymentTermDTO();
        term.setTermName("第一笔款");
        term.setAmount(1000.0);
        term.setCondition("验收后30天");
        term.setPlannedDate(LocalDate.of(2026, 2, 1));
        request.setPaymentTerms(List.of(term));

        when(projectRepository.findById(7L)).thenReturn(Optional.of(project));
        when(contractRepository.save(any(ProjectContract.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ProjectContractResponseDTO response = contractService.createContract(7L, request, creator);

        assertEquals("合同A", response.getName());
        assertEquals("甲方公司", response.getClientName());
        assertEquals("UNSIGNED", response.getStatus());
        assertEquals(1, response.getPaymentTerms().size());
        assertEquals(Integer.valueOf(1), response.getPaymentTerms().get(0).getTermOrder());
        assertEquals("验收后30天", response.getPaymentTerms().get(0).getCondition());
        verify(contractRepository).save(any(ProjectContract.class));
    }

    @Test
    void createContractRejectsMissingProject() {
        when(projectRepository.findById(7L)).thenReturn(Optional.empty());

        assertThrows(EntityNotFoundException.class, () -> contractService.createContract(7L, validRequest(), new User()));

        verifyNoInteractions(contractRepository);
    }

    @Test
    void signedContractRequiresSignDate() {
        ProjectContractRequestDTO request = validRequest();
        request.setStatus("SIGNED");

        when(projectRepository.findById(7L)).thenReturn(Optional.of(project(7L)));

        assertThrows(IllegalArgumentException.class, () -> contractService.createContract(7L, request, new User()));

        verifyNoInteractions(contractRepository);
    }

    @Test
    void unsignedContractRejectsSignDate() {
        ProjectContractRequestDTO request = validRequest();
        request.setSignDate(LocalDate.of(2026, 1, 15));

        when(projectRepository.findById(7L)).thenReturn(Optional.of(project(7L)));

        assertThrows(IllegalArgumentException.class, () -> contractService.createContract(7L, request, new User()));

        verifyNoInteractions(contractRepository);
    }

    @Test
    void createContractRejectsNonPositiveAmount() {
        ProjectContractRequestDTO request = validRequest();
        request.setAmount(0.0);

        when(projectRepository.findById(7L)).thenReturn(Optional.of(project(7L)));

        assertThrows(IllegalArgumentException.class, () -> contractService.createContract(7L, request, new User()));

        verifyNoInteractions(contractRepository);
    }

    @Test
    void createContractRejectsNonFiniteAmount() {
        ProjectContractRequestDTO request = validRequest();
        request.setAmount(Double.NaN);

        when(projectRepository.findById(7L)).thenReturn(Optional.of(project(7L)));

        assertThrows(IllegalArgumentException.class, () -> contractService.createContract(7L, request, new User()));

        verifyNoInteractions(contractRepository);
    }

    @Test
    void createContractRejectsAcceptanceStatusLongerThanDatabaseColumn() {
        ProjectContractRequestDTO request = validRequest();
        request.setInitialAcceptanceStatus("a" + "😀".repeat(50));

        when(projectRepository.findById(7L)).thenReturn(Optional.of(project(7L)));

        assertThrows(IllegalArgumentException.class, () -> contractService.createContract(7L, request, new User()));

        verifyNoInteractions(contractRepository);
    }

    @Test
    void createContractRejectsDuplicateResolvedTermOrder() {
        ProjectContractRequestDTO request = validRequest();
        ContractPaymentTermDTO explicitOrder = term("第一笔款", 2);
        ContractPaymentTermDTO implicitOrder = term("第二笔款", null);
        implicitOrder.setTermOrder(null);
        request.setPaymentTerms(List.of(explicitOrder, implicitOrder));

        when(projectRepository.findById(7L)).thenReturn(Optional.of(project(7L)));

        assertThrows(IllegalArgumentException.class, () -> contractService.createContract(7L, request, new User()));

        verifyNoInteractions(contractRepository);
    }

    @Test
    void createContractRejectsReversedPlannedAcceptanceDates() {
        ProjectContractRequestDTO request = validRequest();
        request.setPlanInitialAcceptanceDate(LocalDate.of(2026, 5, 1));
        request.setPlanFinalAcceptanceDate(LocalDate.of(2026, 4, 1));

        when(projectRepository.findById(7L)).thenReturn(Optional.of(project(7L)));

        assertThrows(IllegalArgumentException.class, () -> contractService.createContract(7L, request, new User()));

        verifyNoInteractions(contractRepository);
    }

    @Test
    void updateContractLeavesTermsUnchangedWhenRequestOmitsThem() {
        ProjectContract existing = existingContract();
        ContractPaymentTerm existingTerm = existing.getPaymentTerms().get(0);
        ProjectContractRequestDTO request = validRequest();
        request.setName("更新后的合同");
        request.setPaymentTerms(null);

        when(contractRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(existing));
        when(contractRepository.save(existing)).thenReturn(existing);

        ProjectContractResponseDTO response = contractService.updateContract(11L, request);

        assertEquals("更新后的合同", response.getName());
        assertSame(existingTerm, existing.getPaymentTerms().get(0));
        assertEquals(1, existing.getPaymentTerms().size());
        verify(contractRepository).findByIdForUpdate(11L);
    }

    @Test
    void updateContractRejectsDuplicatePaymentTermId() {
        ProjectContract existing = existingContract();
        ProjectContractRequestDTO request = validRequest();
        ContractPaymentTermDTO first = term("第一笔款", 1);
        first.setId(21L);
        ContractPaymentTermDTO duplicate = term("重复条件", 2);
        duplicate.setId(21L);
        request.setPaymentTerms(List.of(first, duplicate));

        when(contractRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(existing));

        assertThrows(IllegalArgumentException.class, () -> contractService.updateContract(11L, request));
    }

    @Test
    void updateContractRejectsPaymentTermFromAnotherContract() {
        ProjectContract existing = existingContract();
        ProjectContractRequestDTO request = validRequest();
        ContractPaymentTermDTO foreignTerm = term("外来条件", 1);
        foreignTerm.setId(99L);
        request.setPaymentTerms(List.of(foreignTerm));

        when(contractRepository.findByIdForUpdate(11L)).thenReturn(Optional.of(existing));

        assertThrows(IllegalArgumentException.class, () -> contractService.updateContract(11L, request));
    }

    private ProjectContractRequestDTO validRequest() {
        ProjectContractRequestDTO request = new ProjectContractRequestDTO();
        request.setName("合同A");
        request.setClientName("甲方公司");
        request.setAmount(10000.0);
        request.setStatus("UNSIGNED");
        request.setPaymentTerms(new ArrayList<>());
        return request;
    }

    private ContractPaymentTermDTO term(String name, Integer order) {
        ContractPaymentTermDTO term = new ContractPaymentTermDTO();
        term.setTermName(name);
        term.setAmount(100.0);
        term.setTermOrder(order);
        return term;
    }

    private Project project(Long id) {
        Project project = new Project();
        project.setId(id);
        project.setName("项目A");
        return project;
    }

    private ProjectContract existingContract() {
        ProjectContract contract = new ProjectContract();
        contract.setId(11L);
        contract.setProject(project(7L));
        contract.setPaymentTerms(new ArrayList<>());
        ContractPaymentTerm term = new ContractPaymentTerm();
        term.setId(21L);
        term.setTermName("原付款条件");
        term.setAmount(100.0);
        term.setTermOrder(1);
        contract.addPaymentTerm(term);
        return contract;
    }

    @Test
    void contractResponseIncludesCollectedPendingAndOverCollectedTotals() {
        com.example.simpleoa.repository.PaymentCollectionRepository paymentCollectionRepository =
                mock(com.example.simpleoa.repository.PaymentCollectionRepository.class);
        ProjectContractServiceImpl serviceWithCollections = new ProjectContractServiceImpl(
                contractRepository,
                projectRepository,
                paymentCollectionRepository
        );
        ProjectContract contract = existingContract();
        contract.setAmount(1000.0);
        when(projectRepository.existsById(7L)).thenReturn(true);
        when(contractRepository.findByProjectIdOrderByCreateTimeDescIdDesc(7L)).thenReturn(List.of(contract));
        when(paymentCollectionRepository.sumActiveAmountsByContractIds(List.of(11L)))
                .thenReturn(java.util.Collections.singletonList(new Object[]{11L, 1250.0}));

        List<ProjectContractResponseDTO> responses = serviceWithCollections.getContractsByProject(7L);

        assertEquals(1, responses.size());
        assertEquals(1250.0, responses.get(0).getCollectedAmount());
        assertEquals(-250.0, responses.get(0).getPendingAmount());
        assertEquals(Boolean.TRUE, responses.get(0).getOverCollected());
    }
}

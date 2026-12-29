package com.example.simpleoa.service.impl;

import com.example.simpleoa.dto.ContractPaymentTermDTO;
import com.example.simpleoa.dto.ProjectContractRequestDTO;
import com.example.simpleoa.dto.ProjectContractResponseDTO;
import com.example.simpleoa.model.ContractPaymentTerm;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ProjectContract;
import com.example.simpleoa.model.User;
import com.example.simpleoa.repository.PaymentCollectionRepository;
import com.example.simpleoa.repository.ProjectContractRepository;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.service.ProjectContractService;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ProjectContractServiceImpl implements ProjectContractService {

    private static final Set<String> CONTRACT_STATUSES = Set.of("SIGNED", "UNSIGNED");
    private static final Comparator<ContractPaymentTerm> TERM_ORDERING = Comparator
            .comparing(ContractPaymentTerm::getTermOrder, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(ContractPaymentTerm::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final ProjectContractRepository contractRepository;
    private final ProjectRepository projectRepository;
    private final PaymentCollectionRepository paymentCollectionRepository;

    public ProjectContractServiceImpl(ProjectContractRepository contractRepository,
                                      ProjectRepository projectRepository) {
        this(contractRepository, projectRepository, null);
    }

    @Autowired
    public ProjectContractServiceImpl(ProjectContractRepository contractRepository,
                                      ProjectRepository projectRepository,
                                      PaymentCollectionRepository paymentCollectionRepository) {
        this.contractRepository = contractRepository;
        this.projectRepository = projectRepository;
        this.paymentCollectionRepository = paymentCollectionRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectContractResponseDTO> getContractsByProject(Long projectId) {
        if (!projectRepository.existsById(projectId)) {
            throw new EntityNotFoundException("Project not found");
        }
        List<ProjectContract> contracts = contractRepository.findByProjectIdOrderByCreateTimeDescIdDesc(projectId);
        Map<Long, Double> collectedByContractId = loadCollectedAmounts(contracts);
        return contracts.stream()
                .map(contract -> toResponse(contract, collectedByContractId.getOrDefault(contract.getId(), 0.0)))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ProjectContractResponseDTO getContractById(Long id) {
        return toResponse(getContractEntityById(id));
    }

    private ProjectContract getContractEntityById(Long id) {
        return contractRepository.findById(id)
                .orElseThrow(() -> new EntityNotFoundException("Project contract not found"));
    }

    @Override
    @Transactional
    public ProjectContractResponseDTO createContract(Long projectId, ProjectContractRequestDTO request, User createdBy) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new EntityNotFoundException("Project not found"));

        ProjectContract contract = new ProjectContract();
        contract.setProject(project);
        contract.setCreatedBy(createdBy);
        applyRequest(contract, request);
        applyPaymentTerms(contract, request.getPaymentTerms());

        return toResponse(contractRepository.save(contract));
    }

    @Override
    @Transactional
    public ProjectContractResponseDTO updateContract(Long id, ProjectContractRequestDTO request) {
        ProjectContract contract = contractRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new EntityNotFoundException("Project contract not found"));

        applyRequest(contract, request);
        if (request.getPaymentTerms() != null) {
            applyPaymentTerms(contract, request.getPaymentTerms());
        }

        return toResponse(contractRepository.save(contract));
    }

    private void applyRequest(ProjectContract contract, ProjectContractRequestDTO request) {
        if (request == null) {
            throw new IllegalArgumentException("合同不能为空");
        }

        contract.setName(requireText(request.getName(), "合同名称不能为空", 255));
        contract.setClientName(requireText(request.getClientName(), "合同甲方不能为空", 255));

        if (request.getAmount() == null || !Double.isFinite(request.getAmount()) || request.getAmount() <= 0) {
            throw new IllegalArgumentException("合同金额必须大于0");
        }
        contract.setAmount(request.getAmount());

        String status = normalizeStatus(request.getStatus());
        validateSignDate(status, request.getSignDate());
        validateAcceptanceDates(request);

        contract.setStatus(status);
        contract.setSignDate(request.getSignDate());
        contract.setPlanInitialAcceptanceDate(request.getPlanInitialAcceptanceDate());
        contract.setInitialAcceptanceStatus(optionalText(request.getInitialAcceptanceStatus(), "初验状态", 50));
        contract.setInitialAcceptanceDate(request.getInitialAcceptanceDate());
        contract.setPlanFinalAcceptanceDate(request.getPlanFinalAcceptanceDate());
        contract.setFinalAcceptanceStatus(optionalText(request.getFinalAcceptanceStatus(), "终验状态", 50));
        contract.setFinalAcceptanceDate(request.getFinalAcceptanceDate());
    }

    private String normalizeStatus(String status) {
        String normalized = status == null || status.isBlank()
                ? "UNSIGNED"
                : status.trim().toUpperCase(Locale.ROOT);
        if (!CONTRACT_STATUSES.contains(normalized)) {
            throw new IllegalArgumentException("合同状态必须是 SIGNED 或 UNSIGNED");
        }
        return normalized;
    }

    private void validateSignDate(String status, LocalDate signDate) {
        if ("SIGNED".equals(status) && signDate == null) {
            throw new IllegalArgumentException("已签订合同必须填写签订日期");
        }
        if ("UNSIGNED".equals(status) && signDate != null) {
            throw new IllegalArgumentException("未签订合同不能填写签订日期");
        }
    }

    private void validateAcceptanceDates(ProjectContractRequestDTO request) {
        if (isBefore(request.getPlanFinalAcceptanceDate(), request.getPlanInitialAcceptanceDate())) {
            throw new IllegalArgumentException("计划终验日期不能早于计划初验日期");
        }
        if (isBefore(request.getFinalAcceptanceDate(), request.getInitialAcceptanceDate())) {
            throw new IllegalArgumentException("终验日期不能早于初验日期");
        }
    }

    private boolean isBefore(LocalDate candidate, LocalDate baseline) {
        return candidate != null && baseline != null && candidate.isBefore(baseline);
    }

    private void applyPaymentTerms(ProjectContract contract, List<ContractPaymentTermDTO> termDTOs) {
        if (termDTOs == null) {
            termDTOs = List.of();
        }

        Map<Long, ContractPaymentTerm> existingById = contract.getPaymentTerms().stream()
                .filter(term -> term.getId() != null)
                .collect(Collectors.toMap(ContractPaymentTerm::getId, Function.identity()));

        List<Integer> resolvedOrders = validatePaymentTerms(termDTOs, existingById.keySet());
        Set<ContractPaymentTerm> retainedTerms = Collections.newSetFromMap(new IdentityHashMap<>());

        for (int i = 0; i < termDTOs.size(); i++) {
            ContractPaymentTermDTO termDTO = termDTOs.get(i);
            ContractPaymentTerm term = termDTO.getId() != null
                    ? existingById.get(termDTO.getId())
                    : new ContractPaymentTerm();

            term.setTermName(requireText(termDTO.getTermName(), "付款条件名称不能为空", 255));
            term.setAmount(termDTO.getAmount());
            term.setCondition(trimToNull(termDTO.getCondition()));
            term.setPlannedDate(termDTO.getPlannedDate());
            term.setTermOrder(resolvedOrders.get(i));

            if (term.getId() == null) {
                contract.addPaymentTerm(term);
            }
            retainedTerms.add(term);
        }

        contract.getPaymentTerms().removeIf(existingTerm -> !retainedTerms.contains(existingTerm));
    }

    private List<Integer> validatePaymentTerms(List<ContractPaymentTermDTO> termDTOs, Set<Long> existingIds) {
        List<Integer> resolvedOrders = new ArrayList<>();
        Set<Integer> seenOrders = new HashSet<>();
        Set<Long> seenIds = new HashSet<>();

        for (int i = 0; i < termDTOs.size(); i++) {
            ContractPaymentTermDTO termDTO = termDTOs.get(i);
            if (termDTO == null) {
                throw new IllegalArgumentException("付款条件不能为空");
            }
            requireText(termDTO.getTermName(), "付款条件名称不能为空", 255);
            if (termDTO.getAmount() == null || !Double.isFinite(termDTO.getAmount()) || termDTO.getAmount() <= 0) {
                throw new IllegalArgumentException("付款金额必须大于0");
            }
            if (termDTO.getId() != null && !existingIds.contains(termDTO.getId())) {
                throw new IllegalArgumentException("付款条件不属于该合同");
            }
            if (termDTO.getId() != null && !seenIds.add(termDTO.getId())) {
                throw new IllegalArgumentException("付款条件不能重复");
            }

            int termOrder = termDTO.getTermOrder() != null ? termDTO.getTermOrder() : i + 1;
            if (termOrder <= 0) {
                throw new IllegalArgumentException("付款条件排序号必须大于0");
            }
            if (!seenOrders.add(termOrder)) {
                throw new IllegalArgumentException("付款条件排序号不能重复");
            }
            resolvedOrders.add(termOrder);
        }

        return resolvedOrders;
    }

    private String requireText(String value, String emptyMessage, int maxCodePoints) {
        String trimmed = trimToNull(value);
        if (trimmed == null) {
            throw new IllegalArgumentException(emptyMessage);
        }
        if (trimmed.codePointCount(0, trimmed.length()) > maxCodePoints) {
            throw new IllegalArgumentException(emptyMessage.replace("不能为空", "不能超过" + maxCodePoints + "个字符"));
        }
        return trimmed;
    }

    private String optionalText(String value, String fieldName, int maxCodePoints) {
        String trimmed = trimToNull(value);
        if (trimmed != null && trimmed.codePointCount(0, trimmed.length()) > maxCodePoints) {
            throw new IllegalArgumentException(fieldName + "不能超过" + maxCodePoints + "个字符");
        }
        return trimmed;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private ProjectContractResponseDTO toResponse(ProjectContract contract) {
        Double collected = 0.0;
        if (paymentCollectionRepository != null && contract.getId() != null) {
            Double sum = paymentCollectionRepository.sumActiveAmountByContractId(contract.getId());
            if (sum != null) {
                collected = sum;
            }
        }
        return toResponse(contract, collected);
    }

    private ProjectContractResponseDTO toResponse(ProjectContract contract, double collectedAmount) {
        ProjectContractResponseDTO response = new ProjectContractResponseDTO();
        response.setId(contract.getId());
        if (contract.getProject() != null) {
            response.setProjectId(contract.getProject().getId());
            response.setProjectName(contract.getProject().getName());
        }
        response.setName(contract.getName());
        response.setClientName(contract.getClientName());
        response.setAmount(contract.getAmount());
        response.setStatus(contract.getStatus());
        response.setSignDate(contract.getSignDate());
        response.setPlanInitialAcceptanceDate(contract.getPlanInitialAcceptanceDate());
        response.setInitialAcceptanceStatus(contract.getInitialAcceptanceStatus());
        response.setInitialAcceptanceDate(contract.getInitialAcceptanceDate());
        response.setPlanFinalAcceptanceDate(contract.getPlanFinalAcceptanceDate());
        response.setFinalAcceptanceStatus(contract.getFinalAcceptanceStatus());
        response.setFinalAcceptanceDate(contract.getFinalAcceptanceDate());
        if (contract.getCreatedBy() != null) {
            response.setCreatedById(contract.getCreatedBy().getId());
            response.setCreatedByName(contract.getCreatedBy().getRealName() != null
                    ? contract.getCreatedBy().getRealName()
                    : contract.getCreatedBy().getUsername());
        }
        response.setCreateTime(contract.getCreateTime());
        response.setCollectedAmount(collectedAmount);
        if (contract.getAmount() != null) {
            response.setPendingAmount(contract.getAmount() - collectedAmount);
            response.setOverCollected(collectedAmount > contract.getAmount() + 1e-6);
        } else {
            response.setPendingAmount(null);
            response.setOverCollected(false);
        }
        response.setPaymentTerms(contract.getPaymentTerms().stream()
                .sorted(TERM_ORDERING)
                .map(this::toTermResponse)
                .toList());
        return response;
    }

    private Map<Long, Double> loadCollectedAmounts(List<ProjectContract> contracts) {
        Map<Long, Double> result = new HashMap<>();
        if (paymentCollectionRepository == null || contracts == null || contracts.isEmpty()) {
            return result;
        }
        List<Long> contractIds = contracts.stream()
                .map(ProjectContract::getId)
                .filter(id -> id != null)
                .toList();
        if (contractIds.isEmpty()) {
            return result;
        }
        List<Object[]> rows = paymentCollectionRepository.sumActiveAmountsByContractIds(contractIds);
        if (rows != null) {
            for (Object[] row : rows) {
                if (row != null && row.length >= 2 && row[0] instanceof Number contractId && row[1] instanceof Number amount) {
                    result.put(contractId.longValue(), amount.doubleValue());
                }
            }
        }
        return result;
    }

    private ContractPaymentTermDTO toTermResponse(ContractPaymentTerm term) {
        ContractPaymentTermDTO response = new ContractPaymentTermDTO();
        response.setId(term.getId());
        response.setTermName(term.getTermName());
        response.setAmount(term.getAmount());
        response.setCondition(term.getCondition());
        response.setPlannedDate(term.getPlannedDate());
        response.setTermOrder(term.getTermOrder());
        return response;
    }
}

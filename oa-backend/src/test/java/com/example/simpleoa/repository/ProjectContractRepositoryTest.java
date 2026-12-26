package com.example.simpleoa.repository;

import com.example.simpleoa.model.ContractPaymentTerm;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ProjectContract;
import com.example.simpleoa.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

@DataJpaTest
class ProjectContractRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private ProjectContractRepository contractRepository;

    @Autowired
    private ContractPaymentTermRepository paymentTermRepository;

    @Test
    void persistsContractWithOrderedPaymentTerms() {
        User creator = persistUser();
        Project project = persistProject(creator);
        ProjectContract contract = new ProjectContract();
        contract.setProject(project);
        contract.setName("测试合同");
        contract.setClientName("甲方");
        contract.setAmount(10000.0);
        contract.setStatus("SIGNED");
        contract.setSignDate(LocalDate.of(2026, 1, 15));
        contract.setCreatedBy(creator);

        ContractPaymentTerm term = new ContractPaymentTerm();
        term.setTermName("第一笔款");
        term.setAmount(5000.0);
        term.setCondition("验收后支付");
        term.setPlannedDate(LocalDate.of(2026, 2, 1));
        term.setTermOrder(1);
        contract.addPaymentTerm(term);
        ContractPaymentTerm secondTerm = new ContractPaymentTerm();
        secondTerm.setTermName("第二笔款");
        secondTerm.setAmount(5000.0);
        secondTerm.setTermOrder(2);
        contract.addPaymentTerm(secondTerm);

        ProjectContract saved = contractRepository.save(contract);
        entityManager.flush();
        entityManager.clear();

        ProjectContract found = contractRepository.findById(saved.getId()).orElseThrow();

        assertNotNull(found.getCreateTime());
        assertEquals("测试合同", found.getName());
        assertEquals(project.getId(), found.getProject().getId());
        assertEquals(2, found.getPaymentTerms().size());
        assertEquals("第一笔款", found.getPaymentTerms().get(0).getTermName());
        assertEquals(Integer.valueOf(1), found.getPaymentTerms().get(0).getTermOrder());
        assertNotNull(found.getPaymentTerms().get(0).getPlannedDate());
        assertEquals(1, contractRepository.findByProjectIdOrderByCreateTimeDescIdDesc(project.getId()).size());
        assertEquals(1, contractRepository.countByProjectId(project.getId()));
        assertEquals(saved.getId(), contractRepository.findByIdForUpdate(saved.getId()).orElseThrow().getId());
    }

    @Test
    void removingPaymentTermFromContractDeletesOrphan() {
        Project project = persistProject(persistUser());
        ProjectContract contract = new ProjectContract();
        contract.setProject(project);
        contract.setName("测试合同");
        contract.setClientName("甲方");
        contract.setAmount(10000.0);
        ContractPaymentTerm term = new ContractPaymentTerm();
        term.setTermName("第一笔款");
        term.setAmount(5000.0);
        term.setTermOrder(1);
        contract.addPaymentTerm(term);
        ProjectContract saved = contractRepository.save(contract);
        entityManager.flush();
        entityManager.clear();

        ProjectContract managed = contractRepository.findById(saved.getId()).orElseThrow();
        managed.replacePaymentTerms(List.of());
        entityManager.flush();
        entityManager.clear();

        assertEquals(0, paymentTermRepository.count());
    }

    private User persistUser() {
        User user = new User();
        user.setUsername("contract-test-user");
        user.setRealName("合同测试用户");
        user.setPassword("password");
        user.setEmail("contract-test@example.com");
        user.setRoles(List.of());
        return entityManager.persist(user);
    }

    private Project persistProject(User manager) {
        Project project = new Project();
        project.setName("合同测试项目");
        project.setManager(manager);
        return entityManager.persist(project);
    }
}

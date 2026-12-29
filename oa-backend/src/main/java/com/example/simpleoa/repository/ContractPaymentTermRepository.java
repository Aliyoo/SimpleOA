package com.example.simpleoa.repository;

import com.example.simpleoa.model.ContractPaymentTerm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ContractPaymentTermRepository extends JpaRepository<ContractPaymentTerm, Long> {
    List<ContractPaymentTerm> findByContractIdOrderByTermOrderAscIdAsc(Long contractId);

    @Query("SELECT t FROM ContractPaymentTerm t " +
           "JOIN FETCH t.contract c " +
           "JOIN FETCH c.project p " +
           "WHERE t.plannedDate IS NOT NULL AND UPPER(c.status) = 'SIGNED' " +
           "ORDER BY t.plannedDate ASC, t.termOrder ASC, t.id ASC")
    List<ContractPaymentTerm> findSignedTermsWithPlannedDate();
}

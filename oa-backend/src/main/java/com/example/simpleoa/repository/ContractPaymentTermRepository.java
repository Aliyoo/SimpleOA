package com.example.simpleoa.repository;

import com.example.simpleoa.model.ContractPaymentTerm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ContractPaymentTermRepository extends JpaRepository<ContractPaymentTerm, Long> {
    List<ContractPaymentTerm> findByContractIdOrderByTermOrderAscIdAsc(Long contractId);
}

package com.example.simpleoa.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

class ProjectContractModelTest {

    @Test
    void bidirectionalPaymentTermRelationshipDoesNotOverflowLombokMethods() {
        ProjectContract contract = new ProjectContract();
        contract.setId(1L);
        ContractPaymentTerm term = new ContractPaymentTerm();
        term.setId(2L);
        contract.addPaymentTerm(term);

        assertDoesNotThrow(contract::toString);
        assertDoesNotThrow(contract::hashCode);
        assertDoesNotThrow(term::toString);
        assertDoesNotThrow(term::hashCode);
    }
}

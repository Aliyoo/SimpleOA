package com.example.simpleoa.dto;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ProjectFormalizeRequestDTOTest {

    @Test
    void deserializesDateOnlyValuesSentByFrontend() throws Exception {
        ProjectFormalizeRequestDTO request = new ObjectMapper().readValue(
            "{\"startDate\":\"2026-12-23\",\"endDate\":\"2027-01-31\",\"totalBudget\":120000.5}",
            ProjectFormalizeRequestDTO.class
        );

        assertNotNull(request.getStartDate());
        assertNotNull(request.getEndDate());
        assertEquals(120000.5, request.getTotalBudget());
    }
}

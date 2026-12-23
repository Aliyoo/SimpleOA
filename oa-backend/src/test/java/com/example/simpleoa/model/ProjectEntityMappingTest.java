package com.example.simpleoa.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.Column;
import org.junit.jupiter.api.Test;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectEntityMappingTest {

    @Test
    void projectTypeKeepsExistingCanonicalColumn() throws Exception {
        Column column = Project.class.getDeclaredField("type").getAnnotation(Column.class);

        assertEquals("type", column.name());
    }

    @Test
    void projectFormalAndBudgetFieldsUseV33ColumnNames() throws Exception {
        assertEquals("total_budget", Project.class.getDeclaredField("totalBudget")
                .getAnnotation(Column.class).name());
        assertEquals("is_formal", Project.class.getDeclaredField("isFormal")
                .getAnnotation(Column.class).name());
        assertEquals("change_time", Project.class.getDeclaredField("changeTime")
                .getAnnotation(Column.class).name());
    }

    @Test
    void projectSerializesFormalFlagWithFrontendContractName() throws Exception {
        Project project = new Project();
        project.setIsFormal(true);

        String json = new ObjectMapper().writeValueAsString(project);

        assertTrue(json.contains("\"isFormal\":true"));
    }

    @Test
    void projectAuditTimestampsAreServerAssignedOnCreateAndUpdate() {
        Project project = new Project();
        Date clientSuppliedCreatedAt = new Date(0L);
        project.setCreatedAt(clientSuppliedCreatedAt);

        project.onCreate();

        assertNotNull(project.getCreatedAt());
        assertNotEquals(clientSuppliedCreatedAt, project.getCreatedAt());
        assertNotNull(project.getUpdatedAt());

        Date createdAt = project.getCreatedAt();
        project.onUpdate();

        assertEquals(createdAt, project.getCreatedAt());
        assertTrue(!project.getUpdatedAt().before(createdAt));
    }
}

package com.example.simpleoa.model;

import jakarta.persistence.Column;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProjectEntityMappingTest {

    @Test
    void projectTypeUsesV33CanonicalColumnWhileKeepingApiFieldName() throws Exception {
        Column column = Project.class.getDeclaredField("type").getAnnotation(Column.class);

        assertEquals("project_type", column.name());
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
}

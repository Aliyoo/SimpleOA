package com.example.simpleoa.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaskSerializationTest {

    @Test
    void projectSerializationDoesNotRecursivelyEmbedProjectInsideTasks() throws Exception {
        Project project = new Project();
        project.setId(7L);
        project.setName("测试项目");
        Task task = new Task();
        task.setId(11L);
        task.setName("测试任务");
        task.setProject(project);
        project.getTasks().add(task);

        JsonNode root = new ObjectMapper().valueToTree(project);
        JsonNode serializedTask = root.get("tasks").get(0);

        assertTrue(serializedTask.get("project").has("id"));
        assertFalse(serializedTask.get("project").has("tasks"));
    }
}

package com.example.simpleoa.service;

import com.example.simpleoa.model.Project;
import com.example.simpleoa.repository.ProjectRepository;
import com.example.simpleoa.repository.UserRepository;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class ProjectServiceSecurityTest {

    private final ProjectRepository projectRepository = mock(ProjectRepository.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final WorkTimeService workTimeService = mock(WorkTimeService.class);
    private final ProjectMemberHistoryService memberHistoryService = mock(ProjectMemberHistoryService.class);
    private final ProjectService projectService = new ProjectService(
            projectRepository,
            userRepository,
            workTimeService,
            memberHistoryService
    );

    @Test
    void createProjectRejectsPresetIdSoCreateCannotOverwriteExistingProject() {
        Project project = new Project();
        project.setId(7L);

        assertThrows(IllegalArgumentException.class, () -> projectService.createProject(project));

        verifyNoInteractions(projectRepository);
    }
}

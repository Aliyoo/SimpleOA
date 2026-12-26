package com.example.simpleoa.service;

import com.example.simpleoa.dto.ProjectContractRequestDTO;
import com.example.simpleoa.dto.ProjectContractResponseDTO;
import com.example.simpleoa.model.User;

import java.util.List;

public interface ProjectContractService {
    List<ProjectContractResponseDTO> getContractsByProject(Long projectId);

    ProjectContractResponseDTO getContractById(Long id);

    ProjectContractResponseDTO createContract(Long projectId, ProjectContractRequestDTO request, User createdBy);

    ProjectContractResponseDTO updateContract(Long id, ProjectContractRequestDTO request);
}

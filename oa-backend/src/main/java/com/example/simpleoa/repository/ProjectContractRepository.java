package com.example.simpleoa.repository;

import com.example.simpleoa.model.ProjectContract;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectContractRepository extends JpaRepository<ProjectContract, Long> {
    @EntityGraph(attributePaths = {"project", "paymentTerms", "createdBy"})
    List<ProjectContract> findByProjectIdOrderByCreateTimeDescIdDesc(Long projectId);

    @EntityGraph(attributePaths = {"project", "project.manager", "paymentTerms", "createdBy"})
    Optional<ProjectContract> findById(Long id);
}

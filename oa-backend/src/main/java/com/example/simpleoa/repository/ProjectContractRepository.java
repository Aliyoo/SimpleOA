package com.example.simpleoa.repository;

import com.example.simpleoa.model.ProjectContract;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectContractRepository extends JpaRepository<ProjectContract, Long> {
    @EntityGraph(attributePaths = {"project", "paymentTerms", "createdBy"})
    List<ProjectContract> findByProjectIdOrderByCreateTimeDescIdDesc(Long projectId);

    long countByProjectId(Long projectId);

    @EntityGraph(attributePaths = {"project", "project.manager", "paymentTerms", "createdBy"})
    Optional<ProjectContract> findById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ProjectContract c WHERE c.id = :id")
    Optional<ProjectContract> findByIdForUpdate(@Param("id") Long id);
}

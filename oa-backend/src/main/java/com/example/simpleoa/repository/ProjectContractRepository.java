package com.example.simpleoa.repository;

import com.example.simpleoa.model.ProjectContract;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProjectContractRepository extends JpaRepository<ProjectContract, Long> {
    @EntityGraph(attributePaths = {"project", "paymentTerms", "createdBy"})
    List<ProjectContract> findByProjectIdOrderByCreateTimeDescIdDesc(Long projectId);

    @EntityGraph(attributePaths = {"project", "project.manager"})
    @Query("SELECT c FROM ProjectContract c WHERE UPPER(c.status) = 'SIGNED' ORDER BY c.project.id ASC, c.createTime DESC, c.id DESC")
    List<ProjectContract> findAllSignedWithProjectAndManager();

    @EntityGraph(attributePaths = {"project", "project.manager"})
    @Query("SELECT c FROM ProjectContract c WHERE UPPER(c.status) = 'SIGNED' AND c.project.id IN :projectIds ORDER BY c.project.id ASC, c.createTime DESC, c.id DESC")
    List<ProjectContract> findSignedByProjectIdsWithProjectAndManager(@Param("projectIds") Collection<Long> projectIds);

    long countByProjectId(Long projectId);

    @EntityGraph(attributePaths = {"project", "project.manager", "paymentTerms", "createdBy"})
    Optional<ProjectContract> findById(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM ProjectContract c WHERE c.id = :id")
    Optional<ProjectContract> findByIdForUpdate(@Param("id") Long id);
}

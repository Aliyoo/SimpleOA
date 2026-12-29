package com.example.simpleoa.repository;

import com.example.simpleoa.model.PaymentCollection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.Date;
import java.util.List;

@Repository
public interface PaymentCollectionRepository extends JpaRepository<PaymentCollection, Long> {
    long countByProjectId(Long projectId);
    List<PaymentCollection> findByProjectId(Long projectId);
    List<PaymentCollection> findByStatus(String status);
    List<PaymentCollection> findByCollectionDateBetween(Date startDate, Date endDate);

    List<PaymentCollection> findByProjectContractIdOrderByCollectionDateDescIdDesc(Long contractId);
    List<PaymentCollection> findByProjectIdOrderByCollectionDateDescIdDesc(Long projectId);
    List<PaymentCollection> findByProjectIdInOrderByCollectionDateDescIdDesc(Collection<Long> projectIds);
    List<PaymentCollection> findAllByOrderByCollectionDateDescIdDesc();

    @Query("SELECT pc.projectContract.id, COALESCE(SUM(pc.amount), 0) FROM PaymentCollection pc " +
           "WHERE pc.projectContract.id IN :contractIds " +
           "AND (pc.status IS NULL OR UPPER(pc.status) <> 'VOID') " +
           "GROUP BY pc.projectContract.id")
    List<Object[]> sumActiveAmountsByContractIds(@Param("contractIds") Collection<Long> contractIds);

    @Query("SELECT pc.projectContract.id, COALESCE(SUM(pc.amount), 0) FROM PaymentCollection pc " +
           "WHERE pc.projectContract.id IN :contractIds " +
           "AND (pc.status IS NULL OR UPPER(pc.status) <> 'VOID') " +
           "AND pc.collectionDate BETWEEN :startDate AND :endDate " +
           "GROUP BY pc.projectContract.id")
    List<Object[]> sumActiveAmountsByContractIdsAndDateRange(@Param("contractIds") Collection<Long> contractIds,
                                                             @Param("startDate") Date startDate,
                                                             @Param("endDate") Date endDate);

    @Query("SELECT COALESCE(SUM(pc.amount), 0) FROM PaymentCollection pc " +
           "WHERE pc.projectContract.id = :contractId " +
           "AND (pc.status IS NULL OR UPPER(pc.status) <> 'VOID')")
    Double sumActiveAmountByContractId(@Param("contractId") Long contractId);

    @Query("SELECT SUM(pc.amount) FROM PaymentCollection pc WHERE pc.project.id = ?1")
    Double getTotalCollectionAmountByProject(Long projectId);
    
    @Query("SELECT SUM(pc.amount) FROM PaymentCollection pc WHERE pc.project.id = ?1 AND pc.collectionDate BETWEEN ?2 AND ?3")
    Double getTotalCollectionAmountByProjectAndDateRange(Long projectId, Date startDate, Date endDate);
}

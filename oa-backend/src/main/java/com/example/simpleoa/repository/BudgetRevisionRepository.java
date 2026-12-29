package com.example.simpleoa.repository;

import com.example.simpleoa.model.BudgetRevision;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BudgetRevisionRepository extends JpaRepository<BudgetRevision, Long> {
    @Query("SELECT r FROM BudgetRevision r WHERE r.budget.id = :budgetId ORDER BY r.version DESC, r.id DESC")
    List<BudgetRevision> findByBudgetIdOrderByVersionDescIdDesc(@Param("budgetId") Long budgetId);

    @Modifying
    @Query("DELETE FROM BudgetRevision r WHERE r.budget.id = :budgetId")
    void deleteByBudgetId(@Param("budgetId") Long budgetId);
}

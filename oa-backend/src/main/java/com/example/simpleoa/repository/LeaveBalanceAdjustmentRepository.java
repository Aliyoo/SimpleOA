package com.example.simpleoa.repository;

import com.example.simpleoa.model.LeaveBalanceAdjustment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface LeaveBalanceAdjustmentRepository extends JpaRepository<LeaveBalanceAdjustment, Long> {
    long countByUserIdAndYear(Long userId, Integer year);
}

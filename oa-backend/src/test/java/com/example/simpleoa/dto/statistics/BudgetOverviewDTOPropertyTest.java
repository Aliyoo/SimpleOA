package com.example.simpleoa.dto.statistics;

import com.example.simpleoa.model.Budget;
import com.example.simpleoa.model.ReimbursementRequest;
import com.example.simpleoa.model.ReimbursementStatus;
import com.example.simpleoa.repository.BudgetExpenseRepository;
import com.example.simpleoa.repository.BudgetRepository;
import com.example.simpleoa.repository.ReimbursementRequestRepository;
import com.example.simpleoa.service.impl.BudgetStatisticsServiceImpl;
import net.jqwik.api.*;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * BudgetStatisticsService 汇总统计属性测试
 * Feature: reimbursement-overview-statistics, Property 1: 汇总计算正确性
 * Validates: Requirements 1.1, 3.1
 */
class BudgetOverviewDTOPropertyTest {

    @Property(tries = 100)
    void budgetOverviewCalculationCorrectness(
            @ForAll("budgetDataList") List<BudgetData> budgetInputs
    ) {
        List<Budget> entities = budgetInputs.stream().map(BudgetOverviewDTOPropertyTest::toBudget).collect(Collectors.toList());

        BudgetRepository budgetRepository = Mockito.mock(BudgetRepository.class);
        BudgetExpenseRepository budgetExpenseRepository = Mockito.mock(BudgetExpenseRepository.class);
        ReimbursementRequestRepository reimbursementRequestRepository = Mockito.mock(ReimbursementRequestRepository.class);

        when(budgetRepository.findAll()).thenReturn(entities);
        when(reimbursementRequestRepository.findAll()).thenReturn(Collections.emptyList());

        BudgetStatisticsServiceImpl service = new BudgetStatisticsServiceImpl(
                budgetRepository, budgetExpenseRepository, reimbursementRequestRepository);

        BudgetOverviewDTO overview = service.getBudgetOverview(null, null);

        BigDecimal expectedTotalBudget = entities.stream()
                .map(b -> BigDecimal.valueOf(b.getTotalAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal expectedTotalUsed = entities.stream()
                .map(b -> BigDecimal.valueOf(b.getUsedAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal expectedTotalRemaining = expectedTotalBudget.subtract(expectedTotalUsed);

        int expectedActive = (int) entities.stream().filter(b -> "ACTIVE".equals(b.getStatus())).count();
        int expectedClosed = (int) entities.stream().filter(b -> "CLOSED".equals(b.getStatus())).count();
        int expectedWarning = (int) entities.stream()
                .filter(b -> "ACTIVE".equals(b.getStatus()) && b.getTotalAmount() > 0 &&
                        (b.getUsedAmount() / b.getTotalAmount()) >= 0.8)
                .count();

        assertEquals(0, expectedTotalBudget.compareTo(overview.getTotalBudgetAmount()));
        assertEquals(0, expectedTotalUsed.compareTo(overview.getTotalUsedAmount()));
        assertEquals(0, expectedTotalRemaining.compareTo(overview.getTotalRemainingAmount()));
        assertEquals(0, overview.getTotalBudgetAmount().subtract(overview.getTotalUsedAmount())
                .compareTo(overview.getTotalRemainingAmount()));
        assertEquals(expectedActive, overview.getActiveBudgetCount());
        assertEquals(expectedWarning, overview.getWarningBudgetCount());
        assertEquals(expectedClosed, overview.getClosedBudgetCount());
    }

    @Property(tries = 100)
    void budgetOverviewUsageRateCorrectness(
            @ForAll("budgetDataListWithPositiveTotal") List<BudgetData> budgetInputs
    ) {
        List<Budget> entities = budgetInputs.stream().map(BudgetOverviewDTOPropertyTest::toBudget).collect(Collectors.toList());

        BudgetRepository budgetRepository = Mockito.mock(BudgetRepository.class);
        BudgetExpenseRepository budgetExpenseRepository = Mockito.mock(BudgetExpenseRepository.class);
        ReimbursementRequestRepository reimbursementRequestRepository = Mockito.mock(ReimbursementRequestRepository.class);

        when(budgetRepository.findAll()).thenReturn(entities);
        when(reimbursementRequestRepository.findAll()).thenReturn(Collections.emptyList());

        BudgetStatisticsServiceImpl service = new BudgetStatisticsServiceImpl(
                budgetRepository, budgetExpenseRepository, reimbursementRequestRepository);

        BudgetOverviewDTO overview = service.getBudgetOverview(null, null);

        BigDecimal totalBudget = entities.stream()
                .map(b -> BigDecimal.valueOf(b.getTotalAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalUsed = entities.stream()
                .map(b -> BigDecimal.valueOf(b.getUsedAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        double expectedUsageRate = totalBudget.compareTo(BigDecimal.ZERO) > 0
                ? totalUsed.divide(totalBudget, 4, RoundingMode.HALF_UP)
                        .multiply(BigDecimal.valueOf(100))
                        .doubleValue()
                : 0.0;

        assertNotNull(overview.getOverallUsageRate());
        assertTrue(overview.getOverallUsageRate() >= 0.0);
        assertTrue(overview.getOverallUsageRate() <= 100.0);
        assertEquals(expectedUsageRate, overview.getOverallUsageRate(), 0.01);
    }

    @Property(tries = 100)
    void reimbursementStatCalculationCorrectness(
            @ForAll("reimbursementDataList") List<ReimbursementData> reimbursementInputs
    ) {
        List<ReimbursementRequest> entities = reimbursementInputs.stream()
                .map(BudgetOverviewDTOPropertyTest::toReimbursement)
                .collect(Collectors.toList());

        BudgetRepository budgetRepository = Mockito.mock(BudgetRepository.class);
        BudgetExpenseRepository budgetExpenseRepository = Mockito.mock(BudgetExpenseRepository.class);
        ReimbursementRequestRepository reimbursementRequestRepository = Mockito.mock(ReimbursementRequestRepository.class);

        when(reimbursementRequestRepository.findAll()).thenReturn(entities);

        BudgetStatisticsServiceImpl service = new BudgetStatisticsServiceImpl(
                budgetRepository, budgetExpenseRepository, reimbursementRequestRepository);

        ReimbursementStatDTO stat = service.getReimbursementStatistics(null, null);

        BigDecimal expectedTotalAmount = entities.stream()
                .map(ReimbursementRequest::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int expectedApprovedCount = (int) entities.stream()
                .filter(r -> r.getStatus() == ReimbursementStatus.APPROVED).count();
        int expectedPendingCount = (int) entities.stream()
                .filter(r -> r.getStatus() == ReimbursementStatus.PENDING_MANAGER_APPROVAL ||
                        r.getStatus() == ReimbursementStatus.PENDING_LEADER_APPROVAL ||
                        r.getStatus() == ReimbursementStatus.PENDING_FINANCE_REVIEW).count();
        int expectedRejectedCount = (int) entities.stream()
                .filter(r -> r.getStatus() == ReimbursementStatus.REJECTED).count();
        int expectedDraftCount = (int) entities.stream()
                .filter(r -> r.getStatus() == ReimbursementStatus.DRAFT ||
                        r.getStatus() == ReimbursementStatus.RETURNED).count();

        assertEquals(0, expectedTotalAmount.compareTo(stat.getTotalAmount()));
        assertEquals(entities.size(), stat.getTotalCount());
        assertEquals(expectedApprovedCount, stat.getApprovedCount());
        assertEquals(expectedPendingCount, stat.getPendingCount());
        assertEquals(expectedRejectedCount, stat.getRejectedCount());
        assertEquals(expectedDraftCount, stat.getDraftCount());
        assertEquals(entities.size(), stat.getApprovedCount() + stat.getPendingCount() +
                stat.getRejectedCount() + stat.getDraftCount());
    }

    private static Budget toBudget(BudgetData data) {
        Budget budget = new Budget();
        budget.setTotalAmount(data.totalAmount.doubleValue());
        budget.setUsedAmount(data.usedAmount.doubleValue());
        budget.setStatus(data.status);
        return budget;
    }

    private static ReimbursementRequest toReimbursement(ReimbursementData data) {
        ReimbursementRequest req = new ReimbursementRequest();
        req.setTotalAmount(data.amount);
        req.setStatus(data.status);
        return req;
    }

    @Provide
    Arbitrary<List<BudgetData>> budgetDataList() {
        return budgetData().list().ofMinSize(0).ofMaxSize(20);
    }

    @Provide
    Arbitrary<List<BudgetData>> budgetDataListWithPositiveTotal() {
        return budgetData()
                .filter(b -> b.totalAmount.compareTo(BigDecimal.ZERO) > 0)
                .list()
                .ofMinSize(1)
                .ofMaxSize(20);
    }

    private Arbitrary<BudgetData> budgetData() {
        return Combinators.combine(
                Arbitraries.bigDecimals().between(BigDecimal.ZERO, BigDecimal.valueOf(1000000)).ofScale(2),
                Arbitraries.bigDecimals().between(BigDecimal.ZERO, BigDecimal.valueOf(1000000)).ofScale(2),
                Arbitraries.of("ACTIVE", "CLOSED")
        ).as((totalAmount, usedAmount, status) ->
                new BudgetData(totalAmount, usedAmount.min(totalAmount), status));
    }

    @Provide
    Arbitrary<List<ReimbursementData>> reimbursementDataList() {
        return reimbursementData().list().ofMinSize(0).ofMaxSize(30);
    }

    private Arbitrary<ReimbursementData> reimbursementData() {
        return Combinators.combine(
                Arbitraries.bigDecimals().between(BigDecimal.ZERO, BigDecimal.valueOf(50000)).ofScale(2),
                Arbitraries.of(ReimbursementStatus.values())
        ).as(ReimbursementData::new);
    }

    private static class BudgetData {
        final BigDecimal totalAmount;
        final BigDecimal usedAmount;
        final String status;

        BudgetData(BigDecimal totalAmount, BigDecimal usedAmount, String status) {
            this.totalAmount = totalAmount;
            this.usedAmount = usedAmount;
            this.status = status;
        }
    }

    private static class ReimbursementData {
        final BigDecimal amount;
        final ReimbursementStatus status;

        ReimbursementData(BigDecimal amount, ReimbursementStatus status) {
            this.amount = amount;
            this.status = status;
        }
    }
}

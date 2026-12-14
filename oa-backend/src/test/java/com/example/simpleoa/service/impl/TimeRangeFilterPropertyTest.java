package com.example.simpleoa.service.impl;

import com.example.simpleoa.dto.statistics.BudgetOverviewDTO;
import com.example.simpleoa.dto.statistics.CategoryStatDTO;
import com.example.simpleoa.dto.statistics.ReimbursementStatDTO;
import com.example.simpleoa.model.BudgetExpense;
import com.example.simpleoa.model.ReimbursementRequest;
import com.example.simpleoa.model.ReimbursementStatus;
import com.example.simpleoa.repository.BudgetExpenseRepository;
import com.example.simpleoa.repository.BudgetRepository;
import com.example.simpleoa.repository.ReimbursementRequestRepository;
import net.jqwik.api.*;
import net.jqwik.time.api.DateTimes;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * BudgetStatisticsServiceImpl 时间范围筛选属性测试
 * Feature: reimbursement-overview-statistics, Property 5: 时间范围筛选正确性
 * Validates: Requirements 7.1, 7.2
 */
class TimeRangeFilterPropertyTest {

    @Property(tries = 100)
    void categoryStatisticsIncludesExactAndInRangeExpensesAndExcludesOutside(
            @ForAll("dateRange") DateRange range,
            @ForAll("candidateDates") List<Date> dates
    ) {
        List<BudgetExpense> expenses = dates.stream()
                .map(d -> {
                    BudgetExpense expense = new BudgetExpense();
                    expense.setExpenseDate(d);
                    expense.setExpenseType("差旅费");
                    expense.setAmount(100.0);
                    return expense;
                })
                .collect(Collectors.toList());

        // 确保覆盖边界值 startDate 和 endDate
        BudgetExpense startBoundary = new BudgetExpense();
        startBoundary.setExpenseDate(range.startDate);
        startBoundary.setExpenseType("差旅费");
        startBoundary.setAmount(50.0);
        expenses.add(startBoundary);

        BudgetExpense endBoundary = new BudgetExpense();
        endBoundary.setExpenseDate(range.endDate);
        endBoundary.setExpenseType("差旅费");
        endBoundary.setAmount(25.0);
        expenses.add(endBoundary);

        BudgetRepository budgetRepository = Mockito.mock(BudgetRepository.class);
        BudgetExpenseRepository expenseRepository = Mockito.mock(BudgetExpenseRepository.class);
        ReimbursementRequestRepository reimbursementRepository = Mockito.mock(ReimbursementRequestRepository.class);

        when(expenseRepository.findAll()).thenReturn(expenses);

        BudgetStatisticsServiceImpl service = new BudgetStatisticsServiceImpl(
                budgetRepository, expenseRepository, reimbursementRepository);

        List<CategoryStatDTO> stats = service.getStatisticsByCategory(null, range.startDate, range.endDate);

        List<BudgetExpense> expectedInRange = expenses.stream()
                .filter(e -> !e.getExpenseDate().before(range.startDate) && !e.getExpenseDate().after(range.endDate))
                .collect(Collectors.toList());

        BigDecimal expectedTotal = expectedInRange.stream()
                .map(e -> BigDecimal.valueOf(e.getAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertEquals(1, stats.size());
        assertEquals(expectedInRange.size(), stats.get(0).getCount());
        assertEquals(0, expectedTotal.compareTo(stats.get(0).getTotalAmount()));
    }

    @Property(tries = 100)
    void reimbursementStatisticsFiltersByCreateTimeInclusiveBoundaries(
            @ForAll("dateRange") DateRange range,
            @ForAll("candidateDates") List<Date> dates
    ) {
        List<ReimbursementRequest> requests = dates.stream()
                .map(d -> reimbursementAt(toLocalDateTime(d), BigDecimal.valueOf(200), ReimbursementStatus.APPROVED))
                .collect(Collectors.toList());

        // 边界时间与范围外时间
        requests.add(reimbursementAt(toLocalDateTime(range.startDate), BigDecimal.valueOf(300), ReimbursementStatus.APPROVED));
        requests.add(reimbursementAt(toLocalDateTime(range.endDate), BigDecimal.valueOf(400), ReimbursementStatus.APPROVED));
        requests.add(reimbursementAt(toLocalDateTime(range.startDate).minusMinutes(1), BigDecimal.valueOf(999), ReimbursementStatus.APPROVED));
        requests.add(reimbursementAt(toLocalDateTime(range.endDate).plusMinutes(1), BigDecimal.valueOf(999), ReimbursementStatus.APPROVED));

        BudgetRepository budgetRepository = Mockito.mock(BudgetRepository.class);
        BudgetExpenseRepository expenseRepository = Mockito.mock(BudgetExpenseRepository.class);
        ReimbursementRequestRepository reimbursementRepository = Mockito.mock(ReimbursementRequestRepository.class);

        when(reimbursementRepository.findAll()).thenReturn(requests);

        BudgetStatisticsServiceImpl service = new BudgetStatisticsServiceImpl(
                budgetRepository, expenseRepository, reimbursementRepository);

        ReimbursementStatDTO stat = service.getReimbursementStatistics(range.startDate, range.endDate);

        LocalDateTime startLdt = toLocalDateTime(range.startDate);
        LocalDateTime endLdt = toLocalDateTime(range.endDate);
        List<ReimbursementRequest> expected = requests.stream()
                .filter(r -> !r.getCreateTime().isBefore(startLdt) && !r.getCreateTime().isAfter(endLdt))
                .collect(Collectors.toList());
        BigDecimal expectedTotal = expected.stream()
                .map(ReimbursementRequest::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        assertEquals(expected.size(), stat.getTotalCount());
        assertEquals(0, expectedTotal.compareTo(stat.getTotalAmount()));
    }

    @Property(tries = 100)
    void budgetOverviewDelegatesDateRangeAndExcludesOutOfRangeReimbursements(
            @ForAll("dateRange") DateRange range
    ) {
        ReimbursementRequest inRange = reimbursementAt(
                toLocalDateTime(range.startDate), BigDecimal.valueOf(250), ReimbursementStatus.APPROVED);
        ReimbursementRequest outOfRange = reimbursementAt(
                toLocalDateTime(range.endDate).plusDays(1), BigDecimal.valueOf(1000), ReimbursementStatus.APPROVED);

        BudgetRepository budgetRepository = Mockito.mock(BudgetRepository.class);
        BudgetExpenseRepository expenseRepository = Mockito.mock(BudgetExpenseRepository.class);
        ReimbursementRequestRepository reimbursementRepository = Mockito.mock(ReimbursementRequestRepository.class);

        when(budgetRepository.findByStartDateBetweenOrEndDateBetween(
                range.startDate, range.endDate, range.startDate, range.endDate))
                .thenReturn(Collections.emptyList());
        when(reimbursementRepository.findAll()).thenReturn(List.of(inRange, outOfRange));

        BudgetStatisticsServiceImpl service = new BudgetStatisticsServiceImpl(
                budgetRepository, expenseRepository, reimbursementRepository);

        BudgetOverviewDTO overview = service.getBudgetOverview(range.startDate, range.endDate);

        verify(budgetRepository).findByStartDateBetweenOrEndDateBetween(
                range.startDate, range.endDate, range.startDate, range.endDate);
        assertEquals(0, BigDecimal.valueOf(250).compareTo(overview.getTotalReimbursementAmount()));
    }

    private static ReimbursementRequest reimbursementAt(
            LocalDateTime createTime, BigDecimal amount, ReimbursementStatus status) {
        ReimbursementRequest req = new ReimbursementRequest();
        req.setCreateTime(createTime);
        req.setTotalAmount(amount);
        req.setStatus(status);
        return req;
    }

    private static LocalDateTime toLocalDateTime(Date date) {
        return new java.sql.Timestamp(date.getTime()).toLocalDateTime();
    }

    @Provide
    Arbitrary<DateRange> dateRange() {
        return Combinators.combine(
                minuteDateTime(2020, 2025),
                minuteDateTime(2020, 2025)
        ).as((start, end) -> {
            if (start.isAfter(end)) {
                LocalDateTime temp = start;
                start = end;
                end = temp;
            }
            return new DateRange(toDate(start), toDate(end));
        });
    }

    @Provide
    Arbitrary<List<Date>> candidateDates() {
        return minuteDateTime(2018, 2027)
                .map(TimeRangeFilterPropertyTest::toDate)
                .list()
                .ofMinSize(0)
                .ofMaxSize(30);
    }

    private static Arbitrary<LocalDateTime> minuteDateTime(int minYear, int maxYear) {
        return DateTimes.dateTimes()
                .between(LocalDateTime.of(minYear, 1, 1, 0, 0), LocalDateTime.of(maxYear, 12, 31, 23, 59))
                .map(dt -> dt.withSecond(0).withNano(0));
    }

    private static Date toDate(LocalDateTime ldt) {
        return Date.from(ldt.atZone(ZoneId.systemDefault()).toInstant());
    }

    private static class DateRange {
        final Date startDate;
        final Date endDate;

        DateRange(Date startDate, Date endDate) {
            this.startDate = startDate;
            this.endDate = endDate;
        }
    }
}

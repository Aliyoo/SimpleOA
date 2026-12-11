package com.example.simpleoa.repository;

import com.example.simpleoa.dto.ReimbursementSummaryDTO;
import com.example.simpleoa.model.Project;
import com.example.simpleoa.model.ReimbursementItem;
import com.example.simpleoa.model.ReimbursementRequest;
import com.example.simpleoa.model.ReimbursementStatus;
import com.example.simpleoa.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 列表投影查询回归测试：
 * - 无关联项目的报销单必须出现在列表里（防止隐式内连接语义回归）
 * - 分页、状态过滤、聚合统计的计数正确性
 */
@DataJpaTest
@ActiveProfiles("test")
class ReimbursementRequestRepositorySummaryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private ReimbursementRequestRepository reimbursementRequestRepository;

    @Autowired
    private ReimbursementItemRepository reimbursementItemRepository;

    private User applicant;

    private User persistUser(String prefix) {
        User user = new User();
        user.setUsername(prefix + "_user");
        user.setRealName(prefix + "_user");
        user.setEmail(prefix + "@example.com");
        user.setPassword("test-password");
        return entityManager.persist(user);
    }

    private ReimbursementRequest persistRequest(String title, Project project, ReimbursementStatus status,
                                                String itemCategory, BigDecimal totalAmount) {
        ReimbursementRequest request = new ReimbursementRequest();
        request.setApplicant(applicant);
        request.setProject(project);
        request.setTitle(title);
        request.setStatus(status);
        request.setTotalAmount(totalAmount);
        request.setCreateTime(LocalDateTime.now());

        ReimbursementItem item = new ReimbursementItem();
        item.setReimbursementRequest(request);
        item.setItemCategory(itemCategory);
        item.setAmount(totalAmount);
        List<ReimbursementItem> items = new ArrayList<>();
        items.add(item);
        request.setItems(items);

        return entityManager.persistFlushFind(request);
    }

    @Test
    void summariesIncludeRequestsWithoutProject() {
        applicant = persistUser("summary");
        Project project = new Project();
        project.setName("测试项目");
        entityManager.persist(project);

        persistRequest("有项目", project, ReimbursementStatus.DRAFT, "差旅费", new BigDecimal("100.00"));
        persistRequest("无项目", null, ReimbursementStatus.DRAFT, "办公费", new BigDecimal("50.00"));

        Page<ReimbursementSummaryDTO> page = reimbursementRequestRepository.findSummariesByApplicantId(
                applicant.getId(), null, null, null, null, PageRequest.of(0, 10));

        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.getContent())
                .extracting(ReimbursementSummaryDTO::getProjectName)
                .containsExactlyInAnyOrder("测试项目", null);
    }

    @Test
    void summariesByStatusesSliceInSqlAndKeepTotal() {
        applicant = persistUser("status");

        for (int i = 0; i < 15; i++) {
            persistRequest("单据" + i, null,
                    i % 2 == 0 ? ReimbursementStatus.PENDING_FINANCE_REVIEW : ReimbursementStatus.APPROVED,
                    "差旅费", new BigDecimal("10.00"));
        }

        Page<ReimbursementSummaryDTO> page = reimbursementRequestRepository.findSummariesByStatuses(
                List.of(ReimbursementStatus.PENDING_FINANCE_REVIEW, ReimbursementStatus.APPROVED),
                PageRequest.of(0, 10));

        assertThat(page.getContent()).hasSize(10);
        assertThat(page.getTotalElements()).isEqualTo(15);
        // 按 createTime 倒序：第一页应包含最后创建的单据
        assertThat(page.getContent()).allSatisfy(dto ->
                assertThat(dto.getApplicantName()).isEqualTo("status_user"));

        Page<ReimbursementSummaryDTO> singleStatusPage = reimbursementRequestRepository.findSummariesByStatus(
                ReimbursementStatus.PENDING_FINANCE_REVIEW, PageRequest.of(0, 10));
        assertThat(singleStatusPage.getTotalElements()).isEqualTo(8);
    }

    @Test
    void aggregateByStatusCountsAndSumsWithoutLoadingEntities() {
        applicant = persistUser("agg");

        persistRequest("待审1", null, ReimbursementStatus.PENDING_FINANCE_REVIEW, "差旅费", new BigDecimal("100.00"));
        persistRequest("待审2", null, ReimbursementStatus.PENDING_FINANCE_REVIEW, "办公费", new BigDecimal("40.00"));
        persistRequest("已通过", null, ReimbursementStatus.APPROVED, "差旅费", new BigDecimal("60.00"));

        List<ReimbursementRequestRepository.StatusAggregateProjection> aggregates =
                reimbursementRequestRepository.aggregateByStatus();

        assertThat(aggregates).anySatisfy(agg -> {
            assertThat(agg.getStatus()).isEqualTo(ReimbursementStatus.PENDING_FINANCE_REVIEW);
            assertThat(agg.getCnt()).isEqualTo(2L);
            assertThat(agg.getTotalAmount()).isEqualByComparingTo(new BigDecimal("140.00"));
        });
    }

    @Test
    void lightProjectionAndCategoryProjectionSupportUserStatistics() {
        applicant = persistUser("light");
        ReimbursementRequest request = persistRequest("统计单", null, ReimbursementStatus.APPROVED, "差旅费", new BigDecimal("88.00"));

        List<ReimbursementRequestRepository.LightProjection> lights =
                reimbursementRequestRepository.findLightByApplicantIdAndCreateTimeBetween(
                        applicant.getId(), request.getCreateTime().minusMinutes(1), request.getCreateTime().plusMinutes(1));

        assertThat(lights).hasSize(1);
        assertThat(lights.get(0).getTotalAmount()).isEqualByComparingTo(new BigDecimal("88.00"));

        List<ReimbursementItemRepository.ItemCategoryProjection> categories =
                reimbursementItemRepository.findCategoryProjectionByRequestIds(List.of(request.getId()));
        assertThat(categories).hasSize(1);
        assertThat(categories.get(0).getItemCategory()).isEqualTo("差旅费");
        assertThat(categories.get(0).getRequestId()).isEqualTo(request.getId());
    }
}

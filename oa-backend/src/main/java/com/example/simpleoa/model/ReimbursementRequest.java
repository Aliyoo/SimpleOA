package com.example.simpleoa.model;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonManagedReference;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Data
@NoArgsConstructor
@AllArgsConstructor
// 注意：不要给实体加带 items 集合抓取的 EntityGraph 并配合分页查询使用，
// 否则 Hibernate 会退化为内存分页（HHH000104），全表加载后截取一页。
// 列表查询统一走 ReimbursementSummaryDTO 投影；报表走聚合查询。
// 支撑列表页的复合索引见 sql/reimbursement-indexes.sql（不在实体上声明，
// 因 @Index 的 columnList 需匹配最终物理列名，不同命名策略环境下不通用）。
public class ReimbursementRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "applicant_id", nullable = false)
    private User applicant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = true)
    private Project project;

    @Column(nullable = false)
    private String title; // 报销标题，例如 "2025年6月差旅报销"

    private String destination; // 出差地点（差旅报销时填写）

    @JsonFormat(pattern = "yyyy-MM-dd")
    private java.time.LocalDate tripStart; // 出差开始日期

    @JsonFormat(pattern = "yyyy-MM-dd")
    private java.time.LocalDate tripEnd; // 出差结束日期

    @Column(nullable = false)
    private BigDecimal totalAmount; // 总金额，由所有明细计算得出

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReimbursementStatus status; // 使用枚举表示状态

    private String comment; // 审批意见

    @Column(name = "historical_correction", nullable = false)
    private Boolean historicalCorrection = false;

    @Column(name = "correction_reason", length = 500)
    private String correctionReason;

    @ElementCollection
    @CollectionTable(name = "reimbursement_attachments", joinColumns = @JoinColumn(name = "request_id"))
    @AttributeOverrides({
        @AttributeOverride(name = "url", column = @Column(name = "attachment_path")),
        @AttributeOverride(name = "originalName", column = @Column(name = "original_name"))
    })
    private List<Attachment> attachments; // 凭证文件列表（包含路径和原始文件名）

    @OneToMany(mappedBy = "reimbursementRequest", cascade = CascadeType.ALL, orphanRemoval = true)
    @JsonManagedReference
    private List<ReimbursementItem> items; // 费用明细

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    @PrePersist
    protected void onCreate() {
        createTime = LocalDateTime.now();
        updateTime = LocalDateTime.now();
        if (status == null) {
            status = ReimbursementStatus.DRAFT;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updateTime = LocalDateTime.now();
    }

    // Helper method to calculate total amount from items
    public void calculateTotalAmount() {
        if (this.items == null) {
            this.totalAmount = BigDecimal.ZERO;
            return;
        }
        this.totalAmount = items.stream()
                                .map(ReimbursementItem::getAmount)
                                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
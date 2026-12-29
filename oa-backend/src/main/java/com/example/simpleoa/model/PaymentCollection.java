package com.example.simpleoa.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Entity
@Table(name = "payment_collection")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PaymentCollection {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(nullable = false)
    private Double amount;

    @Column(nullable = false)
    @Temporal(TemporalType.DATE)
    private Date collectionDate;

    @Column
    private String collectionMethod;

    @Column
    private String paymentReference;

    @Column
    private String status;

    @Column(columnDefinition = "TEXT")
    private String remarks;

    // 旧 /api/collections 仍直接序列化实体；合同关联与作废审计待专用 API 暴露，避免被客户端伪造。
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_contract_id")
    private ProjectContract projectContract;

    @ManyToOne
    @JoinColumn(name = "recorded_by")
    private User recordedBy;

    @Column
    @Temporal(TemporalType.TIMESTAMP)
    private Date recordTime;

    @JsonIgnore
    @Column(name = "void_reason", columnDefinition = "TEXT")
    private String voidReason;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "voided_by")
    private User voidedBy;

    @JsonIgnore
    @Column(name = "void_time")
    @Temporal(TemporalType.TIMESTAMP)
    private Date voidTime;

    @JsonIgnore
    @Column(name = "migrated_from_payment_id")
    private Long migratedFromPaymentId;
}

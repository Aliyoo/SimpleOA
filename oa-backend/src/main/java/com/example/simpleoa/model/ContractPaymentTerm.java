package com.example.simpleoa.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDate;

@Entity
@Table(name = "contract_payment_term", indexes = {
    @Index(name = "idx_payment_term_contract", columnList = "contract_id")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ContractPaymentTerm {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "contract_id", nullable = false)
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private ProjectContract contract;

    @Column(name = "term_name", nullable = false)
    private String termName; // 比如 "第一笔款", "第二笔款"

    @Column(nullable = false)
    private Double amount;

    @Column(name = "payment_condition", columnDefinition = "TEXT")
    private String condition;

    @Column(name = "planned_date")
    private LocalDate plannedDate;

    @Column(name = "term_order")
    private Integer termOrder;
}

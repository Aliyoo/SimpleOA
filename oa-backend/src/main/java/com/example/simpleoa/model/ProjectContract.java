package com.example.simpleoa.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Entity
@Table(name = "project_contract", indexes = {
    @Index(name = "idx_project_contract_project", columnList = "project_id")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ProjectContract {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    @Column(nullable = false)
    private String name;

    @Column(name = "client_name", nullable = false)
    private String clientName;

    @Column(nullable = false)
    private Double amount;

    // 已签订, 未签订 等
    @Column(nullable = false, length = 50)
    private String status = "UNSIGNED";

    @Column(name = "sign_date")
    private LocalDate signDate;

    @Column(name = "plan_initial_acceptance_date")
    private LocalDate planInitialAcceptanceDate;

    @Column(name = "initial_acceptance_status", length = 50)
    private String initialAcceptanceStatus;

    @Column(name = "initial_acceptance_date")
    private LocalDate initialAcceptanceDate;

    @Column(name = "plan_final_acceptance_date")
    private LocalDate planFinalAcceptanceDate;

    @Column(name = "final_acceptance_status", length = 50)
    private String finalAcceptanceStatus;

    @Column(name = "final_acceptance_date")
    private LocalDate finalAcceptanceDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "create_time", updatable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date createTime;

    @OneToMany(mappedBy = "contract", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("termOrder ASC, id ASC")
    @EqualsAndHashCode.Exclude
    @ToString.Exclude
    private List<ContractPaymentTerm> paymentTerms = new ArrayList<>();

    public void replacePaymentTerms(List<ContractPaymentTerm> terms) {
        paymentTerms.clear();
        if (terms != null) {
            terms.forEach(this::addPaymentTerm);
        }
    }

    public void addPaymentTerm(ContractPaymentTerm term) {
        if (term == null) {
            return;
        }
        term.setContract(this);
        paymentTerms.add(term);
    }

    @PrePersist
    public void prePersist() {
        if (this.createTime == null) {
            this.createTime = new Date();
        }
    }
}

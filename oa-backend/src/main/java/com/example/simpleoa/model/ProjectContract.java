package com.example.simpleoa.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;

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
    @Column(nullable = false)
    private String status = "UNSIGNED";

    @Column(name = "sign_date")
    @Temporal(TemporalType.DATE)
    private Date signDate;

    @Column(name = "plan_initial_acceptance_date")
    @Temporal(TemporalType.DATE)
    private Date planInitialAcceptanceDate;

    @Column(name = "initial_acceptance_status")
    private String initialAcceptanceStatus;

    @Column(name = "initial_acceptance_date")
    @Temporal(TemporalType.DATE)
    private Date initialAcceptanceDate;

    @Column(name = "plan_final_acceptance_date")
    @Temporal(TemporalType.DATE)
    private Date planFinalAcceptanceDate;

    @Column(name = "final_acceptance_status")
    private String finalAcceptanceStatus;

    @Column(name = "final_acceptance_date")
    @Temporal(TemporalType.DATE)
    private Date finalAcceptanceDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "create_time", updatable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date createTime;

    @PrePersist
    public void prePersist() {
        if (this.createTime == null) {
            this.createTime = new Date();
        }
    }
}

package com.example.simpleoa.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Date;

@Entity
@Table(name = "budget_revision")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BudgetRevision {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "budget_id", nullable = false)
    private Budget budget;

    @Column(nullable = false)
    private Integer version;

    @Column(name = "change_type", nullable = false, length = 30)
    private String changeType; // INITIAL, CHANGE

    @Column(name = "budget_name", nullable = false)
    private String budgetName;

    @Column(name = "total_amount", nullable = false)
    private Double totalAmount;

    @Column(name = "previous_total_amount")
    private Double previousTotalAmount;

    @Column(name = "status_snapshot", length = 50)
    private String statusSnapshot;

    @Column(name = "change_reason", length = 500)
    private String changeReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "submitted_by")
    @JsonIgnoreProperties({"password", "roles", "position", "authorities", "hibernateLazyInitializer", "handler"})
    private User submittedBy;

    @Column(name = "create_time", nullable = false)
    @Temporal(TemporalType.TIMESTAMP)
    private Date createTime;

    @JsonProperty("budgetId")
    public Long getBudgetId() {
        return budget != null ? budget.getId() : null;
    }

    @PrePersist
    protected void onCreate() {
        if (this.createTime == null) {
            this.createTime = new Date();
        }
    }
}

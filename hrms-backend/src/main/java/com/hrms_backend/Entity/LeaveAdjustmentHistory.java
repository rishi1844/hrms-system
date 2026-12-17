package com.hrms_backend.Entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "leave_adjustment_history")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LeaveAdjustmentHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "leave_balance_id",
            nullable = false, updatable = false)
    private LeaveManage leaveManage;

    @Column(nullable = false, updatable = false)
    private Integer previousTotalLeaves;

    @Column(nullable = false, updatable = false)
    private Integer adjustmentDays;

    @Column(nullable = false, updatable = false)
    private Integer newTotalLeaves;

    @Column(nullable = false, length = 500, updatable = false)
    private String reason;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "adjusted_by",
            nullable = false, updatable = false)
    private User adjustedBy;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdDate;
}
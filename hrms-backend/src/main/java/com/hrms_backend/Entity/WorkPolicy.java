package com.hrms_backend.Entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "work_policy")
public class WorkPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "leave_year", nullable = false, unique = true)
    private Integer leaveYear;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
            name = "work_policy_weekly_offs",
            joinColumns = @JoinColumn(name = "work_policy_id"),
            uniqueConstraints = {
                    @UniqueConstraint(
                            name = "uk_work_policy_weekly_off",
                            columnNames = {
                                    "work_policy_id",
                                    "weekly_off_day"
                            }
                    )
            }
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "weekly_off_day", nullable = false)
    private Set<DayOfWeek> weeklyOffDays = new HashSet<>();

    @Column(nullable = false)
    private Boolean excludeHolidays = true;

    @Column(nullable = false)
    private Boolean excludeWeeklyOffs = true;

    @Version
    private Long version;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdDate;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedDate;
}
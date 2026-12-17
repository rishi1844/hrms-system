package com.hrms_backend.Entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class Employee {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(nullable = false, unique = true, length = 20)
    private String employeeCode;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "manager_id")
    private Employee manager;

    @OneToMany(mappedBy = "manager", fetch = FetchType.LAZY)
    private List<Employee> teamMembers = new ArrayList<>();

    @Column(nullable = false, length = 50)
    private String designation;

    @Column(nullable = false)
    private LocalDate joinDate;

    private LocalDate resignationDate;

    private LocalDate lastWorkingDate;

    private LocalDateTime exitedAt;

    @Column(nullable = false, length = 20)
    private String phoneNumber;

    @Column(nullable = false, length = 200)
    private String address;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    public EmploymentStatus employmentStatusOn(LocalDate date) {
        if (exitedAt != null) {
            return EmploymentStatus.EXITED;
        }
        if (lastWorkingDate != null && date.isAfter(lastWorkingDate)) {
            return EmploymentStatus.EXIT_PENDING;
        }
        if (!Boolean.TRUE.equals(user.getEnabled())) {
            return EmploymentStatus.INACTIVE;
        }
        if (date.isBefore(joinDate)) {
            return EmploymentStatus.ONBOARDING;
        }
        if (resignationDate != null && !date.isBefore(resignationDate)) {
            return EmploymentStatus.NOTICE_PERIOD;
        }
        return EmploymentStatus.ACTIVE;
    }

    public boolean includesEmploymentDates(LocalDate start, LocalDate end) {
        return !start.isBefore(joinDate) && (lastWorkingDate == null || !end.isAfter(lastWorkingDate));
    }

    public boolean canGenerateAttendance(LocalDate date) {
        return includesEmploymentDates(date, date) && (Boolean.TRUE.equals(user.getEnabled()) || exitedAt != null);
    }
}

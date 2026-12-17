package com.hrms_backend.Entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "attendance_policies")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AttendancePolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(nullable = false)
    private Integer lateGraceMinutes;

    @Column(nullable = false)
    private Integer minimumFullDayMinutes;

    @Column(nullable = false)
    private Integer minimumHalfDayMinutes;

    @Column(nullable = false)
    private Boolean overtimeAllowed = false;

    @Column(nullable = false)
    private Integer minimumOvertimeMinutes = 0;

    @Column(nullable = false)
    private Boolean active = true;

    @Version
    private Long version;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdDate;

    @UpdateTimestamp
    @Column(nullable = false)
    private LocalDateTime updatedDate;
}
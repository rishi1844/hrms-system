package com.hrms_backend.DTO;

import com.hrms_backend.Entity.HolidayType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class HolidayRes {

    private Long id;
    private String name;
    private String description;
    private HolidayType holidayType;
    private LocalDate holidayDate;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

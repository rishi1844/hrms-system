package com.hrms_backend.DTO;
import com.hrms_backend.Entity.HolidayType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class HolidayReq {

    @NotBlank(message = "Holiday Name is Required!")
    @Size(max = 100, message = "Holiday name can't be more than 100")
    private String name;

    @NotBlank(message = "Description is Required!")
    @Size(max = 500, message = "Description is not more than 500")
    private String description;

    @NotNull(message = "Holiday type is Required!")
    private HolidayType holidayType;

    @NotNull(message = "Holiday date is required!")
    private LocalDate date;
}

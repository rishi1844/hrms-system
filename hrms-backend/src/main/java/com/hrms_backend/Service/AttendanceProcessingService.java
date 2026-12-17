package com.hrms_backend.Service;

import com.hrms_backend.DTO.AttendanceCalculationRes;

import com.hrms_backend.Entity.Attendance;
import com.hrms_backend.Entity.EmployeeShift;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttendanceProcessingService {

    private final EmployeeShiftService employeeShiftService;

    private final AttendanceCalculationService calculationService;

    public AttendanceProcessingService(
            EmployeeShiftService employeeShiftService,
            AttendanceCalculationService calculationService
    ) {

        this.employeeShiftService = employeeShiftService;
        this.calculationService = calculationService;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void processAttendance(Attendance attendance) {

        EmployeeShift employeeShift =
                attendance.getEmployeeShift();

        if (employeeShift == null) {

            employeeShift = employeeShiftService
                    .resolveEmployeeShift(
                            attendance.getEmployee().getId(),
                            attendance.getAttendanceDate()
                    );

            attendance.setEmployeeShift(employeeShift);
        }

        AttendanceCalculationRes calculation =
                calculationService.calculateAttendance(
                        employeeShift,
                        attendance.getAttendanceDate(),
                        attendance.getCheckIn(),
                        attendance.getCheckOut()
                );

        attendance.setWorkingMinutes(
                calculation.getWorkingMinutes()
        );

        attendance.setLateMinutes(
                calculation.getLateMinutes()
        );

        attendance.setEarlyDepartureMinutes(
                calculation.getEarlyDepartureMinutes()
        );

        attendance.setOvertimeMinutes(
                calculation.getOvertimeMinutes()
        );

        attendance.setLateArrival(
                calculation.getLateArrival()
        );

        attendance.setStatus(
                calculation.getStatus()
        );
    }
}
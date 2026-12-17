package com.hrms_backend.DTO;

import com.hrms_backend.Entity.AttendanceDayType;

public record AttendanceOverviewRes(AttendanceDayType dayType, boolean workPolicyConfigured, long eligibleEmployees,
                                    long present, long absent, long late, long onLeave, long currentlyCheckedIn,
                                    long missingCheckOut, long notMarked) {
}

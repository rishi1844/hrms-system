package com.hrms_backend.Service;

import com.hrms_backend.DTO.AttendanceRegularizationReq;
import com.hrms_backend.DTO.AttendanceRegularizationRes;

import com.hrms_backend.Entity.Attendance;
import com.hrms_backend.Entity.AttendanceRegularization;
import com.hrms_backend.Entity.AttendenceStatus;
import com.hrms_backend.Entity.AuditAction;
import com.hrms_backend.Entity.Employee;
import com.hrms_backend.Entity.NotificationType;
import com.hrms_backend.Entity.RegularizationStatus;
import com.hrms_backend.Entity.RegularizationType;
import com.hrms_backend.Entity.Role;
import com.hrms_backend.Entity.User;

import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceConflictException;
import com.hrms_backend.Exception.ResourceNotFoundException;

import com.hrms_backend.Repository.AttendanceRegularizationRepo;
import com.hrms_backend.Repository.AttendenceRepo;
import com.hrms_backend.Repository.EmployeeRepo;
import com.hrms_backend.Repository.UserRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.hrms_backend.DTO.AttendanceDayContext;
import com.hrms_backend.Entity.AttendanceRecordSource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class AttendanceRegularizationService {

    private final AttendanceRegularizationRepo regularizationRepo;
    private final AttendenceRepo attendenceRepo;
    private final EmployeeRepo employeeRepo;
    private final UserRepository userRepo;
    private final AttendanceProcessingService attendanceProcessingService;
    private final AttendanceDayResolverService dayResolver;
    private final NotificationService notifications;
    private final AuditLogService auditLogs;

    private static final ZoneId ZONE_ID = ZoneId.of("Asia/Kolkata");

    public AttendanceRegularizationService(
            AttendanceRegularizationRepo regularizationRepo,
            AttendenceRepo attendenceRepo,
            EmployeeRepo employeeRepo,
            UserRepository userRepo,
            AttendanceProcessingService attendanceProcessingService,
            AttendanceDayResolverService dayResolver,
            NotificationService notifications,
            AuditLogService auditLogs
    ) {

        this.regularizationRepo = regularizationRepo;

        this.attendenceRepo = attendenceRepo;

        this.employeeRepo = employeeRepo;

        this.userRepo = userRepo;

        this.attendanceProcessingService =
                attendanceProcessingService;

        this.dayResolver = dayResolver;
        this.notifications = notifications;
        this.auditLogs = auditLogs;
    }

    // 1. Employee applies for regularization

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AttendanceRegularizationRes applyRegularization(String email, AttendanceRegularizationReq request) {

        validateRequest(request);

        Long employeeId = employeeRepo.findIdByUserEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
        Employee employee = lockEmployee(employeeId);

        if (!Boolean.TRUE.equals(employee.getUser().getEnabled())) {
            throw new ResourceConflictException("Inactive employee cannot apply for regularization");
        }
        validateEmploymentDate(employee, request.getAttendanceDate());

        boolean pendingRequestExists = regularizationRepo.existsByEmployee_IdAndAttendanceDateAndRegularizationStatus(employee.getId(), request.getAttendanceDate(), RegularizationStatus.PENDING);

        if (pendingRequestExists) {
            throw new ResourceConflictException("A pending regularization request already exists for this date");
        }

        Attendance attendance = attendenceRepo.findByEmployee_IdAndAttendanceDate(employee.getId(), request.getAttendanceDate()).orElse(null);

        validateRegularizationType(request, attendance);

        LocalDateTime originalCheckIn = attendance == null ? null : attendance.getCheckIn();

        LocalDateTime originalCheckOut = attendance == null ? null : attendance.getCheckOut();

        LocalDateTime finalCheckIn = request.getReqCheckIn() != null ? request.getReqCheckIn() : originalCheckIn;

        LocalDateTime finalCheckOut = request.getReqCheckOut() != null ? request.getReqCheckOut() : originalCheckOut;

        validateTimings(request.getAttendanceDate(), finalCheckIn, finalCheckOut);

        if (attendance != null && Objects.equals(originalCheckIn, finalCheckIn) && Objects.equals(originalCheckOut, finalCheckOut)) {

            throw new BadRequestException("Requested timings are identical to existing attendance");
        }

        AttendanceDayContext context =
                dayResolver.resolveDay(
                        employee.getId(),
                        request.getAttendanceDate()
                );

        if (Boolean.TRUE.equals(
                context.getChargeableLeaveDay()
        )) {

            throw new ResourceConflictException(
                    "Cannot regularize attendance on an approved leave day"
            );
        }

        AttendanceRegularization regularization = new AttendanceRegularization();

        regularization.setEmployee(employee);

        regularization.setAttendance(attendance);

        regularization.setAttendanceDate(request.getAttendanceDate());

        regularization.setRegularizationType(request.getRegularizationType());

        regularization.setOriginalCheckIn(originalCheckIn);

        regularization.setOriginalCheckOut(originalCheckOut);

        regularization.setOriginalStatus(attendance == null ? null : attendance.getStatus());

        regularization.setReqCheckIn(request.getReqCheckIn());

        regularization.setReqCheckOut(request.getReqCheckOut());

        regularization.setReason(request.getReason().trim());

        regularization.setRegularizationStatus(RegularizationStatus.PENDING);

        AttendanceRegularization saved = regularizationRepo.saveAndFlush(regularization);
        auditLogs.record(AuditAction.ATTENDANCE_REGULARIZATION_SUBMITTED, saved.getId(), employee.getUser().getId());
        return convertToResponse(saved);
    }

    // 2. Employee gets own regularization requests

    public Page<AttendanceRegularizationRes> getMyRequests(String email, Pageable pageable) {

        Employee employee = getLoggedInEmployee(email);

        return regularizationRepo.findByEmployee_Id(employee.getId(), pageable).map(this::convertToResponse);
    }

    Page<AttendanceRegularizationRes> getPendingRequestsForEmployee(Long employeeId, Pageable pageable) {
        return regularizationRepo.findByEmployee_IdAndRegularizationStatus(
                employeeId, RegularizationStatus.PENDING, pageable).map(this::convertToResponse);
    }

    // 3. Employee gets own request by ID

    public AttendanceRegularizationRes getMyRequestById(String email, Long id) {

        Employee employee = getLoggedInEmployee(email);

        AttendanceRegularization regularization = regularizationRepo.findByIdAndEmployee_Id(id, employee.getId()).orElseThrow(() -> new ResourceNotFoundException("Regularization request not found"));

        return convertToResponse(regularization);
    }

    // 4. HR/Admin gets all requests

    public Page<AttendanceRegularizationRes> getAllRequests(Pageable pageable) {

        return regularizationRepo.findAll(pageable).map(this::convertToResponse);
    }

    // 5. HR/Admin gets request by ID

    public AttendanceRegularizationRes getRequestById(Long id) {

        return convertToResponse(getRegularizationById(id));
    }

    // 6. HR/Admin gets pending requests

    public Page<AttendanceRegularizationRes> getPendingRequests(Pageable pageable) {

        return regularizationRepo.findByRegularizationStatus(RegularizationStatus.PENDING, pageable).map(this::convertToResponse);
    }

    // 7. HR/Admin gets employee-specific requests

    public Page<AttendanceRegularizationRes> getEmployeeRequests(Long employeeId, Pageable pageable) {

        if (!employeeRepo.existsById(employeeId)) {
            throw new ResourceNotFoundException("Employee not found with id: " + employeeId);
        }

        return regularizationRepo.findByEmployee_Id(employeeId, pageable).map(this::convertToResponse);
    }

    // 8. Filter requests by status

    public Page<AttendanceRegularizationRes> getRequestsByStatus(RegularizationStatus status, Pageable pageable) {

        if (status == null) {
            throw new BadRequestException("Regularization status is required");
        }

        return regularizationRepo.findByRegularizationStatus(status, pageable).map(this::convertToResponse);
    }

    // 9. Filter requests by date range

    public Page<AttendanceRegularizationRes> getRequestsByDateRange(LocalDate startDate, LocalDate endDate, Pageable pageable) {

        validateDateRange(startDate, endDate);

        return regularizationRepo.findByAttendanceDateBetween(startDate, endDate, pageable).map(this::convertToResponse);
    }

    // 10. Filter requests by status and date range

    public Page<AttendanceRegularizationRes> getRequestsByStatusAndDateRange(RegularizationStatus status, LocalDate startDate, LocalDate endDate, Pageable pageable) {

        validateDateRange(startDate, endDate);

        if (status == null) {
            throw new BadRequestException("Regularization status is required");
        }

        return regularizationRepo.findByRegularizationStatusAndAttendanceDateBetween(status, startDate, endDate, pageable).map(this::convertToResponse);
    }

    // 11. HR/Admin approves regularization

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AttendanceRegularizationRes approveRequest(Long id, String email) {

        User reviewer = getAuthorizedReviewer(email);

        AttendanceRegularization regularization = getRegularizationById(id);

        validatePendingStatus(regularization);

        Employee employee = lockEmployee(regularization.getEmployee().getId());
        validateEmploymentDate(employee, regularization.getAttendanceDate());

        Attendance attendance = attendenceRepo.findByEmployee_IdAndAttendanceDate(employee.getId(), regularization.getAttendanceDate()).orElse(null);

        // Verify attendance has not changed
        // since the request was submitted

        validateOriginalAttendance(regularization, attendance);

        LocalDateTime finalCheckIn = regularization.getReqCheckIn() != null ? regularization.getReqCheckIn() : regularization.getOriginalCheckIn();

        LocalDateTime finalCheckOut = regularization.getReqCheckOut() != null ? regularization.getReqCheckOut() : regularization.getOriginalCheckOut();

        validateTimings(regularization.getAttendanceDate(), finalCheckIn, finalCheckOut);

        // Create attendance if it does not exist

        if (attendance == null) {

            attendance = new Attendance();

            attendance.setEmployee(employee);

            attendance.setAttendanceDate(regularization.getAttendanceDate());
            attendance.setRecordSource(AttendanceRecordSource.REGULARIZATION);

            attendance.setRemarks("Created through attendance regularization");
        }

        // Update attendance timings

        attendance.setCheckIn(finalCheckIn);

        attendance.setCheckOut(finalCheckOut);

        // Temporary status logic until shift policy is implemented

        attendanceProcessingService.processAttendance(
                attendance
        );

        Attendance savedAttendance = attendenceRepo.saveAndFlush(attendance);

        // Update regularization request

        regularization.setAttendance(savedAttendance);

        regularization.setRegularizationStatus(RegularizationStatus.APPROVED);

        regularization.setReviewedBy(reviewer);

        regularization.setReviewedAt(getCurrentDateTime());

        regularization.setRejectionReason(null);

        AttendanceRegularization saved = regularizationRepo.saveAndFlush(regularization);
        notifications.record(employee.getUser(), NotificationType.ATTENDANCE_REGULARIZATION_APPROVED, saved.getId());
        auditLogs.record(AuditAction.ATTENDANCE_REGULARIZATION_APPROVED, saved.getId(), reviewer.getId());
        return convertToResponse(saved);
    }

    // 12. HR/Admin rejects regularization

    @Transactional
    public AttendanceRegularizationRes rejectRequest(Long id, String rejectionReason, String email) {

        User reviewer = getAuthorizedReviewer(email);

        AttendanceRegularization regularization = getRegularizationById(id);

        validatePendingStatus(regularization);

        if (rejectionReason == null || rejectionReason.isBlank()) {

            throw new BadRequestException("Rejection reason is required");
        }

        if (rejectionReason.length() > 500) {
            throw new BadRequestException("Rejection reason cannot exceed 500 characters");
        }

        regularization.setRegularizationStatus(RegularizationStatus.REJECTED);

        regularization.setRejectionReason(rejectionReason.trim());

        regularization.setReviewedBy(reviewer);

        regularization.setReviewedAt(getCurrentDateTime());

        AttendanceRegularization saved = regularizationRepo.saveAndFlush(regularization);
        notifications.record(saved.getEmployee().getUser(), NotificationType.ATTENDANCE_REGULARIZATION_REJECTED, saved.getId());
        auditLogs.record(AuditAction.ATTENDANCE_REGULARIZATION_REJECTED, saved.getId(), reviewer.getId());
        return convertToResponse(saved);
    }

    // 13. Employee cancels own pending request

    @Transactional
    public AttendanceRegularizationRes cancelRequest(String email, Long id) {

        Employee employee = getLoggedInEmployee(email);

        AttendanceRegularization regularization = regularizationRepo.findByIdAndEmployee_Id(id, employee.getId()).orElseThrow(() -> new ResourceNotFoundException("Regularization request not found"));

        validatePendingStatus(regularization);

        regularization.setRegularizationStatus(RegularizationStatus.CANCELLED);

        AttendanceRegularization saved = regularizationRepo.saveAndFlush(regularization);
        auditLogs.record(AuditAction.ATTENDANCE_REGULARIZATION_CANCELLED, saved.getId(), employee.getUser().getId());
        return convertToResponse(saved);
    }

    private void validateEmploymentDate(Employee employee, LocalDate date) {
        if (!employee.includesEmploymentDates(date, date)) {
            throw new ResourceConflictException("Attendance date is outside the employment period");
        }
    }

    // 14. Validate request

    private void validateRequest(AttendanceRegularizationReq request) {

        if (request == null) {
            throw new BadRequestException("Regularization request is required");
        }

        if (request.getAttendanceDate() == null) {
            throw new BadRequestException("Attendance date is required");
        }

        if (request.getAttendanceDate().isAfter(getCurrentDateTime().toLocalDate())) {

            throw new BadRequestException("Attendance date cannot be in the future");
        }

        if (request.getRegularizationType() == null) {
            throw new BadRequestException("Regularization type is required");
        }

        if (request.getReason() == null || request.getReason().isBlank()) {

            throw new BadRequestException("Reason is required");
        }

        if (request.getReason().length() > 500) {
            throw new BadRequestException("Reason cannot exceed 500 characters");
        }
    }

    // 15. Validate regularization type

    private void validateRegularizationType(AttendanceRegularizationReq request, Attendance attendance) {

        RegularizationType type = request.getRegularizationType();

        LocalDateTime reqCheckIn = request.getReqCheckIn();

        LocalDateTime reqCheckOut = request.getReqCheckOut();

        if (type == RegularizationType.MISSING_ATTENDANCE) {

            if (attendance != null) {
                throw new ResourceConflictException("Attendance already exists for this date");
            }

            requireBothTimings(reqCheckIn, reqCheckOut);

            return;
        }

        if (attendance == null) {
            throw new ResourceNotFoundException("Attendance record not found. Use MISSING_ATTENDANCE");
        }

        switch (type) {

            case MISSED_CHECK_IN -> {

                if (attendance.getCheckIn() != null) {
                    throw new ResourceConflictException("Check-in already exists");
                }

                if (attendance.getCheckOut() == null) {
                    throw new BadRequestException("Existing check-out is required");
                }

                requireOnlyCheckIn(reqCheckIn, reqCheckOut);
            }

            case MISSED_CHECK_OUT -> {

                if (attendance.getCheckOut() != null) {
                    throw new ResourceConflictException("Check-out already exists");
                }

                if (attendance.getCheckIn() == null) {
                    throw new BadRequestException("Existing check-in is required");
                }

                requireOnlyCheckOut(reqCheckIn, reqCheckOut);
            }

            case INCORRECT_CHECK_IN -> {

                if (attendance.getCheckIn() == null) {
                    throw new BadRequestException("Check-in does not exist");
                }

                requireOnlyCheckIn(reqCheckIn, reqCheckOut);
            }

            case INCORRECT_CHECK_OUT -> {

                if (attendance.getCheckOut() == null) {
                    throw new BadRequestException("Check-out does not exist");
                }

                requireOnlyCheckOut(reqCheckIn, reqCheckOut);
            }

            case INCORRECT_BOTH -> {

                requireBothTimings(reqCheckIn, reqCheckOut);
            }

            default -> throw new BadRequestException("Invalid regularization type");
        }
    }

    // 16. Validate final attendance timings

    private void validateTimings(LocalDate attendanceDate, LocalDateTime checkIn, LocalDateTime checkOut) {

        if (checkIn == null || checkOut == null) {
            throw new BadRequestException("Both final check-in and check-out are required");
        }

        if (!checkIn.toLocalDate().equals(attendanceDate) || !checkOut.toLocalDate().equals(attendanceDate)) {

            throw new BadRequestException("Check-in and check-out must belong to the attendance date");
        }

        if (!checkOut.isAfter(checkIn)) {
            throw new BadRequestException("Check-out must be after check-in");
        }

        LocalDateTime now = getCurrentDateTime();

        if (checkIn.isAfter(now) || checkOut.isAfter(now)) {

            throw new BadRequestException("Attendance timings cannot be in the future");
        }
    }

    // 17. Validate original attendance snapshot

    private void validateOriginalAttendance(AttendanceRegularization regularization, Attendance attendance) {

        Attendance originalAttendance = regularization.getAttendance();

        if (originalAttendance == null) {

            if (attendance != null) {
                throw new ResourceConflictException("Attendance has been created since the request was submitted");
            }

            return;
        }

        if (attendance == null) {
            throw new ResourceConflictException("Original attendance record no longer exists");
        }

        boolean attendanceChanged = !Objects.equals(originalAttendance.getId(), attendance.getId()) || !Objects.equals(regularization.getOriginalCheckIn(), attendance.getCheckIn()) || !Objects.equals(regularization.getOriginalCheckOut(), attendance.getCheckOut()) || regularization.getOriginalStatus() != attendance.getStatus();

        if (attendanceChanged) {
            throw new ResourceConflictException("Attendance has changed. Reject this request and submit a new one");
        }
    }

    // 18. Require only check-in

    private void requireOnlyCheckIn(LocalDateTime checkIn, LocalDateTime checkOut) {

        if (checkIn == null || checkOut != null) {
            throw new BadRequestException("Only requested check-in is required");
        }
    }

    // 19. Require only check-out

    private void requireOnlyCheckOut(LocalDateTime checkIn, LocalDateTime checkOut) {

        if (checkOut == null || checkIn != null) {
            throw new BadRequestException("Only requested check-out is required");
        }
    }

    // 20. Require both timings

    private void requireBothTimings(LocalDateTime checkIn, LocalDateTime checkOut) {

        if (checkIn == null || checkOut == null) {
            throw new BadRequestException("Requested check-in and check-out are required");
        }
    }

    // 21. Validate pending status

    private void validatePendingStatus(AttendanceRegularization regularization) {

        if (regularization.getRegularizationStatus() != RegularizationStatus.PENDING) {

            throw new ResourceConflictException("Only pending requests can be processed");
        }
    }

    // 22. Validate date range

    private void validateDateRange(LocalDate startDate, LocalDate endDate) {

        if (startDate == null || endDate == null) {
            throw new BadRequestException("Start date and end date are required");
        }

        if (startDate.isAfter(endDate)) {
            throw new BadRequestException("Start date cannot be after end date");
        }
    }

    // 23. Find regularization by ID

    private AttendanceRegularization getRegularizationById(Long id) {

        return regularizationRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Regularization request not found with id: " + id));
    }

    // 24. Get logged-in employee

    private Employee getLoggedInEmployee(String email) {

        return employeeRepo.findByUser_Email(email).orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
    }

    // 25. Lock employee record

    private Employee lockEmployee(Long employeeId) {

        return employeeRepo.findByIdForUpdate(employeeId).orElseThrow(() -> new ResourceNotFoundException("Employee profile not found"));
    }

    // 26. Get authorized HR/Admin reviewer

    private User getAuthorizedReviewer(String email) {

        User user = userRepo.findByEmail(email).orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));

        if (!Boolean.TRUE.equals(user.getEnabled()) || (user.getRole() != Role.HR && user.getRole() != Role.ADMIN)) {

            throw new AccessDeniedException("Only active HR or Admin users can review requests");
        }

        return user;
    }

    // 27. Current date and time

    private LocalDateTime getCurrentDateTime() {

        return LocalDateTime.now(ZONE_ID);
    }

    // 28. Convert entity to response DTO

    private AttendanceRegularizationRes convertToResponse(AttendanceRegularization regularization) {

        AttendanceRegularizationRes response = new AttendanceRegularizationRes();

        response.setId(regularization.getId());

        response.setEmployeeId(regularization.getEmployee().getId());

        response.setEmployeeName(regularization.getEmployee().getUser().getName());

        if (regularization.getAttendance() != null) {

            response.setAttendanceId(regularization.getAttendance().getId());
        }

        response.setAttendanceDate(regularization.getAttendanceDate());

        response.setRegularizationType(regularization.getRegularizationType());

        response.setOriginalCheckIn(regularization.getOriginalCheckIn());

        response.setOriginalCheckOut(regularization.getOriginalCheckOut());

        response.setOriginalStatus(regularization.getOriginalStatus());

        response.setReqCheckIn(regularization.getReqCheckIn());

        response.setReqCheckOut(regularization.getReqCheckOut());

        response.setReason(regularization.getReason());

        response.setRegularizationStatus(regularization.getRegularizationStatus());

        if (regularization.getReviewedBy() != null) {

            response.setReviewedById(regularization.getReviewedBy().getId());

            response.setReviewedByName(regularization.getReviewedBy().getName());
        }

        response.setReviewedAt(regularization.getReviewedAt());

        response.setRejectionReason(regularization.getRejectionReason());

        response.setCreatedDate(regularization.getCreatedDate());

        response.setUpdatedDate(regularization.getUpdatedDate());

        return response;
    }
}

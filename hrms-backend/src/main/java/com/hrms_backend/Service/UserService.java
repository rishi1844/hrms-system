package com.hrms_backend.Service;
import com.hrms_backend.Entity.ApprovalStatus;
import com.hrms_backend.Entity.AuditAction;
import com.hrms_backend.Entity.NotificationType;
import com.hrms_backend.Entity.Role;
import com.hrms_backend.Entity.User;
import com.hrms_backend.Repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notifications;
    private final AuditLogService auditLogs;

    public UserService(
            UserRepository userRepo,
            PasswordEncoder passwordEncoder,
            NotificationService notifications,
            AuditLogService auditLogs) {
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
        this.notifications = notifications;
        this.auditLogs = auditLogs;
    }

    public User createUser(String name, String email, String rawPassword) {

        if (userRepo.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already registered");
        }

        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(rawPassword));
        user.setRole(Role.EMPLOYEE);
        user.setApprovalStatus(ApprovalStatus.PENDING);

        return userRepo.save(user);
    }

    public User getUserByEmail(String email){
        return userRepo.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    public List<User> getPendingUsers(){

        return userRepo.findByApprovalStatus(ApprovalStatus.PENDING);
    }

    @Transactional
    public User updateApprovalStatus(Long userId, ApprovalStatus approvalStatus, String actorEmail){
        User user = userRepo.findByIdForApproval(userId).orElseThrow(() -> new IllegalArgumentException("User not found"));

        if(user.getApprovalStatus() != ApprovalStatus.PENDING){
            throw new IllegalArgumentException("User is not approved");
        }

        NotificationType type = switch (approvalStatus) {
            case APPROVED -> NotificationType.USER_APPROVED;
            case REJECTED -> NotificationType.USER_REJECTED;
            case PENDING -> throw new IllegalArgumentException("Decision must be APPROVED or REJECTED");
        };
        user.setApprovalStatus(approvalStatus);
        notifications.record(user, type, user.getId());
        auditLogs.recordForEmail(approvalStatus == ApprovalStatus.APPROVED ? AuditAction.USER_APPROVED
                : AuditAction.USER_REJECTED, userId, actorEmail);
        return user;
    }
}

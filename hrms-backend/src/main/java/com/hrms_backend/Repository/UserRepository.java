
package com.hrms_backend.Repository;

import com.hrms_backend.Entity.ApprovalStatus;
import com.hrms_backend.Entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmail(String email);

    Optional<User> findByEmail(String email);

    List<User> findByApprovalStatus(ApprovalStatus approvalStatus);

    long countByApprovalStatus(ApprovalStatus approvalStatus);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForApproval(Long id);

    @Query("""
            select u.id from Employee e join e.user u
            where u.enabled = true and u.approvalStatus = :approvalStatus
              and e.exitedAt is null
              and e.joinDate <= :date and (e.lastWorkingDate is null or e.lastWorkingDate >= :date)
              and not exists (
                  select n.id from InAppNotification n where n.recipient = u and n.eventKey = :eventKey
              )
            """)
    List<Long> findHolidayReminderRecipients(LocalDate date, ApprovalStatus approvalStatus, String eventKey);
}

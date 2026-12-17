package com.hrms_backend.Controller;

import com.hrms_backend.DTO.LeaveReq;
import com.hrms_backend.DTO.LeaveRes;
import com.hrms_backend.Service.LeaveService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/leaves")
public class LeaveController {

    private final LeaveService leaveService;

    public LeaveController(LeaveService leaveService) {
        this.leaveService = leaveService;
    }

    @PostMapping("/apply")
    public ResponseEntity<LeaveRes> createLeave(@AuthenticationPrincipal UserDetails user, @Valid @RequestBody LeaveReq req){
        String email = user.getUsername();
        return ResponseEntity.status(HttpStatus.CREATED).body(leaveService.applyLeave(email, req));
    }

    @GetMapping("/my")
    public ResponseEntity<Page<LeaveRes>> getMyLeaves(@AuthenticationPrincipal UserDetails user, Pageable pageable){
        String email = user.getUsername();
        return ResponseEntity.ok(leaveService.getMyLeaves(email, pageable));
    }

    @PatchMapping("/{leaveId}/cancel")
    public ResponseEntity<LeaveRes> cancelLeave(
            @PathVariable Long leaveId,
            Authentication authentication
    ) {

        return ResponseEntity.ok(
                leaveService.cancelLeave(
                        authentication.getName(),
                        leaveId
                )
        );
    }

}

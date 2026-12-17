package com.hrms_backend.Controller;

import com.hrms_backend.DTO.UserResponse;
import com.hrms_backend.Entity.ApprovalStatus;
import com.hrms_backend.Entity.User;
import com.hrms_backend.Service.UserService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("hr/approval")
public class HRApprovalController {

    private final UserService userService;

    public HRApprovalController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/pending")
    public ResponseEntity<List<UserResponse>> getPendingUsers(){
        List<UserResponse> response = userService.getPendingUsers()
                .stream()
                .map(this::convertToResponse)
                .toList();
        return ResponseEntity.ok(response);
    }

    @PatchMapping("/{userId}/approve")
    public ResponseEntity<UserResponse> approveUser(@PathVariable Long userId, Principal principal){
        User user = userService.updateApprovalStatus(userId, ApprovalStatus.APPROVED, principal.getName());

        return ResponseEntity.ok(convertToResponse(user));
    }

    @PatchMapping("/{userId}/reject")
    public ResponseEntity<UserResponse> rejectUser(@PathVariable Long userId, Principal principal){
        User user = userService.updateApprovalStatus(userId, ApprovalStatus.REJECTED, principal.getName());

        return ResponseEntity.ok(convertToResponse(user));
    }

    private UserResponse convertToResponse(User user){
        UserResponse userResponse = new UserResponse();

        userResponse.setId(user.getId());
        userResponse.setName(user.getName());
        userResponse.setEmail(user.getEmail());
        userResponse.setRole(user.getRole().name());
        userResponse.setEnabled(user.getEnabled());
        userResponse.setApprovalStatus(user.getApprovalStatus().name());

        return userResponse;
    }
}

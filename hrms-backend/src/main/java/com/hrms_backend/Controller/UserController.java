package com.hrms_backend.Controller;

import com.hrms_backend.DTO.RegisterReq;
import com.hrms_backend.DTO.UserResponse;
import com.hrms_backend.Entity.User;
import com.hrms_backend.Service.UserService;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService service){
        this.userService = service;
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getMe(Authentication authentication){
        User user = userService.getUserByEmail(authentication.getName());

        UserResponse userResponse = new UserResponse();
        userResponse.setId(user.getId());
        userResponse.setEmail(user.getEmail());
        userResponse.setName(user.getName());
        userResponse.setRole(user.getRole().name());
        userResponse.setEnabled(user.getEnabled());
        userResponse.setApprovalStatus(user.getApprovalStatus().name());

        return ResponseEntity.ok(userResponse);
    }

    @PostMapping("/register")
    @SecurityRequirements
    public ResponseEntity<UserResponse> createUser(@Valid @RequestBody RegisterReq registerReq){
        User user = userService.createUser(
                registerReq.getName(),
                registerReq.getEmail(),
                registerReq.getPassword()
        );

        UserResponse response = new UserResponse();
        response.setId(user.getId());
        response.setName(user.getName());
        response.setEmail(user.getEmail());
        response.setRole(user.getRole().name());
        response.setApprovalStatus(user.getApprovalStatus().name());
        response.setEnabled(user.getEnabled());

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}

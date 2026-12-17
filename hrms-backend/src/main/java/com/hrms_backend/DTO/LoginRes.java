package com.hrms_backend.DTO;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

@Getter
@AllArgsConstructor
public class LoginRes {
    private Long userId;
    private String jwtToken;
    private String tokenType;
    private String email;
    private String name;
    private String role;
}

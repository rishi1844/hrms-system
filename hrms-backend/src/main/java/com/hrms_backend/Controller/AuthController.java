package com.hrms_backend.Controller;
import com.hrms_backend.DTO.LoginReq;
import com.hrms_backend.DTO.LoginRes;
import com.hrms_backend.Service.AuthService;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    @SecurityRequirements
    public ResponseEntity<LoginRes> login(@Valid @RequestBody LoginReq loginReq){
            LoginRes loginRes = authService.login(loginReq);

            return ResponseEntity.ok(loginRes);
    }
}

package com.onetrip.controller;

import com.onetrip.dto.RegisterRequest;
import com.onetrip.dto.LoginRequest;
import com.onetrip.dto.LoginResponse;
import com.onetrip.config.JwtService;
import java.time.Duration;
import com.onetrip.model.User;
import com.onetrip.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtService jwtService;

    public AuthController(AuthService authService, JwtService jwtService) {
        this.authService = authService;
        this.jwtService = jwtService;
    }

    @GetMapping("/verify")
    public ResponseEntity<Map<String, String>> verifyEmail(
            @RequestParam(required = false) String token) {
        authService.verifyEmail(token);
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .header("Referrer-Policy", "no-referrer")
                .body(Map.of("message", "Your email is verified. You can now log in."));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request) {
        User user = authService.authenticate(request);
        var jwt = jwtService.issue(user.getId());
        long expiresIn = Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()).toSeconds();
        var body = new LoginResponse(jwt.getTokenValue(), "Bearer", expiresIn,
                jwt.getExpiresAt(), new LoginResponse.UserDetails(
                user.getId(), user.getEmail(), user.getDisplayName(), true), request.inviteToken());
        return ResponseEntity.ok()
                .header("Cache-Control", "no-store")
                .header("Pragma", "no-cache")
                .header("X-Token-Expires-At", jwt.getExpiresAt().toString())
                .header("X-Token-Expires-In", Long.toString(expiresIn))
                .body(body);
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, String>> register(
            @Valid @RequestBody RegisterRequest request) {

        User user = authService.register(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(Map.of(
                        "message", "Account created. Email verification is required.",
                        "userId", user.getId().toString(),
                        "status", user.getStatus().name()
                ));
    }
}

package com.opspilot.auth;

import com.opspilot.security.AuthenticatedUser;
import com.opspilot.security.SecurityUtils;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/auth/register")
    public ResponseEntity<AuthDtos.AuthResponse> register(@Valid @RequestBody AuthDtos.RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/auth/login")
    public ResponseEntity<?> login(@Valid @RequestBody AuthDtos.LoginRequest request) {
        try {
            return ResponseEntity.ok(authService.login(request));
        } catch (BadCredentialsException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "UNAUTHORIZED", "message", ex.getMessage()));
        }
    }

    @GetMapping("/auth/me")
    public AuthDtos.UserSummary me() {
        AuthenticatedUser u = SecurityUtils.currentUser();
        return new AuthDtos.UserSummary(u.getUserId(), u.getName(), u.getEmail(), u.getRole(), u.getOrganizationId(), null);
    }

    @GetMapping("/team/members")
    @PreAuthorize("hasAnyRole('ADMIN', 'ENGINEER', 'VIEWER')")
    public List<AuthDtos.UserSummary> listTeam() {
        return authService.listTeamMembers(SecurityUtils.currentUser().getOrganizationId());
    }

    @PostMapping("/team/members")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AuthDtos.UserSummary> addTeamMember(
            @Valid @RequestBody AuthDtos.InviteMemberRequest request) {
        AuthenticatedUser actor = SecurityUtils.currentUser();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(authService.addTeamMember(actor.getOrganizationId(), actor.getUserId(), request));
    }
}

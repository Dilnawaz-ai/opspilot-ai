package com.opspilot.auth;

import com.opspilot.audit.AuditService;
import com.opspilot.common.BusinessConflictException;
import com.opspilot.organization.*;
import com.opspilot.security.AuthenticatedUser;
import com.opspilot.security.JwtService;
import com.opspilot.user.User;
import com.opspilot.user.UserRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final OrganizationRepository organizationRepository;
    private final OrganizationMemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;

    public AuthService(
            UserRepository userRepository,
            OrganizationRepository organizationRepository,
            OrganizationMemberRepository memberRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuditService auditService) {
        this.userRepository = userRepository;
        this.organizationRepository = organizationRepository;
        this.memberRepository = memberRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
    }

    @Transactional
    public AuthDtos.AuthResponse register(AuthDtos.RegisterRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.email())) {
            throw new BusinessConflictException("An account with this email already exists");
        }

        Instant now = Instant.now();
        String slug = toSlug(request.organizationName());
        if (organizationRepository.findBySlug(slug).isPresent()) {
            throw new BusinessConflictException(
                    "Organization '" + request.organizationName().trim() + "' already exists. Contact an organization admin to be added.");
        }
        Organization org = organizationRepository.save(
                new Organization(UUID.randomUUID(), request.organizationName().trim(), slug, now));

        User user = userRepository.save(new User(
                UUID.randomUUID(),
                request.name().trim(),
                request.email().trim().toLowerCase(Locale.ROOT),
                passwordEncoder.encode(request.password()),
                now
        ));

        Role role = request.role() != null ? request.role() : Role.ADMIN;
        memberRepository.save(new OrganizationMember(
                UUID.randomUUID(), org.getId(), user.getId(), role, now
        ));

        auditService.record(org.getId(), user.getId(), "USER_REGISTERED", "USER", user.getId().toString(),
                "Registered user with role " + role);

        AuthenticatedUser principal = new AuthenticatedUser(
                user.getId(), org.getId(), user.getEmail(), user.getName(), role, user.getPasswordHash());
        String token = jwtService.generateToken(principal);

        return new AuthDtos.AuthResponse(
                token,
                new AuthDtos.UserSummary(user.getId(), user.getName(), user.getEmail(), role, org.getId(), org.getName())
        );
    }

    @Transactional
    public AuthDtos.UserSummary addTeamMember(
            UUID organizationId, UUID actorUserId, AuthDtos.InviteMemberRequest request) {
        if (userRepository.existsByEmailIgnoreCase(request.email().trim())) {
            throw new BusinessConflictException("An account with this email already exists");
        }
        Organization org = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new IllegalStateException("Organization not found"));

        Instant now = Instant.now();
        User user = userRepository.save(new User(
                UUID.randomUUID(),
                request.name().trim(),
                request.email().trim().toLowerCase(Locale.ROOT),
                passwordEncoder.encode(request.password()),
                now
        ));
        Role role = request.role() != null ? request.role() : Role.ENGINEER;
        memberRepository.save(new OrganizationMember(
                UUID.randomUUID(), organizationId, user.getId(), role, now
        ));

        auditService.record(organizationId, actorUserId, "MEMBER_ADDED", "USER", user.getId().toString(),
                "Added " + user.getEmail() + " with role " + role);

        return new AuthDtos.UserSummary(user.getId(), user.getName(), user.getEmail(), role, org.getId(), org.getName());
    }

    @Transactional(readOnly = true)
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid email or password");
        }

        OrganizationMember membership = memberRepository.findFirstByUserId(user.getId())
                .orElseThrow(() -> new IllegalStateException("User does not belong to any organization"));
        Organization org = organizationRepository.findById(membership.getOrganizationId())
                .orElseThrow(() -> new IllegalStateException("Organization not found"));

        AuthenticatedUser principal = new AuthenticatedUser(
                user.getId(), org.getId(), user.getEmail(), user.getName(), membership.getRole(), user.getPasswordHash());
        String token = jwtService.generateToken(principal);

        return new AuthDtos.AuthResponse(
                token,
                new AuthDtos.UserSummary(user.getId(), user.getName(), user.getEmail(), membership.getRole(), org.getId(), org.getName())
        );
    }

    @Transactional(readOnly = true)
    public List<AuthDtos.UserSummary> listTeamMembers(UUID organizationId) {
        Organization org = organizationRepository.findById(organizationId).orElse(null);
        String orgName = org != null ? org.getName() : "OpsPilot";
        return memberRepository.findByOrganizationId(organizationId).stream()
                .map(m -> {
                    User u = userRepository.findById(m.getUserId()).orElse(null);
                    if (u == null) return null;
                    return new AuthDtos.UserSummary(u.getId(), u.getName(), u.getEmail(), m.getRole(), organizationId, orgName);
                })
                .filter(java.util.Objects::nonNull)
                .toList();
    }

    private String toSlug(String name) {
        String base = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        return base.isBlank() ? "org-" + UUID.randomUUID().toString().substring(0, 8) : base;
    }
}

package com.planogram.planogrambackend.auth.service;

import com.planogram.planogrambackend.auth.dto.request.CreateUserRequest;
import com.planogram.planogrambackend.auth.dto.request.UpdateUserRequest;
import com.planogram.planogrambackend.auth.dto.response.UserResponse;
import com.planogram.planogrambackend.auth.dto.request.UserStatusRequest;
import com.planogram.planogrambackend.auth.dto.request.UpdateProfileRequest;
import com.planogram.planogrambackend.auth.dto.request.ChangePasswordRequest;
import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.entity.UserRole;
import com.planogram.planogrambackend.auth.mapper.UserMapper;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.auth.repository.UserSessionRepository;
import com.planogram.planogrambackend.auth.service.UserService;
import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Transactional
public class UserServiceImpl implements UserService {

    private static final Set<String> ALLOWED_ROLES = Set.of(
            "ADMIN",
            "FIELD_AGENT",
            "SALES_MANAGER",
            "TRIAL_USER"
    );

    private final UserRepository userRepository;

    private final UserMapper userMapper;

    private final PasswordEncoder passwordEncoder;

    private final UserSessionRepository userSessionRepository;


    @Override
    public UserResponse createUser(
            CreateUserRequest request
    ) {

        String orgId = getCurrentOrgId();

        String username = normalize(request.getUsername());
        String email = normalize(request.getEmail());
        String role = normalizeRole(request.getRole());

        validateRole(role);

        if (userRepository.existsByUsername(username)) {
            throw new RuntimeException(
                    "Username đã tồn tại: " + username
            );
        }
        if (userRepository.existsByEmail(email)) {
            throw new RuntimeException(
                    "Email đã tồn tại: " + email
            );
        }

        User user = userMapper.toEntity(request);

        user.setUserId(
                UUID.randomUUID().toString()
        );

        user.setOrgId(orgId);

        user.setUsername(username);

        user.setEmail(email);

        user.setRole(role);

        user.setPasswordHash(
                passwordEncoder.encode(
                        request.getPassword()
                )
        );

        if (user.getIsActive() == null) {
            user.setIsActive(true);
        }

        User savedUser = userRepository.save(user);

        return userMapper.toResponse(savedUser);
    }

    @Override
    @Transactional(readOnly = true)
    public List<UserResponse> getAllUsers() {

        String orgId = getCurrentOrgId();

        return userRepository
                .findAllByOrgId(orgId)
                .stream()
                .map(userMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getUserById(
            String userId
    ) {

        String orgId = getCurrentOrgId();

        User user = userRepository
                .findByUserIdAndOrgId(
                        userId,
                        orgId
                )
                .orElseThrow(() ->
                        new RuntimeException(
                                "Không tìm thấy user: " + userId
                        )
                );

        return userMapper.toResponse(user);
    }

    @Override
    public UserResponse updateUser(
            String userId,
            UpdateUserRequest request
    ) {

        String orgId = getCurrentOrgId();

        User user = userRepository
                .findByUserIdAndOrgId(
                        userId,
                        orgId
                )
                .orElseThrow(() ->
                        new RuntimeException(
                                "Không tìm thấy user: " + userId
                        )
                );

        String email = normalize(request.getEmail());

        String role = normalizeRole(request.getRole());

        validateRole(role);

        if (userRepository.existsByEmailAndUserIdNot(
                email,
                userId
        )) {
            throw new RuntimeException(
                    "Email đã được sử dụng: " + email
            );
        }

        userMapper.updateEntityFromRequest(
                request,
                user
        );

        user.setEmail(email);

        user.setRole(role);

        User updatedUser = userRepository.save(user);

        return userMapper.toResponse(updatedUser);
    }




    @Override
    public UserResponse updateUserStatus(
            String userId,
            UserStatusRequest request
    ) {

        String orgId = getCurrentOrgId();

        User user = userRepository
                .findByUserIdAndOrgId(
                        userId,
                        orgId
                )
                .orElseThrow(() ->
                        new RuntimeException(
                                "Không tìm thấy user: " + userId
                        )
                );

        boolean active = request.getIsActive();

        user.setIsActive(active);


        User updatedUser = userRepository.save(user);

        return userMapper.toResponse(updatedUser);
    }


    @Override
    public void deleteUser(
            String userId
    ) {

        String orgId = getCurrentOrgId();

        User user = userRepository
                .findByUserIdAndOrgId(
                        userId,
                        orgId
                )
                .orElseThrow(() ->
                        new RuntimeException(
                                "Không tìm thấy user: " + userId
                        )
                );

        user.setIsActive(false);

        userRepository.save(user);
    }


    @Override
    @Transactional(readOnly = true)
    public UserResponse getCurrentUser() {
        return userMapper.toResponse(currentUser());
    }

    @Override
    public UserResponse updateCurrentProfile(UpdateProfileRequest request) {
        User user = currentUser();
        String email = normalize(request.getEmail());
        if (userRepository.existsByEmailAndUserIdNot(email, user.getUserId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email is already in use");
        }
        user.setFullName(normalize(request.getFullName()));
        user.setEmail(email);
        user.setPhone(normalize(request.getPhone()));
        return userMapper.toResponse(userRepository.save(user));
    }

    @Override
    public void changeCurrentPassword(ChangePasswordRequest request) {
        User user = currentUser();
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "New password must be different from the current password");
        }
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        LocalDateTime revokedAt = LocalDateTime.now();
        userSessionRepository.findAllByUserUserIdOrderByCreatedAtDesc(user.getUserId()).forEach(session -> {
            if (session.getRevokedAt() == null) session.setRevokedAt(revokedAt);
        });
    }

    private User currentUser() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication is required");
        }
        User user = userRepository.findByUsernameBypassTenant(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Authenticated user is unavailable"));
        String orgId = TenantContext.getTenantId();
        if (!Boolean.TRUE.equals(user.getIsActive())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user is unavailable");
        }
        if (user.getRole() == UserRole.SYSTEM_ADMIN) {
            if (user.getOrgId() != null || !TenantContext.DEFAULT_TENANT.equals(orgId)) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "SYSTEM_ADMIN organization context is invalid");
            }
        } else if (user.getOrgId() == null || !user.getOrgId().equals(orgId)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated organization is invalid");
        }
        return user;
    }



    private String getCurrentOrgId() {

        String orgId = TenantContext.getTenantId();

        if (orgId == null || orgId.isBlank() || TenantContext.DEFAULT_TENANT.equals(orgId)) {

            throw new RuntimeException(
                    "Không xác định được Organization hiện tại"
            );
        }

        return orgId;
    }


    private void validateRole(
            String role
    ) {

        if (!ALLOWED_ROLES.contains(role)) {

            throw new RuntimeException(
                    "Role không hợp lệ: " + role
            );
        }
    }


    private String normalize(
            String value
    ) {

        if (value == null) {
            return null;
        }

        return value.trim();
    }


    private String normalizeRole(
            String role
    ) {

        if (role == null) {
            return null;
        }

        return role.trim().toUpperCase();
    }
}

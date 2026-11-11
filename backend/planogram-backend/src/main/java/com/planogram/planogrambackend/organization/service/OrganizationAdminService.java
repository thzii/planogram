package com.planogram.planogrambackend.organization.service;

import com.planogram.planogrambackend.auth.dto.request.ForgotPasswordRequest;
import com.planogram.planogrambackend.auth.entity.User;
import com.planogram.planogrambackend.auth.entity.UserRole;
import com.planogram.planogrambackend.auth.repository.UserRepository;
import com.planogram.planogrambackend.auth.service.PasswordResetService;
import com.planogram.planogrambackend.common.paging.PageResponse;
import com.planogram.planogrambackend.common.paging.StatusPageQuery;
import com.planogram.planogrambackend.organization.dto.*;
import com.planogram.planogrambackend.organization.entity.*;
import com.planogram.planogrambackend.organization.repository.OrganizationRegistrationRepository;
import com.planogram.planogrambackend.organization.repository.OrganizationRegistrationSpecifications;
import com.planogram.planogrambackend.organization.repository.OrganizationRepository;
import com.planogram.planogrambackend.organization.repository.OrganizationSpecifications;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class OrganizationAdminService {
    private final OrganizationRepository organizations;
    private final OrganizationRegistrationRepository registrations;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetService passwordResetService;
    private static final SecureRandom RANDOM = new SecureRandom();

    @Transactional(readOnly = true)
    public PageResponse<OrganizationResponse> organizationsPage(StatusPageQuery query) {
        query.validate();
        return PageResponse.from(organizations.findAll(OrganizationSpecifications.matching(query),
                query.toPageable("orgId", "orgName")).map(this::organizationResponse));
    }

    @Transactional(readOnly = true)
    public PageResponse<OrganizationRegistrationResponse> registrationsPage(StatusPageQuery query) {
        query.validate();
        return PageResponse.from(registrations.findAll(OrganizationRegistrationSpecifications.matching(query),
                query.toPageable("registrationId", "orgName")).map(this::registrationResponse));
    }


    @Transactional
    public OrganizationRegistrationResponse register(OrganizationRegistrationRequest request) {
        String email = normalizeEmail(request.getContactEmail());
        if (registrations.existsByContactEmailIgnoreCaseAndStatus(email, RegistrationStatus.PENDING)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A pending registration already exists for this email");
        }
        OrganizationRegistration registration = new OrganizationRegistration();
        registration.setRegistrationId(UUID.randomUUID().toString());
        registration.setOrgName(request.getOrgName().trim());
        registration.setContactName(request.getContactName().trim());
        registration.setContactEmail(email);
        registration.setContactPhone(trimToNull(request.getContactPhone()));
        registration.setRequestedPlan(request.getRequestedPlan() == null ? SubscriptionPlan.TRIAL : request.getRequestedPlan());
        return registrationResponse(registrations.save(registration));
    }

    @Transactional(readOnly = true)
    public List<OrganizationRegistrationResponse> registrations() {
        return registrations.findAllByOrderByCreatedAtDesc().stream().map(this::registrationResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<OrganizationResponse> organizations() {
        return organizations.findAll().stream()
                .sorted(Comparator.comparing(Organization::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::organizationResponse).toList();
    }

    @Transactional
    public OrganizationResponse create(OrganizationCreateRequest request) {
        return organizationResponse(createOrganizationAndAdmin(request.getOrgName(), request.getContactName(),
                request.getContactEmail(), request.getContactPhone(), request.getSubscriptionPlan(), currentUserId()));
    }

    @Transactional
    public OrganizationResponse approve(String id) {
        OrganizationRegistration registration = pending(id);
        Organization organization = createOrganizationAndAdmin(registration.getOrgName(), registration.getContactName(),
                registration.getContactEmail(), registration.getContactPhone(), registration.getRequestedPlan(), currentUserId());
        registration.setStatus(RegistrationStatus.APPROVED);
        registration.setReviewedBy(currentUserId());
        registration.setReviewedAt(LocalDateTime.now());
        return organizationResponse(organization);
    }

    @Transactional
    public OrganizationRegistrationResponse reject(String id, RegistrationDecisionRequest request) {
        OrganizationRegistration registration = pending(id);
        registration.setStatus(RegistrationStatus.REJECTED);
        registration.setReviewedBy(currentUserId());
        registration.setReviewedAt(LocalDateTime.now());
        registration.setRejectionReason(trimToNull(request.getReason()));
        return registrationResponse(registration);
    }

    @Transactional
    public OrganizationResponse update(String id, OrganizationUpdateRequest request) {
        Organization organization = organizations.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Organization not found"));
        if (!organization.getOrgName().equalsIgnoreCase(request.getOrgName().trim())
                && organizations.existsByOrgNameIgnoreCase(request.getOrgName().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Organization name already exists");
        }
        organization.setOrgName(request.getOrgName().trim());
        organization.setContactName(request.getContactName().trim());
        organization.setContactEmail(normalizeEmail(request.getContactEmail()));
        organization.setContactPhone(trimToNull(request.getContactPhone()));
        organization.setSubscriptionPlan(request.getSubscriptionPlan());
        organization.setStatus(request.getStatus());
        organization.setUpdatedBy(currentUserId());
        return organizationResponse(organization);
    }

    private Organization createOrganizationAndAdmin(String orgName, String contactName, String emailValue,
                                                      String phone, SubscriptionPlan plan, String actor) {
        String name = orgName.trim();
        String email = normalizeEmail(emailValue);
        if (organizations.existsByOrgNameIgnoreCase(name))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Organization name already exists");
        if (users.existsByEmail(email))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Administrator email already exists");
        Organization organization = new Organization();
        organization.setOrgId(UUID.randomUUID().toString());
        organization.setOrgName(name);
        organization.setContactName(contactName.trim());
        organization.setContactEmail(email);
        organization.setContactPhone(trimToNull(phone));
        organization.setSubscriptionPlan(plan == null ? SubscriptionPlan.TRIAL : plan);
        organization.setStatus(OrganizationStatus.ACTIVE);
        organization.setCreatedBy(actor);
        organization.setUpdatedBy(actor);
        organizations.save(organization);

        User admin = new User();
        admin.setUserId(UUID.randomUUID().toString());
        admin.setOrgId(organization.getOrgId());
        admin.setRole(UserRole.ADMIN.name());
        admin.setUsername(uniqueUsername(email));
        admin.setPasswordHash(passwordEncoder.encode(UUID.randomUUID() + "!" + RANDOM.nextInt()));
        admin.setFullName(contactName.trim());
        admin.setEmail(email);
        admin.setPhone(trimToNull(phone));
        admin.setIsActive(true);
        admin.setCreatedBy(actor);
        admin.setUpdatedBy(actor);
        users.save(admin);

        ForgotPasswordRequest reset = new ForgotPasswordRequest();
        reset.setEmail(email);
        passwordResetService.requestReset(reset);
        return organization;
    }

    private String uniqueUsername(String email) {
        String base = email.substring(0, email.indexOf('@')).replaceAll("[^a-z0-9._-]", "");
        if (base.isBlank()) base = "org.admin";
        base = base.substring(0, Math.min(base.length(), 85));
        String candidate = base;
        int suffix = 1;
        while (users.existsByUsername(candidate)) candidate = base + "." + suffix++;
        return candidate;
    }

    private OrganizationRegistration pending(String id) {
        OrganizationRegistration value = registrations.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Registration not found"));
        if (value.getStatus() != RegistrationStatus.PENDING)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration has already been reviewed");
        return value;
    }

    private String currentUserId() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return users.findByUsernameBypassTenant(auth.getName()).map(User::getUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private OrganizationResponse organizationResponse(Organization o) {
        return new OrganizationResponse(o.getOrgId(), o.getOrgName(), o.getContactName(), o.getContactEmail(),
                o.getContactPhone(), o.getSubscriptionPlan(), o.getStatus(), o.getCreatedAt(), users.countByOrgId(o.getOrgId()));
    }
    private OrganizationRegistrationResponse registrationResponse(OrganizationRegistration r) {
        return new OrganizationRegistrationResponse(r.getRegistrationId(), r.getOrgName(), r.getContactName(),
                r.getContactEmail(), r.getContactPhone(), r.getRequestedPlan(), r.getStatus(),
                r.getRejectionReason(), r.getCreatedAt(), r.getReviewedAt());
    }
    private String normalizeEmail(String value) { return value.trim().toLowerCase(Locale.ROOT); }
    private String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}

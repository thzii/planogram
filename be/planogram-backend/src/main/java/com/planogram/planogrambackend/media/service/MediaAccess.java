package com.planogram.planogrambackend.media.service;

import com.planogram.planogrambackend.common.multitenancy.TenantContext;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

/** Ownership for new managed media; legacy external URLs require a separate migration. */
public final class MediaAccess {
    public static final String PREFIX = "/api/media/files/";
    private MediaAccess() {}

    public static String organization() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        String org = TenantContext.getTenantId();
        if (auth == null || !auth.isAuthenticated() || TenantContext.DEFAULT_TENANT.equals(org)
                || org == null || !org.matches("[A-Za-z0-9_-]{1,64}")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated organization is required");
        }
        return org;
    }

    public static void requireOwnedUrl(String url) {
        if (url == null || !url.startsWith(PREFIX)) return; // Existing external/legacy URLs are unchanged.
        String[] parts = url.substring(PREFIX.length()).split("/", -1);
        if (parts.length != 3 || !parts[0].equals(organization())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Media is not owned by this organization");
        }
        objectKey(parts[0], parts[1], parts[2]);
    }

    public static String objectKey(String org, String folder, String id) {
        if (!organization().equals(org)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Media is not owned by this organization");
        }
        if (!("products".equals(folder) || "inspections".equals(folder))
                || !id.matches("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(png|jpg|gif|bmp|wbmp)")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid media identifier");
        }
        return "organizations/" + org + "/" + folder + "/" + id;
    }

    public static void requireOwnedObjectKey(String objectKey) {
        String prefix = "organizations/" + organization() + "/";
        if (objectKey == null || !objectKey.startsWith(prefix)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Media is not owned by this organization");
        }
        String[] parts = objectKey.substring("organizations/".length()).split("/", -1);
        if (parts.length != 3) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid media object key");
        }
        objectKey(parts[0], parts[1], parts[2]);
    }
}

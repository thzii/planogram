package com.planogram.planogrambackend.common.compatibility;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Compatibility endpoints only; retired catalogs have no persistence model. */
@RestController
@RequestMapping("/api")
public class RetiredCatalogController {
    @RequestMapping(value = "/categories/{categoryId}/subcategories",
            method = {RequestMethod.GET, RequestMethod.POST})
    public void subcategories() {
        throw new ResponseStatusException(HttpStatus.GONE,
                "SubCategory is not part of the canonical catalog; use Category on Product");
    }

    @RequestMapping(value = "/subcategories/{id}", method = {RequestMethod.GET, RequestMethod.PUT})
    public void subcategory() {
        subcategories();
    }

    @RequestMapping(value = {"/competitor-products", "/competitor-products/{id}"}, method = RequestMethod.GET)
    @PreAuthorize("hasAnyRole('SYSTEM_ADMIN', 'ADMIN')")
    public void competitorReads() {
        throw retiredCompetitors();
    }

    @RequestMapping(value = "/competitor-products/{id}",
            method = {RequestMethod.PUT, RequestMethod.DELETE})
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public void competitorWrites() {
        throw retiredCompetitors();
    }

    @RequestMapping(value = "/competitor-products", method = RequestMethod.POST)
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public void competitorCreate() {
        throw retiredCompetitors();
    }

    @RequestMapping(value = "/competitor-products/{id}/assign",
            method = {RequestMethod.POST, RequestMethod.DELETE})
    @PreAuthorize("hasRole('ADMIN')")
    public void competitorAssignments() {
        throw retiredCompetitors();
    }

    private ResponseStatusException retiredCompetitors() {
        return new ResponseStatusException(HttpStatus.GONE,
                "Relational competitor CRUD is retired; Planogram competitor IDs are Mongo metadata");
    }
}

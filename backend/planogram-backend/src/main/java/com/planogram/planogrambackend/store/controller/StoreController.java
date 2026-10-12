package com.planogram.planogrambackend.store.controller;

import com.planogram.planogrambackend.store.dto.request.StoreRequest;
import com.planogram.planogrambackend.store.dto.response.StoreResponse;
import com.planogram.planogrambackend.store.service.StoreService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/stores")
@RequiredArgsConstructor
public class StoreController {

    private final StoreService storeService;

    /*
     * Organization ADMIN creates a Store owned by the authenticated tenant.
     */
    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StoreResponse> createStore(
            @Valid @RequestBody StoreRequest request
    ) {

        return ResponseEntity.ok(
                storeService.createStore(request)
        );
    }

    /*
     * SYSTEM_ADMIN
     * Xem toàn bộ Store master.
     */
    @GetMapping("/all")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<List<StoreResponse>> getAllStores() {

        return ResponseEntity.ok(
                storeService.getAllStores()
        );
    }

    /*
     * ADMIN / FIELD_AGENT / SALES_MANAGER
     * Xem Store được assign cho Organization hiện tại.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'FIELD_AGENT', 'SALES_MANAGER')")
    public ResponseEntity<List<StoreResponse>> getMyStores() {

        return ResponseEntity.ok(
                storeService.getMyStores()
        );
    }

    /*
     * ADMIN / FIELD_AGENT / SALES_MANAGER
     * Xem một Store thuộc Organization hiện tại.
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FIELD_AGENT', 'SALES_MANAGER')")
    public ResponseEntity<StoreResponse> getStoreById(
            @PathVariable String id
    ) {

        return ResponseEntity.ok(
                storeService.getStoreById(id)
        );
    }

    /*
     * Organization ADMIN updates a Store owned by the authenticated tenant.
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StoreResponse> updateStore(
            @PathVariable String id,
            @Valid @RequestBody StoreRequest request
    ) {

        return ResponseEntity.ok(
                storeService.updateStore(id, request)
        );
    }
}

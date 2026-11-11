package com.planogram.planogrambackend.store.controller;

import com.planogram.planogrambackend.common.paging.PageResponse;
import com.planogram.planogrambackend.common.paging.StatusPageQuery;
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

    @GetMapping("/page")
    @PreAuthorize("hasAnyRole('ADMIN', 'FIELD_AGENT', 'SALES_MANAGER')")
    public ResponseEntity<PageResponse<StoreResponse>> getStoresPage(@ModelAttribute StatusPageQuery query) {
        return ResponseEntity.ok(storeService.getStoresPage(query));
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StoreResponse> createStore(@Valid @RequestBody StoreRequest request) {
        return ResponseEntity.ok(storeService.createStore(request));
    }

    @GetMapping("/all")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<List<StoreResponse>> getAllStores() {
        return ResponseEntity.ok(storeService.getAllStores());
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'FIELD_AGENT', 'SALES_MANAGER')")
    public ResponseEntity<List<StoreResponse>> getMyStores() {
        return ResponseEntity.ok(storeService.getMyStores());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'FIELD_AGENT', 'SALES_MANAGER')")
    public ResponseEntity<StoreResponse> getStoreById(@PathVariable String id) {
        return ResponseEntity.ok(storeService.getStoreById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<StoreResponse> updateStore(@PathVariable String id,
                                                   @Valid @RequestBody StoreRequest request) {
        return ResponseEntity.ok(storeService.updateStore(id, request));
    }
}

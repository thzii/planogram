package com.planogram.planogrambackend.store.controller;

import com.planogram.planogrambackend.store.dto.response.StoreResponse;
import com.planogram.planogrambackend.store.mapper.StoreMapper;
import com.planogram.planogrambackend.store.service.StoreAccessService;
import com.planogram.planogrambackend.store.service.UserStoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users/{userId}/stores")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class UserStoreController {
    private final UserStoreService userStoreService;
    private final StoreAccessService storeAccessService;
    private final StoreMapper storeMapper;

    @GetMapping
    public ResponseEntity<List<StoreResponse>> getAssignments(@PathVariable String userId) {
        return ResponseEntity.ok(userStoreService.getActiveStoresForUser(userId).stream()
                .map(storeMapper::toResponse)
                .toList());
    }

    @PostMapping("/{storeId}")
    public ResponseEntity<StoreResponse> assign(
            @PathVariable String userId, @PathVariable String storeId) {
        userStoreService.assignUserToStore(userId, storeId, storeAccessService.currentUserId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(storeMapper.toResponse(storeAccessService.requireVisibleStore(storeId)));
    }

    @DeleteMapping("/{storeId}")
    public ResponseEntity<Void> remove(@PathVariable String userId, @PathVariable String storeId) {
        userStoreService.removeUserFromStore(userId, storeId);
        return ResponseEntity.noContent().build();
    }
}

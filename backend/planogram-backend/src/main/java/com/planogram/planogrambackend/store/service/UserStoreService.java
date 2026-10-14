package com.planogram.planogrambackend.store.service;

import com.planogram.planogrambackend.store.entity.Store;
import com.planogram.planogrambackend.store.entity.UserStore;

import java.util.List;

public interface UserStoreService {

    UserStore assignUserToStore(String userId, String storeId, String assignedByUserId);

    List<Store> getActiveStoresForUser(String userId);

    void removeUserFromStore(String userId, String storeId);

    boolean hasActiveAssignment(String userId, String storeId);
}

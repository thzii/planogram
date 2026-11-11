package com.planogram.planogrambackend.store.service;

import com.planogram.planogrambackend.common.paging.PageResponse;
import com.planogram.planogrambackend.common.paging.StatusPageQuery;
import com.planogram.planogrambackend.store.dto.request.StoreRequest;
import com.planogram.planogrambackend.store.dto.response.StoreResponse;

import java.util.List;

public interface StoreService {

    PageResponse<StoreResponse> getStoresPage(StatusPageQuery query);

    StoreResponse createStore(StoreRequest request);

    List<StoreResponse> getAllStores();

    List<StoreResponse> getMyStores();

    StoreResponse getStoreById(String id);

    StoreResponse updateStore(String id, StoreRequest request);
}

package com.planogram.planogrambackend.product.service;
import com.planogram.planogrambackend.common.paging.PageResponse;
import com.planogram.planogrambackend.common.paging.StatusPageQuery;
import com.planogram.planogrambackend.product.dto.request.ProductRequest;
import com.planogram.planogrambackend.product.dto.response.ProductResponse;

import java.util.List;

public interface ProductService {

    PageResponse<ProductResponse> getProductsPage(StatusPageQuery query);
    ProductResponse createProduct(ProductRequest request);
    List<ProductResponse> getAllProducts();
    ProductResponse getProductById(String id);
    ProductResponse updateProduct(String id, ProductRequest request);
    void deleteProduct(String id);
}

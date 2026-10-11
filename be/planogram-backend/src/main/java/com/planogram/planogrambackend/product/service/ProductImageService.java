package com.planogram.planogrambackend.product.service;

import com.planogram.planogrambackend.product.dto.response.ProductImageEmbeddingResponse;
import com.planogram.planogrambackend.product.dto.response.ProductImageResponse;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public interface ProductImageService {
    List<ProductImageResponse> uploadImages(String productId, List<MultipartFile> files) throws Exception;
    List<ProductImageResponse> getImages(String productId);
    ProductImageResponse getImage(String productId, String imageId);
    ProductImageResponse disableImage(String productId, String imageId);
    ProductImageResponse setThumbnail(String productId, String imageId);
    List<ProductImageEmbeddingResponse> getEmbeddings(String productId, String imageId);
}

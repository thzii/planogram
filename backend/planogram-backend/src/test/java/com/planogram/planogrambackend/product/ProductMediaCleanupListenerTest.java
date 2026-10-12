package com.planogram.planogrambackend.product;

import com.planogram.planogrambackend.media.service.MinioService;
import com.planogram.planogrambackend.product.service.ProductMediaCleanupEvent;
import com.planogram.planogrambackend.product.service.ProductMediaCleanupListener;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class ProductMediaCleanupListenerTest {

    @Test
    void removesEveryManagedObjectAfterProductDeletion() throws Exception {
        MinioService minio = mock(MinioService.class);
        ProductMediaCleanupListener listener = new ProductMediaCleanupListener(minio);

        listener.cleanup(new ProductMediaCleanupEvent("product-1", List.of("key-1", "key-2")));

        verify(minio).deleteFile("key-1");
        verify(minio).deleteFile("key-2");
    }

    @Test
    void oneOrphanCleanupFailureDoesNotPreventRemainingObjects() throws Exception {
        MinioService minio = mock(MinioService.class);
        doThrow(new IllegalStateException("MinIO unavailable")).when(minio).deleteFile("key-1");
        ProductMediaCleanupListener listener = new ProductMediaCleanupListener(minio);

        listener.cleanup(new ProductMediaCleanupEvent("product-1", List.of("key-1", "key-2")));

        verify(minio).deleteFile("key-2");
    }
}

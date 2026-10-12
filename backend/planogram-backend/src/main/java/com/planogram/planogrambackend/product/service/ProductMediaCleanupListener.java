package com.planogram.planogrambackend.product.service;

import com.planogram.planogrambackend.media.service.MinioService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class ProductMediaCleanupListener {

    private final MinioService minioService;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void cleanup(ProductMediaCleanupEvent event) {
        for (String objectKey : event.objectKeys()) {
            try {
                minioService.deleteFile(objectKey);
            } catch (Exception error) {
                // SQL deletion is authoritative. A storage cleanup failure must not
                // resurrect partially deleted relational data.
                log.error("Failed to remove a media object after deleting Product {}", event.productId(), error);
            }
        }
    }
}
